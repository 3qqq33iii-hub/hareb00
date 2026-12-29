-- ============================================================================
-- Migration: Exact App Analytics (New Users & Real App Clicks)
-- Project:   Matjar Harib (Firebase Auth + Supabase Data)
-- Target:    niitdwgaeqnlgutnpxda
-- Safety:    Idempotent, non-destructive.
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.app_click_events (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  event_type text NOT NULL CHECK (
    event_type IN (
      'ad_open',
      'ad_whatsapp',
      'ad_chat',
      'ad_share',
      'seller_open',
      'category_click',
      'banner_click',
      'status_open',
      'create_ad_click',
      'nav_click',
      'bell_click'
    )
  ),
  target_id text,
  actor_uid text,
  device_key text,
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_app_click_events_created_at
  ON public.app_click_events (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_app_click_events_type_created_at
  ON public.app_click_events (event_type, created_at DESC);

ALTER TABLE public.app_click_events ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.app_click_events FROM anon, authenticated;
GRANT INSERT, SELECT ON TABLE public.app_click_events TO anon, authenticated;

DROP POLICY IF EXISTS "Allow inserting valid app click events" ON public.app_click_events;
CREATE POLICY "Allow inserting valid app click events"
  ON public.app_click_events
  FOR INSERT
  TO anon, authenticated
  WITH CHECK (
    event_type IN (
      'ad_open',
      'ad_whatsapp',
      'ad_chat',
      'ad_share',
      'seller_open',
      'category_click',
      'banner_click',
      'status_open',
      'create_ad_click',
      'nav_click',
      'bell_click'
    )
    AND (actor_uid IS NULL OR actor_uid = (SELECT public.current_firebase_uid()))
  );

DROP POLICY IF EXISTS "Staff can read app click events" ON public.app_click_events;
CREATE POLICY "Staff can read app click events"
  ON public.app_click_events
  FOR SELECT
  TO anon, authenticated
  USING (
    EXISTS (
      SELECT 1
      FROM public.profiles p
      WHERE p.firebase_uid = (SELECT public.current_firebase_uid())
        AND COALESCE(p.is_deleted, false) = false
        AND (
          LOWER(COALESCE(p.email, '')) = 'harib1store@gmail.com'
          OR EXISTS (
            SELECT 1
            FROM public.app_staff s
            WHERE s.active = true
              AND LOWER(s.email) = LOWER(COALESCE(p.email, ''))
              AND s.role IN ('admin', 'supervisor', 'monitor', 'assistant')
          )
        )
    )
  );

CREATE OR REPLACE FUNCTION public.record_app_click(
  p_event_type text,
  p_target_id text DEFAULT NULL,
  p_device_key text DEFAULT NULL
)
RETURNS boolean
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_type text := LOWER(BTRIM(COALESCE(p_event_type, '')));
  v_target text := NULLIF(LEFT(BTRIM(COALESCE(p_target_id, '')), 120), '');
  v_device text := NULLIF(LEFT(BTRIM(COALESCE(p_device_key, '')), 120), '');
  v_uid text := public.current_firebase_uid();
BEGIN
  IF v_type NOT IN (
    'ad_open',
    'ad_whatsapp',
    'ad_chat',
    'ad_share',
    'seller_open',
    'category_click',
    'banner_click',
    'status_open',
    'create_ad_click',
    'nav_click',
    'bell_click'
  ) THEN
    RAISE EXCEPTION 'Invalid event_type: %', v_type USING ERRCODE = '22023';
  END IF;

  INSERT INTO public.app_click_events (event_type, target_id, actor_uid, device_key)
  VALUES (v_type, v_target, v_uid, v_device);

  RETURN true;
END;
$$;

REVOKE ALL ON FUNCTION public.record_app_click(text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.record_app_click(text, text, text) TO anon, authenticated;

CREATE OR REPLACE FUNCTION public.get_admin_app_analytics(
  p_day_start timestamptz,
  p_month_start timestamptz,
  p_yesterday_start timestamptz,
  p_tz text DEFAULT 'Asia/Aden'
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_email text;
  v_is_staff boolean := false;
  v_tz text := COALESCE(NULLIF(BTRIM(p_tz), ''), 'Asia/Aden');
  v_today_date date;
  v_month_first date;
  v_users_today integer := 0;
  v_users_yesterday integer := 0;
  v_users_month integer := 0;
  v_users_total integer := 0;
  v_clicks_today integer := 0;
  v_clicks_yesterday integer := 0;
  v_clicks_month integer := 0;
  v_clicks_total integer := 0;
  v_clicks_by_type_today jsonb := '{}'::jsonb;
  v_clicks_by_type_month jsonb := '{}'::jsonb;
  v_daily_series jsonb := '[]'::jsonb;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
  END IF;

  SELECT LOWER(COALESCE(email, ''))
  INTO v_email
  FROM public.profiles
  WHERE firebase_uid = v_uid
    AND COALESCE(is_deleted, false) = false
  LIMIT 1;

  IF COALESCE(v_email, '') = 'harib1store@gmail.com' THEN
    v_is_staff := true;
  ELSIF COALESCE(v_email, '') <> '' THEN
    SELECT EXISTS (
      SELECT 1
      FROM public.app_staff s
      WHERE s.active = true
        AND LOWER(s.email) = v_email
        AND s.role IN ('admin', 'supervisor', 'monitor', 'assistant')
    )
    INTO v_is_staff;
  END IF;

  IF NOT v_is_staff THEN
    RAISE EXCEPTION 'Admin or authorized staff access required' USING ERRCODE = '42501';
  END IF;

  BEGIN
    v_today_date := (p_day_start AT TIME ZONE v_tz)::date;
    v_month_first := (p_month_start AT TIME ZONE v_tz)::date;
  EXCEPTION WHEN OTHERS THEN
    v_tz := 'UTC';
    v_today_date := (p_day_start AT TIME ZONE v_tz)::date;
    v_month_first := (p_month_start AT TIME ZONE v_tz)::date;
  END;

  SELECT
    COUNT(*) FILTER (WHERE created_at >= p_day_start),
    COUNT(*) FILTER (WHERE created_at >= p_yesterday_start AND created_at < p_day_start),
    COUNT(*) FILTER (WHERE created_at >= p_month_start),
    COUNT(*)
  INTO v_users_today, v_users_yesterday, v_users_month, v_users_total
  FROM public.profiles
  WHERE COALESCE(is_deleted, false) = false;

  SELECT
    COUNT(*) FILTER (WHERE created_at >= p_day_start),
    COUNT(*) FILTER (WHERE created_at >= p_yesterday_start AND created_at < p_day_start),
    COUNT(*) FILTER (WHERE created_at >= p_month_start),
    COUNT(*)
  INTO v_clicks_today, v_clicks_yesterday, v_clicks_month, v_clicks_total
  FROM public.app_click_events;

  SELECT COALESCE(jsonb_object_agg(event_type, cnt), '{}'::jsonb)
  INTO v_clicks_by_type_today
  FROM (
    SELECT event_type, COUNT(*)::integer AS cnt
    FROM public.app_click_events
    WHERE created_at >= p_day_start
    GROUP BY event_type
  ) t;

  SELECT COALESCE(jsonb_object_agg(event_type, cnt), '{}'::jsonb)
  INTO v_clicks_by_type_month
  FROM (
    SELECT event_type, COUNT(*)::integer AS cnt
    FROM public.app_click_events
    WHERE created_at >= p_month_start
    GROUP BY event_type
  ) m;

  WITH days AS (
    SELECT gs::date AS day_date
    FROM generate_series(v_month_first, v_today_date, interval '1 day') gs
  ),
  u_daily AS (
    SELECT (created_at AT TIME ZONE v_tz)::date AS day_date, COUNT(*)::integer AS cnt
    FROM public.profiles
    WHERE COALESCE(is_deleted, false) = false
      AND created_at >= p_month_start
    GROUP BY 1
  ),
  c_daily AS (
    SELECT (created_at AT TIME ZONE v_tz)::date AS day_date, COUNT(*)::integer AS cnt
    FROM public.app_click_events
    WHERE created_at >= p_month_start
    GROUP BY 1
  )
  SELECT COALESCE(
    jsonb_agg(
      jsonb_build_object(
        'date', to_char(d.day_date, 'YYYY-MM-DD'),
        'users_count', COALESCE(u.cnt, 0),
        'clicks_count', COALESCE(c.cnt, 0)
      )
      ORDER BY d.day_date ASC
    ),
    '[]'::jsonb
  )
  INTO v_daily_series
  FROM days d
  LEFT JOIN u_daily u ON u.day_date = d.day_date
  LEFT JOIN c_daily c ON c.day_date = d.day_date;

  RETURN jsonb_build_object(
    'users_today', v_users_today,
    'users_yesterday', v_users_yesterday,
    'users_month', v_users_month,
    'users_total', v_users_total,
    'clicks_today', v_clicks_today,
    'clicks_yesterday', v_clicks_yesterday,
    'clicks_month', v_clicks_month,
    'clicks_total', v_clicks_total,
    'clicks_by_type_today', v_clicks_by_type_today,
    'clicks_by_type_month', v_clicks_by_type_month,
    'daily_series', v_daily_series,
    'generated_at', now()
  );
END;
$$;

REVOKE ALL ON FUNCTION public.get_admin_app_analytics(timestamptz, timestamptz, timestamptz, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_admin_app_analytics(timestamptz, timestamptz, timestamptz, text) TO anon, authenticated;
