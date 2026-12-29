-- ============================================================================
-- Migration: Complete Push Notifications (FCM HTTP v1 + Outbox + Triggers)
-- Project:   Matjar Harib (Firebase Auth + Supabase Data)
-- Target:    niitdwgaeqnlgutnpxda (DO NOT run automatically without review)
-- Safety:    Idempotent, non-destructive (no DROP TABLE, no DELETE of data).
--            Preserves existing chat_messages, contact_messages, ads, profiles.
-- ============================================================================

-- 1) Ensure pgcrypto is available for deterministic SHA-256 deduplication keys.
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 2) Secure FCM device token storage (supports Firebase UID as TEXT).
--    If public.user_fcm_tokens already exists, keep existing rows untouched.
CREATE TABLE IF NOT EXISTS public.user_fcm_tokens (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id text NOT NULL,
  fcm_token text NOT NULL UNIQUE,
  device_info text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

-- Lock down direct table access from public client roles before altering column types,
-- because PostgreSQL rejects ALTER COLUMN TYPE while RLS policies still reference that column.
ALTER TABLE public.user_fcm_tokens ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.user_fcm_tokens FROM anon, authenticated;

DROP POLICY IF EXISTS "Users can insert their own FCM tokens" ON public.user_fcm_tokens;
DROP POLICY IF EXISTS "Users can view their own FCM tokens" ON public.user_fcm_tokens;
DROP POLICY IF EXISTS "Users can update their own FCM tokens" ON public.user_fcm_tokens;
DROP POLICY IF EXISTS "Users can delete their own FCM tokens" ON public.user_fcm_tokens;
DROP POLICY IF EXISTS "Deny direct access to user_fcm_tokens" ON public.user_fcm_tokens;

-- Upgrade legacy UUID user_id column (from earlier draft migration) safely to TEXT for Firebase UIDs.
DO $$
DECLARE
  v_fk record;
  v_pol record;
BEGIN
  IF EXISTS (
    SELECT 1
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'user_fcm_tokens'
      AND column_name = 'user_id'
      AND data_type <> 'text'
  ) THEN
    FOR v_pol IN
      SELECT policyname
      FROM pg_policies
      WHERE schemaname = 'public'
        AND tablename = 'user_fcm_tokens'
    LOOP
      EXECUTE format('DROP POLICY IF EXISTS %I ON public.user_fcm_tokens', v_pol.policyname);
    END LOOP;

    FOR v_fk IN
      SELECT c.conname
      FROM pg_constraint c
      JOIN pg_class t ON t.oid = c.conrelid
      JOIN pg_namespace n ON n.oid = t.relnamespace
      JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = ANY(c.conkey)
      WHERE n.nspname = 'public'
        AND t.relname = 'user_fcm_tokens'
        AND c.contype = 'f'
        AND a.attname = 'user_id'
    LOOP
      EXECUTE format('ALTER TABLE public.user_fcm_tokens DROP CONSTRAINT IF EXISTS %I', v_fk.conname);
    END LOOP;

    ALTER TABLE public.user_fcm_tokens DROP CONSTRAINT IF EXISTS user_fcm_tokens_user_id_fkey;
    ALTER TABLE public.user_fcm_tokens ALTER COLUMN user_id TYPE text USING user_id::text;
  END IF;
END
$$;

CREATE INDEX IF NOT EXISTS idx_user_fcm_tokens_user_id
  ON public.user_fcm_tokens (user_id);

-- All reads by Edge Function use service_role; client writes go through RPCs below.
DROP POLICY IF EXISTS "Deny direct access to user_fcm_tokens" ON public.user_fcm_tokens;
CREATE POLICY "Deny direct access to user_fcm_tokens"
  ON public.user_fcm_tokens
  FOR ALL
  TO anon, authenticated
  USING (false)
  WITH CHECK (false);

-- 3) Push notification outbox queue (idempotent & anti-replay).
--    Stores NO full private message bodies — only safe metadata for the alert.
CREATE TABLE IF NOT EXISTS public.push_notification_outbox (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  dedupe_key text UNIQUE,
  event_type text NOT NULL CHECK (event_type IN ('chat', 'support')),
  recipient_user_id text NOT NULL,
  sender_user_id text,
  sender_name text,
  ad_id text,
  ad_title text,
  support_message_id text,
  status text NOT NULL DEFAULT 'pending'
    CHECK (status IN ('pending', 'processing', 'sent', 'failed', 'skipped')),
  attempts integer NOT NULL DEFAULT 0,
  last_error text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  sent_at timestamptz
);

-- Safely add any missing columns if an earlier version of push_notification_outbox already exists.
ALTER TABLE public.push_notification_outbox
  ADD COLUMN IF NOT EXISTS dedupe_key text,
  ADD COLUMN IF NOT EXISTS event_type text,
  ADD COLUMN IF NOT EXISTS recipient_user_id text,
  ADD COLUMN IF NOT EXISTS sender_user_id text,
  ADD COLUMN IF NOT EXISTS sender_name text,
  ADD COLUMN IF NOT EXISTS ad_id text,
  ADD COLUMN IF NOT EXISTS ad_title text,
  ADD COLUMN IF NOT EXISTS support_message_id text,
  ADD COLUMN IF NOT EXISTS status text NOT NULL DEFAULT 'pending',
  ADD COLUMN IF NOT EXISTS attempts integer NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS last_error text,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS sent_at timestamptz;

CREATE UNIQUE INDEX IF NOT EXISTS idx_push_outbox_dedupe_key
  ON public.push_notification_outbox (dedupe_key)
  WHERE dedupe_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_push_outbox_status_created
  ON public.push_notification_outbox (status, created_at);

ALTER TABLE public.push_notification_outbox ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.push_notification_outbox FROM anon, authenticated;

DROP POLICY IF EXISTS "Deny direct access to push_notification_outbox" ON public.push_notification_outbox;
CREATE POLICY "Deny direct access to push_notification_outbox"
  ON public.push_notification_outbox
  FOR ALL
  TO anon, authenticated
  USING (false)
  WITH CHECK (false);

-- 4) Helper: extract verified caller Firebase UID from JWT claims.
--    Matches Authorization: Bearer <firebase_jwt> configured in Supabase Third-Party Auth.
--    NOTE: Before applying, confirm your live get_my_chat_messages uses `sub` (or adjust below).
CREATE OR REPLACE FUNCTION public.current_firebase_uid()
RETURNS text
LANGUAGE plpgsql
STABLE
SET search_path = public
AS $$
DECLARE
  v_claims jsonb;
  v_uid text;
BEGIN
  BEGIN
    v_claims := COALESCE(auth.jwt(), NULLIF(current_setting('request.jwt.claims', true), '')::jsonb);
  EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
  END;
  IF v_claims IS NULL THEN
    RETURN NULL;
  END IF;
  v_uid := NULLIF(BTRIM(COALESCE(v_claims ->> 'user_id', v_claims ->> 'sub', '')), '');
  RETURN v_uid;
END;
$$;

-- 5) Secure RPC: Register / refresh the authenticated caller's FCM device token.
CREATE OR REPLACE FUNCTION public.upsert_my_fcm_token(
  p_fcm_token text,
  p_device_info text DEFAULT NULL
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text;
  v_token text;
  v_device text;
BEGIN
  v_uid := public.current_firebase_uid();
  IF v_uid IS NULL THEN
    RAISE EXCEPTION 'غير مصرح: رمز Firebase غير صالح' USING ERRCODE = 'P0001';
  END IF;

  v_token := BTRIM(COALESCE(p_fcm_token, ''));
  IF LENGTH(v_token) < 20 OR LENGTH(v_token) > 4096 THEN
    RAISE EXCEPTION 'رمز FCM غير صالح' USING ERRCODE = '22023';
  END IF;

  v_device := LEFT(BTRIM(COALESCE(p_device_info, 'android')), 120);

  INSERT INTO public.user_fcm_tokens (user_id, fcm_token, device_info, updated_at)
  VALUES (v_uid, v_token, v_device, now())
  ON CONFLICT (fcm_token) DO UPDATE
    SET user_id = EXCLUDED.user_id,
        device_info = EXCLUDED.device_info,
        updated_at = now();
END;
$$;

REVOKE ALL ON FUNCTION public.upsert_my_fcm_token(text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.upsert_my_fcm_token(text, text) TO anon, authenticated;

-- 6) Secure RPC: Remove the authenticated caller's device token on sign-out.
CREATE OR REPLACE FUNCTION public.delete_my_fcm_token(
  p_fcm_token text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text;
  v_token text;
BEGIN
  v_uid := public.current_firebase_uid();
  IF v_uid IS NULL THEN
    RAISE EXCEPTION 'غير مصرح: رمز Firebase غير صالح' USING ERRCODE = 'P0001';
  END IF;

  v_token := BTRIM(COALESCE(p_fcm_token, ''));
  IF v_token = '' THEN
    RETURN;
  END IF;

  DELETE FROM public.user_fcm_tokens
   WHERE fcm_token = v_token
     AND user_id = v_uid;
END;
$$;

REVOKE ALL ON FUNCTION public.delete_my_fcm_token(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.delete_my_fcm_token(text) TO anon, authenticated;

-- 7) Optional non-blocking dispatcher to Edge Function via pg_net.
--    Uses secrets configured in app settings (never hardcoded in SQL or Android!).
CREATE OR REPLACE FUNCTION public.dispatch_push_outbox_event(p_event_id uuid)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_url text;
  v_secret text;
BEGIN
  -- Requires pg_net extension enabled in Supabase Dashboard.
  IF NOT EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_net') THEN
    RETURN;
  END IF;

  v_url := NULLIF(current_setting('app.settings.fcm_function_url', true), '');
  v_secret := NULLIF(current_setting('app.settings.fcm_dispatch_secret', true), '');

  -- Also fall back to Supabase Vault secrets if configured there.
  IF v_url IS NULL AND EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'vault') THEN
    SELECT decrypted_secret INTO v_url
      FROM vault.decrypted_secrets
     WHERE name = 'fcm_function_url'
     LIMIT 1;
  END IF;

  IF v_secret IS NULL AND EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = 'vault') THEN
    SELECT decrypted_secret INTO v_secret
      FROM vault.decrypted_secrets
     WHERE name = 'fcm_dispatch_secret'
     LIMIT 1;
  END IF;

  IF v_url IS NULL OR v_secret IS NULL THEN
    RETURN;
  END IF;

  PERFORM net.http_post(
    url := v_url,
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'x-dispatch-secret', v_secret
    ),
    body := jsonb_build_object('event_id', p_event_id::text)
  );
EXCEPTION WHEN OTHERS THEN
  -- Never fail a user's chat/support write if async HTTP dispatch encounters an error.
  RETURN;
END;
$$;

REVOKE ALL ON FUNCTION public.dispatch_push_outbox_event(uuid) FROM PUBLIC, anon, authenticated;

-- 8) Trigger function: enqueue push event when a new ad chat message is inserted.
--    Reads fields safely via to_jsonb(NEW) so minor column name variations won't crash writes.
CREATE OR REPLACE FUNCTION public.enqueue_chat_message_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_row jsonb := to_jsonb(NEW);
  v_msg_id text := COALESCE(v_row ->> 'id', '');
  v_ad_id text := NULLIF(BTRIM(COALESCE(v_row ->> 'ad_id', '')), '');
  v_sender_uid text := NULLIF(BTRIM(COALESCE(v_row ->> 'sender_uid', v_row ->> 'sender_firebase_uid', v_row ->> 'sender_id', '')), '');
  v_recipient_uid text := NULLIF(BTRIM(COALESCE(v_row ->> 'recipient_uid', v_row ->> 'recipient_firebase_uid', v_row ->> 'recipient_id', '')), '');
  v_sender_name text := NULLIF(BTRIM(COALESCE(v_row ->> 'sender_name', '')), '');
  v_ad_title text;
  v_dedupe_key text;
  v_event_id uuid;
BEGIN
  IF v_recipient_uid IS NULL OR v_recipient_uid = '' THEN
    RETURN NEW;
  END IF;

  -- Never notify the sender of their own message.
  IF v_sender_uid IS NOT NULL AND v_sender_uid = v_recipient_uid THEN
    RETURN NEW;
  END IF;

  IF v_ad_id IS NOT NULL THEN
    SELECT NULLIF(BTRIM(title), '') INTO v_ad_title
      FROM public.ads
     WHERE id::text = v_ad_id
     LIMIT 1;
  END IF;

  v_dedupe_key := 'chat:' || encode(digest(COALESCE(NULLIF(BTRIM(v_msg_id), ''), gen_random_uuid()::text), 'sha256'), 'hex');

  INSERT INTO public.push_notification_outbox (
    dedupe_key,
    event_type,
    recipient_user_id,
    sender_user_id,
    sender_name,
    ad_id,
    ad_title,
    status
  )
  VALUES (
    v_dedupe_key,
    'chat',
    v_recipient_uid,
    v_sender_uid,
    COALESCE(v_sender_name, 'مستخدم'),
    v_ad_id,
    COALESCE(v_ad_title, 'إعلان'),
    'pending'
  )
  ON CONFLICT (dedupe_key) DO NOTHING
  RETURNING id INTO v_event_id;

  IF v_event_id IS NOT NULL THEN
    PERFORM public.dispatch_push_outbox_event(v_event_id);
  END IF;

  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.enqueue_chat_message_push() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_enqueue_chat_message_push ON public.chat_messages;
CREATE TRIGGER trg_enqueue_chat_message_push
  AFTER INSERT ON public.chat_messages
  FOR EACH ROW
  EXECUTE FUNCTION public.enqueue_chat_message_push();

-- 9) Trigger function: enqueue push event when an admin adds a new support reply.
--    Never stores the full support reply text in the outbox or notification payload.
CREATE OR REPLACE FUNCTION public.enqueue_support_reply_push()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_old_reply text := BTRIM(COALESCE(OLD.admin_reply, ''));
  v_new_reply text := BTRIM(COALESCE(NEW.admin_reply, ''));
  v_recipient_uid text := NULLIF(BTRIM(COALESCE(to_jsonb(NEW) ->> 'firebase_uid', to_jsonb(NEW) ->> 'user_id', '')), '');
  v_support_id text := COALESCE(to_jsonb(NEW) ->> 'id', '');
  v_dedupe_key text;
  v_event_id uuid;
BEGIN
  -- Fire only when a new non-empty reply is added or updated.
  IF v_new_reply = '' OR v_new_reply = v_old_reply THEN
    RETURN NEW;
  END IF;

  IF v_recipient_uid IS NULL THEN
    RETURN NEW;
  END IF;

  v_dedupe_key := 'support:' || encode(digest(COALESCE(NULLIF(BTRIM(v_support_id), ''), gen_random_uuid()::text) || '|' || v_new_reply, 'sha256'), 'hex');

  INSERT INTO public.push_notification_outbox (
    dedupe_key,
    event_type,
    recipient_user_id,
    support_message_id,
    status
  )
  VALUES (
    v_dedupe_key,
    'support',
    v_recipient_uid,
    v_support_id,
    'pending'
  )
  ON CONFLICT (dedupe_key) DO NOTHING
  RETURNING id INTO v_event_id;

  IF v_event_id IS NOT NULL THEN
    PERFORM public.dispatch_push_outbox_event(v_event_id);
  END IF;

  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.enqueue_support_reply_push() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_enqueue_support_reply_push ON public.contact_messages;
CREATE TRIGGER trg_enqueue_support_reply_push
  AFTER UPDATE ON public.contact_messages
  FOR EACH ROW
  EXECUTE FUNCTION public.enqueue_support_reply_push();
