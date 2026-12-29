-- ============================================================================
-- Migration: Reconcile Core Schema, Constraints, Indexes, RLS, RPCs & Storage
-- Project:   Matjar Harib (Firebase Auth + Supabase Data)
-- Target:    niitdwgaeqnlgutnpxda (DO NOT run automatically without approval)
-- Safety:    Strictly idempotent & non-destructive:
--            - NO DROP TABLE, NO TRUNCATE, NO bulk DELETE of user/ad/chat rows.
--            - Uses CREATE TABLE IF NOT EXISTS and ADD COLUMN IF NOT EXISTS.
--            - Protects sensitive audit columns (updated_by_email) via column grants.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- 1) JWT Identity & Staff Authorization Helper Functions
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.current_firebase_uid()
RETURNS text
LANGUAGE plpgsql
STABLE
SET search_path = public
AS $$
DECLARE
  v_claims jsonb;
BEGIN
  BEGIN
    v_claims := COALESCE(auth.jwt(), NULLIF(current_setting('request.jwt.claims', true), '')::jsonb);
  EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
  END;
  IF v_claims IS NULL THEN
    RETURN NULL;
  END IF;
  RETURN NULLIF(BTRIM(COALESCE(v_claims ->> 'user_id', v_claims ->> 'sub', '')), '');
END;
$$;

CREATE OR REPLACE FUNCTION public.current_firebase_email()
RETURNS text
LANGUAGE plpgsql
STABLE
SET search_path = public
AS $$
DECLARE
  v_claims jsonb;
BEGIN
  BEGIN
    v_claims := COALESCE(auth.jwt(), NULLIF(current_setting('request.jwt.claims', true), '')::jsonb);
  EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
  END;
  IF v_claims IS NULL THEN
    RETURN NULL;
  END IF;
  RETURN NULLIF(LOWER(BTRIM(COALESCE(v_claims ->> 'email', ''))), '');
END;
$$;

CREATE OR REPLACE FUNCTION public.current_firebase_email_verified()
RETURNS boolean
LANGUAGE plpgsql
STABLE
SET search_path = public
AS $$
DECLARE
  v_claims jsonb;
BEGIN
  BEGIN
    v_claims := COALESCE(auth.jwt(), NULLIF(current_setting('request.jwt.claims', true), '')::jsonb);
  EXCEPTION WHEN OTHERS THEN
    RETURN false;
  END;
  IF v_claims IS NULL THEN
    RETURN false;
  END IF;
  RETURN COALESCE((v_claims ->> 'email_verified')::boolean, false);
EXCEPTION WHEN OTHERS THEN
  RETURN false;
END;
$$;

-- ----------------------------------------------------------------------------
-- 2) Core Tables & Missing Column Reconciliation
-- ----------------------------------------------------------------------------

-- 2.1 profiles
CREATE TABLE IF NOT EXISTS public.profiles (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  firebase_uid text NOT NULL UNIQUE,
  full_name text NOT NULL DEFAULT '',
  phone text NOT NULL DEFAULT '',
  email text NOT NULL DEFAULT '',
  is_restricted boolean NOT NULL DEFAULT false,
  restrict_posting boolean NOT NULL DEFAULT false,
  restrict_messaging boolean NOT NULL DEFAULT false,
  verified_badge boolean NOT NULL DEFAULT false,
  is_deleted boolean NOT NULL DEFAULT false,
  deleted_at timestamptz,
  deleted_by_email text,
  moderation_updated_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.profiles
  ADD COLUMN IF NOT EXISTS full_name text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS phone text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS email text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS is_restricted boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS restrict_posting boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS restrict_messaging boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS verified_badge boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS is_deleted boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS deleted_at timestamptz,
  ADD COLUMN IF NOT EXISTS deleted_by_email text,
  ADD COLUMN IF NOT EXISTS moderation_updated_at timestamptz,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE UNIQUE INDEX IF NOT EXISTS idx_profiles_firebase_uid_unique
  ON public.profiles (firebase_uid);
CREATE INDEX IF NOT EXISTS idx_profiles_email_lower
  ON public.profiles (LOWER(email));
CREATE INDEX IF NOT EXISTS idx_profiles_created_at_asc
  ON public.profiles (created_at ASC);

-- 2.2 app_staff
CREATE TABLE IF NOT EXISTS public.app_staff (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  email text NOT NULL UNIQUE,
  role text NOT NULL CHECK (role IN ('admin', 'supervisor', 'monitor', 'assistant')),
  active boolean NOT NULL DEFAULT true,
  created_by_email text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.app_staff
  ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true,
  ADD COLUMN IF NOT EXISTS created_by_email text,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

CREATE UNIQUE INDEX IF NOT EXISTS idx_app_staff_email_unique
  ON public.app_staff (email);

-- 2.3 app_display_settings
CREATE TABLE IF NOT EXISTS public.app_display_settings (
  id text PRIMARY KEY,
  marquee_text text NOT NULL DEFAULT 'مرحباً بكم في متجر حريب',
  marquee_font_size double precision NOT NULL DEFAULT 14,
  marquee_text_color text NOT NULL DEFAULT '#FFFFFF',
  marquee_background_color text NOT NULL DEFAULT '#1B4D46',
  marquee_border_color text NOT NULL DEFAULT '#D4AF37',
  marquee_border_width double precision NOT NULL DEFAULT 0,
  marquee_speed double precision NOT NULL DEFAULT 60,
  header_background_color text NOT NULL DEFAULT '#F7F1E3',
  header_background_image_url text,
  ad_card_background_color text NOT NULL DEFAULT '#1B4D46',
  ad_card_border_enabled boolean NOT NULL DEFAULT false,
  ad_card_border_color text NOT NULL DEFAULT '#39FF14',
  ad_card_border_width double precision NOT NULL DEFAULT 2.5,
  ad_card_double_border_enabled boolean NOT NULL DEFAULT false,
  ad_card_inner_border_color text NOT NULL DEFAULT '#00E5FF',
  ad_card_inner_border_width double precision NOT NULL DEFAULT 2.0,
  updated_by_email text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.app_display_settings
  ADD COLUMN IF NOT EXISTS marquee_text text NOT NULL DEFAULT 'مرحباً بكم في متجر حريب',
  ADD COLUMN IF NOT EXISTS marquee_font_size double precision NOT NULL DEFAULT 14,
  ADD COLUMN IF NOT EXISTS marquee_text_color text NOT NULL DEFAULT '#FFFFFF',
  ADD COLUMN IF NOT EXISTS marquee_background_color text NOT NULL DEFAULT '#1B4D46',
  ADD COLUMN IF NOT EXISTS marquee_border_color text NOT NULL DEFAULT '#D4AF37',
  ADD COLUMN IF NOT EXISTS marquee_border_width double precision NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS marquee_speed double precision NOT NULL DEFAULT 60,
  ADD COLUMN IF NOT EXISTS header_background_color text NOT NULL DEFAULT '#F7F1E3',
  ADD COLUMN IF NOT EXISTS header_background_image_url text,
  ADD COLUMN IF NOT EXISTS ad_card_background_color text NOT NULL DEFAULT '#1B4D46',
  ADD COLUMN IF NOT EXISTS ad_card_border_enabled boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS ad_card_border_color text NOT NULL DEFAULT '#39FF14',
  ADD COLUMN IF NOT EXISTS ad_card_border_width double precision NOT NULL DEFAULT 2.5,
  ADD COLUMN IF NOT EXISTS ad_card_double_border_enabled boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS ad_card_inner_border_color text NOT NULL DEFAULT '#00E5FF',
  ADD COLUMN IF NOT EXISTS ad_card_inner_border_width double precision NOT NULL DEFAULT 2.0,
  ADD COLUMN IF NOT EXISTS updated_by_email text,
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

-- 2.4 category_frame_settings
CREATE TABLE IF NOT EXISTS public.category_frame_settings (
  category_key text PRIMARY KEY,
  image_url text,
  background_color text NOT NULL DEFAULT '#FFF1D1',
  frame_width_dp integer NOT NULL DEFAULT 174,
  frame_height_dp integer NOT NULL DEFAULT 136,
  text_color text NOT NULL DEFAULT '#2E3A45',
  text_size_sp integer NOT NULL DEFAULT 14,
  text_shadow_color text NOT NULL DEFAULT '#000000',
  text_shadow_size double precision NOT NULL DEFAULT 4,
  updated_by_email text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.category_frame_settings
  ADD COLUMN IF NOT EXISTS image_url text,
  ADD COLUMN IF NOT EXISTS background_color text NOT NULL DEFAULT '#FFF1D1',
  ADD COLUMN IF NOT EXISTS frame_width_dp integer NOT NULL DEFAULT 174,
  ADD COLUMN IF NOT EXISTS frame_height_dp integer NOT NULL DEFAULT 136,
  ADD COLUMN IF NOT EXISTS text_color text NOT NULL DEFAULT '#2E3A45',
  ADD COLUMN IF NOT EXISTS text_size_sp integer NOT NULL DEFAULT 14,
  ADD COLUMN IF NOT EXISTS text_shadow_color text NOT NULL DEFAULT '#000000',
  ADD COLUMN IF NOT EXISTS text_shadow_size double precision NOT NULL DEFAULT 4,
  ADD COLUMN IF NOT EXISTS updated_by_email text,
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

-- 2.5 category_icons
CREATE TABLE IF NOT EXISTS public.category_icons (
  category_key text PRIMARY KEY,
  image_url text NOT NULL,
  updated_by_email text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.category_icons
  ADD COLUMN IF NOT EXISTS updated_by_email text,
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

-- 2.6 top_ads_settings
CREATE TABLE IF NOT EXISTS public.top_ads_settings (
  id text PRIMARY KEY DEFAULT 'global',
  is_visible boolean NOT NULL DEFAULT true,
  updated_by_email text,
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.top_ads_settings
  ADD COLUMN IF NOT EXISTS is_visible boolean NOT NULL DEFAULT true,
  ADD COLUMN IF NOT EXISTS updated_by_email text,
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

-- 2.7 banners
CREATE TABLE IF NOT EXISTS public.banners (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  image_url text NOT NULL,
  title text,
  link_url text,
  duration_seconds integer NOT NULL DEFAULT 5,
  display_effect text NOT NULL DEFAULT 'fade',
  sort_order bigint NOT NULL DEFAULT 0,
  is_active boolean NOT NULL DEFAULT true,
  auto_repeat_reveal boolean NOT NULL DEFAULT false,
  updated_by_email text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.banners
  ADD COLUMN IF NOT EXISTS title text,
  ADD COLUMN IF NOT EXISTS link_url text,
  ADD COLUMN IF NOT EXISTS duration_seconds integer NOT NULL DEFAULT 5,
  ADD COLUMN IF NOT EXISTS display_effect text NOT NULL DEFAULT 'fade',
  ADD COLUMN IF NOT EXISTS sort_order bigint NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS is_active boolean NOT NULL DEFAULT true,
  ADD COLUMN IF NOT EXISTS auto_repeat_reveal boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS updated_by_email text,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS updated_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX IF NOT EXISTS idx_banners_active_sort
  ON public.banners (is_active, sort_order ASC, created_at ASC);

-- 2.8 ads
CREATE TABLE IF NOT EXISTS public.ads (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid REFERENCES public.profiles(id) ON DELETE SET NULL,
  firebase_uid text,
  title text NOT NULL,
  price double precision NOT NULL DEFAULT 0,
  category text NOT NULL,
  seller_name text NOT NULL DEFAULT '',
  whatsapp_number text NOT NULL DEFAULT '',
  image_url text NOT NULL DEFAULT '',
  image_urls jsonb NOT NULL DEFAULT '[]'::jsonb,
  size text,
  color text,
  description text,
  contact_method text NOT NULL DEFAULT 'whatsapp' CHECK (contact_method IN ('whatsapp', 'chat')),
  created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.ads
  ADD COLUMN IF NOT EXISTS user_id uuid,
  ADD COLUMN IF NOT EXISTS firebase_uid text,
  ADD COLUMN IF NOT EXISTS seller_name text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS whatsapp_number text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS image_url text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS image_urls jsonb NOT NULL DEFAULT '[]'::jsonb,
  ADD COLUMN IF NOT EXISTS size text,
  ADD COLUMN IF NOT EXISTS color text,
  ADD COLUMN IF NOT EXISTS description text,
  ADD COLUMN IF NOT EXISTS contact_method text NOT NULL DEFAULT 'whatsapp',
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX IF NOT EXISTS idx_ads_created_at_desc
  ON public.ads (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ads_category_created_at
  ON public.ads (category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ads_firebase_uid
  ON public.ads (firebase_uid);
CREATE INDEX IF NOT EXISTS idx_ads_user_id
  ON public.ads (user_id);

-- 2.9 chat_messages
CREATE TABLE IF NOT EXISTS public.chat_messages (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  ad_id text NOT NULL,
  sender_uid text NOT NULL,
  recipient_uid text NOT NULL,
  sender_name text NOT NULL DEFAULT 'مستخدم',
  body text NOT NULL,
  read_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.chat_messages
  ADD COLUMN IF NOT EXISTS sender_name text NOT NULL DEFAULT 'مستخدم',
  ADD COLUMN IF NOT EXISTS read_at timestamptz,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX IF NOT EXISTS idx_chat_messages_ad_created
  ON public.chat_messages (ad_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_chat_messages_recipient_unread
  ON public.chat_messages (recipient_uid, ad_id)
  WHERE read_at IS NULL;

-- 2.10 store_statuses & store_status_views
CREATE TABLE IF NOT EXISTS public.store_statuses (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  firebase_uid text NOT NULL,
  author_name text NOT NULL DEFAULT 'معلن',
  caption text NOT NULL DEFAULT '',
  image_url text,
  background_color text NOT NULL DEFAULT '#1B4D46',
  views_count integer NOT NULL DEFAULT 0,
  created_at timestamptz NOT NULL DEFAULT now(),
  expires_at timestamptz NOT NULL DEFAULT (now() + interval '24 hours')
);

ALTER TABLE public.store_statuses
  ADD COLUMN IF NOT EXISTS author_name text NOT NULL DEFAULT 'معلن',
  ADD COLUMN IF NOT EXISTS caption text NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS image_url text,
  ADD COLUMN IF NOT EXISTS background_color text NOT NULL DEFAULT '#1B4D46',
  ADD COLUMN IF NOT EXISTS views_count integer NOT NULL DEFAULT 0,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now(),
  ADD COLUMN IF NOT EXISTS expires_at timestamptz NOT NULL DEFAULT (now() + interval '24 hours');

CREATE INDEX IF NOT EXISTS idx_store_statuses_expires_created
  ON public.store_statuses (expires_at DESC, created_at DESC);

CREATE TABLE IF NOT EXISTS public.store_status_views (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  status_id uuid NOT NULL REFERENCES public.store_statuses(id) ON DELETE CASCADE,
  viewer_key text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (status_id, viewer_key)
);

CREATE INDEX IF NOT EXISTS idx_store_status_views_viewer
  ON public.store_status_views (viewer_key, status_id);

-- 2.11 contact_messages
CREATE TABLE IF NOT EXISTS public.contact_messages (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_name text NOT NULL,
  phone_or_email text NOT NULL,
  message text NOT NULL,
  firebase_uid text,
  is_read boolean NOT NULL DEFAULT false,
  read_at timestamptz,
  admin_reply text,
  replied_at timestamptz,
  created_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.contact_messages
  ADD COLUMN IF NOT EXISTS firebase_uid text,
  ADD COLUMN IF NOT EXISTS is_read boolean NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS read_at timestamptz,
  ADD COLUMN IF NOT EXISTS admin_reply text,
  ADD COLUMN IF NOT EXISTS replied_at timestamptz,
  ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT now();

CREATE INDEX IF NOT EXISTS idx_contact_messages_uid_created
  ON public.contact_messages (firebase_uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_contact_messages_read_created
  ON public.contact_messages (is_read ASC, created_at DESC);

-- ----------------------------------------------------------------------------
-- 3) Authorization & Moderation Helper Functions (after core tables exist)
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION public.current_staff_role()
RETURNS text
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_email text := public.current_firebase_email();
  v_role text;
BEGIN
  IF v_uid IS NULL OR v_email IS NULL OR NOT public.current_firebase_email_verified() THEN
    RETURN NULL;
  END IF;

  IF EXISTS (
    SELECT 1 FROM public.profiles p
    WHERE p.firebase_uid = v_uid
      AND COALESCE(p.is_deleted, false) = true
  ) THEN
    RETURN NULL;
  END IF;

  IF v_email = 'harib1store@gmail.com' THEN
    RETURN 'admin';
  END IF;

  SELECT s.role
    INTO v_role
    FROM public.app_staff s
   WHERE LOWER(s.email) = v_email
     AND s.active = true
     AND s.role IN ('admin', 'supervisor', 'monitor', 'assistant')
   LIMIT 1;

  RETURN v_role;
END;
$$;

CREATE OR REPLACE FUNCTION public.is_primary_or_admin_staff()
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
  SELECT public.current_staff_role() = 'admin';
$$;

CREATE OR REPLACE FUNCTION public.has_staff_permission(p_permission text)
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_role text := public.current_staff_role();
  v_raw text;
  v_cfg jsonb;
  v_perms jsonb;
  v_key text := LOWER(BTRIM(COALESCE(p_permission, '')));
BEGIN
  IF v_role IS NULL THEN
    RETURN false;
  END IF;
  IF v_role = 'admin' THEN
    RETURN true;
  END IF;
  IF v_role NOT IN ('supervisor', 'monitor', 'assistant') THEN
    RETURN false;
  END IF;

  SELECT marquee_text INTO v_raw
    FROM public.app_display_settings
   WHERE id = 'staff_permissions'
   LIMIT 1;

  IF v_raw IS NULL OR BTRIM(v_raw) = '' THEN
    v_cfg := '{}'::jsonb;
  ELSE
    BEGIN
      v_cfg := v_raw::jsonb;
    EXCEPTION WHEN OTHERS THEN
      v_cfg := '{}'::jsonb;
    END;
  END IF;

  -- Check configured role keys inside StaffPermissionsConfig JSON
  IF v_cfg ? v_role AND jsonb_typeof(v_cfg -> v_role) = 'array' THEN
    v_perms := v_cfg -> v_role;
    RETURN EXISTS (
      SELECT 1 FROM jsonb_array_elements_text(v_perms) elem
      WHERE LOWER(elem) = v_key
    );
  END IF;

  -- Match StaffPermissionsConfig defaults from StaffPermissions.kt when unset
  IF v_role = 'supervisor' THEN
    RETURN v_key IN ('view_users', 'manage_support', 'delete_ads', 'delete_statuses', 'manage_restrictions', 'manage_appearance');
  ELSIF v_role = 'monitor' THEN
    RETURN v_key IN ('view_users', 'manage_support', 'delete_ads', 'delete_statuses');
  ELSIF v_role = 'assistant' THEN
    RETURN v_key IN ('view_users', 'manage_support');
  END IF;

  RETURN false;
END;
$$;

CREATE OR REPLACE FUNCTION public.can_current_user_post()
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
BEGIN
  IF v_uid IS NULL THEN
    RETURN false;
  END IF;
  RETURN NOT EXISTS (
    SELECT 1
      FROM public.profiles p
     WHERE p.firebase_uid = v_uid
       AND (
         COALESCE(p.is_deleted, false) = true
         OR COALESCE(p.is_restricted, false) = true
         OR COALESCE(p.restrict_posting, false) = true
       )
  );
END;
$$;

CREATE OR REPLACE FUNCTION public.can_current_user_message()
RETURNS boolean
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
BEGIN
  IF v_uid IS NULL THEN
    RETURN false;
  END IF;
  RETURN EXISTS (
    SELECT 1
      FROM public.profiles p
     WHERE p.firebase_uid = v_uid
       AND COALESCE(p.is_deleted, false) = false
       AND COALESCE(p.is_restricted, false) = false
       AND COALESCE(p.restrict_messaging, false) = false
  );
END;
$$;

-- Guard moderation/deletion/badge & identity columns against unauthorized REST mutations
CREATE OR REPLACE FUNCTION public.protect_profile_moderation_columns()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_caller_uid text := public.current_firebase_uid();
BEGIN
  IF current_user IN ('postgres', 'supabase_admin', 'service_role') OR pg_trigger_depth() > 1 THEN
    RETURN NEW;
  END IF;

  -- Never allow direct REST updates to alter immutable profile key or verified_badge (use set_user_verified_badge RPC).
  NEW.firebase_uid := OLD.firebase_uid;
  NEW.verified_badge := OLD.verified_badge;
  NEW.created_at := OLD.created_at;

  IF OLD.firebase_uid IS DISTINCT FROM v_caller_uid
     AND (public.has_staff_permission('delete_users') OR public.is_primary_or_admin_staff()) THEN
    -- Authorized delete_users staff locking another user may only mutate deletion/lock fields, not PII.
    NEW.full_name := OLD.full_name;
    NEW.phone := OLD.phone;
    NEW.email := OLD.email;
  ELSE
    -- Updating own profile (even by staff): preserve all moderation and deletion columns.
    NEW.is_restricted := OLD.is_restricted;
    NEW.restrict_posting := OLD.restrict_posting;
    NEW.restrict_messaging := OLD.restrict_messaging;
    NEW.is_deleted := OLD.is_deleted;
    NEW.deleted_at := OLD.deleted_at;
    NEW.deleted_by_email := OLD.deleted_by_email;
    NEW.moderation_updated_at := OLD.moderation_updated_at;
  END IF;

  RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION public.protect_profile_moderation_columns() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_protect_profile_moderation_columns ON public.profiles;
CREATE TRIGGER trg_protect_profile_moderation_columns
  BEFORE UPDATE ON public.profiles
  FOR EACH ROW
  EXECUTE FUNCTION public.protect_profile_moderation_columns();

-- ----------------------------------------------------------------------------
-- 4) Column-Level Privileges & Row Level Security Policies
-- ----------------------------------------------------------------------------

-- 4.1 profiles RLS
ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.profiles FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE ON TABLE public.profiles TO anon, authenticated;

DROP POLICY IF EXISTS "Users and authorized staff can read profiles" ON public.profiles;
CREATE POLICY "Users and authorized staff can read profiles"
  ON public.profiles FOR SELECT TO anon, authenticated
  USING (
    firebase_uid = public.current_firebase_uid()
    OR public.has_staff_permission('view_users')
    OR public.is_primary_or_admin_staff()
  );

DROP POLICY IF EXISTS "Users can create own unprivileged profile" ON public.profiles;
CREATE POLICY "Users can create own unprivileged profile"
  ON public.profiles FOR INSERT TO anon, authenticated
  WITH CHECK (
    firebase_uid = public.current_firebase_uid()
    AND COALESCE(is_restricted, false) = false
    AND COALESCE(restrict_posting, false) = false
    AND COALESCE(restrict_messaging, false) = false
    AND COALESCE(verified_badge, false) = false
    AND COALESCE(is_deleted, false) = false
  );

DROP POLICY IF EXISTS "Users can update own profile and staff can lock deleted users" ON public.profiles;
CREATE POLICY "Users can update own profile and staff can lock deleted users"
  ON public.profiles FOR UPDATE TO anon, authenticated
  USING (
    (firebase_uid = public.current_firebase_uid() AND COALESCE(is_deleted, false) = false)
    OR (
      (public.has_staff_permission('delete_users') OR public.is_primary_or_admin_staff())
      AND LOWER(COALESCE(email, '')) <> 'harib1store@gmail.com'
      AND firebase_uid <> public.current_firebase_uid()
    )
  )
  WITH CHECK (
    (firebase_uid = public.current_firebase_uid() AND COALESCE(is_deleted, false) = false)
    OR (
      (public.has_staff_permission('delete_users') OR public.is_primary_or_admin_staff())
      AND LOWER(COALESCE(email, '')) <> 'harib1store@gmail.com'
      AND firebase_uid <> public.current_firebase_uid()
    )
  );

-- 4.2 app_staff RLS
ALTER TABLE public.app_staff ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.app_staff FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.app_staff TO anon, authenticated;

DROP POLICY IF EXISTS "Staff can read own role or manage roles" ON public.app_staff;
CREATE POLICY "Staff can read own role or manage roles"
  ON public.app_staff FOR SELECT TO anon, authenticated
  USING (
    (LOWER(email) = public.current_firebase_email() AND public.current_firebase_email_verified())
    OR public.has_staff_permission('manage_roles')
    OR public.is_primary_or_admin_staff()
  );

DROP POLICY IF EXISTS "Authorized staff can manage non-primary staff members" ON public.app_staff;
CREATE POLICY "Authorized staff can manage non-primary staff members"
  ON public.app_staff FOR ALL TO anon, authenticated
  USING (
    (public.has_staff_permission('manage_roles') OR public.is_primary_or_admin_staff())
    AND LOWER(email) <> 'harib1store@gmail.com'
  )
  WITH CHECK (
    (public.has_staff_permission('manage_roles') OR public.is_primary_or_admin_staff())
    AND LOWER(email) <> 'harib1store@gmail.com'
    AND role IN ('supervisor', 'monitor', 'assistant')
  );

-- 4.3 app_display_settings RLS + sensitive column protection
ALTER TABLE public.app_display_settings ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.app_display_settings FROM anon, authenticated;
GRANT SELECT (
  id, marquee_text, marquee_font_size, marquee_text_color, marquee_background_color,
  marquee_border_color, marquee_border_width, marquee_speed,
  header_background_color, header_background_image_url,
  ad_card_background_color, ad_card_border_enabled, ad_card_border_color, ad_card_border_width,
  ad_card_double_border_enabled, ad_card_inner_border_color, ad_card_inner_border_width,
  updated_at
) ON TABLE public.app_display_settings TO anon, authenticated;
GRANT INSERT, UPDATE ON TABLE public.app_display_settings TO anon, authenticated;
REVOKE SELECT (updated_by_email) ON TABLE public.app_display_settings FROM anon, authenticated;

DROP POLICY IF EXISTS "Public can read app display settings" ON public.app_display_settings;
CREATE POLICY "Public can read app display settings"
  ON public.app_display_settings FOR SELECT TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "Authorized staff can upsert app display settings" ON public.app_display_settings;
CREATE POLICY "Authorized staff can upsert app display settings"
  ON public.app_display_settings FOR INSERT TO anon, authenticated
  WITH CHECK (
    (id = 'global' AND public.has_staff_permission('manage_appearance'))
    OR (id IN ('staff_permissions', 'support_whatsapp', 'pinned_ads', 'smart_browse_3d') AND public.is_primary_or_admin_staff())
  );

DROP POLICY IF EXISTS "Authorized staff can update app display settings" ON public.app_display_settings;
CREATE POLICY "Authorized staff can update app display settings"
  ON public.app_display_settings FOR UPDATE TO anon, authenticated
  USING (
    (id = 'global' AND public.has_staff_permission('manage_appearance'))
    OR (id IN ('staff_permissions', 'support_whatsapp', 'pinned_ads', 'smart_browse_3d') AND public.is_primary_or_admin_staff())
  )
  WITH CHECK (
    (id = 'global' AND public.has_staff_permission('manage_appearance'))
    OR (id IN ('staff_permissions', 'support_whatsapp', 'pinned_ads', 'smart_browse_3d') AND public.is_primary_or_admin_staff())
  );

-- 4.4 category_frame_settings RLS + sensitive column protection
ALTER TABLE public.category_frame_settings ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.category_frame_settings FROM anon, authenticated;
GRANT SELECT (
  category_key, image_url, background_color, frame_width_dp,
  frame_height_dp, text_color, text_size_sp,
  text_shadow_color, text_shadow_size, updated_at
) ON TABLE public.category_frame_settings TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON TABLE public.category_frame_settings TO anon, authenticated;
REVOKE SELECT (updated_by_email) ON TABLE public.category_frame_settings FROM anon, authenticated;

DROP POLICY IF EXISTS "Public can read category frames" ON public.category_frame_settings;
CREATE POLICY "Public can read category frames"
  ON public.category_frame_settings FOR SELECT TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "Appearance staff can manage category frames" ON public.category_frame_settings;
CREATE POLICY "Appearance staff can manage category frames"
  ON public.category_frame_settings FOR ALL TO anon, authenticated
  USING (public.has_staff_permission('manage_appearance'))
  WITH CHECK (public.has_staff_permission('manage_appearance'));

-- 4.5 category_icons RLS + sensitive column protection
ALTER TABLE public.category_icons ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.category_icons FROM anon, authenticated;
GRANT SELECT (category_key, image_url, updated_at) ON TABLE public.category_icons TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON TABLE public.category_icons TO anon, authenticated;
REVOKE SELECT (updated_by_email) ON TABLE public.category_icons FROM anon, authenticated;

DROP POLICY IF EXISTS "Public can read category icons" ON public.category_icons;
CREATE POLICY "Public can read category icons"
  ON public.category_icons FOR SELECT TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "Appearance staff can manage category icons" ON public.category_icons;
CREATE POLICY "Appearance staff can manage category icons"
  ON public.category_icons FOR ALL TO anon, authenticated
  USING (public.has_staff_permission('manage_appearance'))
  WITH CHECK (public.has_staff_permission('manage_appearance'));

-- 4.6 top_ads_settings RLS + sensitive column protection
ALTER TABLE public.top_ads_settings ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.top_ads_settings FROM anon, authenticated;
GRANT SELECT (id, is_visible, updated_at) ON TABLE public.top_ads_settings TO anon, authenticated;
GRANT INSERT, UPDATE ON TABLE public.top_ads_settings TO anon, authenticated;
REVOKE SELECT (updated_by_email) ON TABLE public.top_ads_settings FROM anon, authenticated;

DROP POLICY IF EXISTS "Public can read top ads visibility" ON public.top_ads_settings;
CREATE POLICY "Public can read top ads visibility"
  ON public.top_ads_settings FOR SELECT TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "Appearance staff can manage top ads visibility" ON public.top_ads_settings;
CREATE POLICY "Appearance staff can manage top ads visibility"
  ON public.top_ads_settings FOR ALL TO anon, authenticated
  USING (public.has_staff_permission('manage_appearance'))
  WITH CHECK (public.has_staff_permission('manage_appearance'));

-- 4.7 banners RLS + sensitive column protection
ALTER TABLE public.banners ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.banners FROM anon, authenticated;
GRANT SELECT (
  id, image_url, title, link_url, duration_seconds,
  display_effect, sort_order, is_active, auto_repeat_reveal, created_at, updated_at
) ON TABLE public.banners TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON TABLE public.banners TO anon, authenticated;
REVOKE SELECT (updated_by_email) ON TABLE public.banners FROM anon, authenticated;

DROP POLICY IF EXISTS "Public can read active banners and staff can read all" ON public.banners;
CREATE POLICY "Public can read active banners and staff can read all"
  ON public.banners FOR SELECT TO anon, authenticated
  USING (is_active = true OR public.has_staff_permission('manage_appearance'));

DROP POLICY IF EXISTS "Appearance staff can manage banners" ON public.banners;
CREATE POLICY "Appearance staff can manage banners"
  ON public.banners FOR ALL TO anon, authenticated
  USING (public.has_staff_permission('manage_appearance'))
  WITH CHECK (public.has_staff_permission('manage_appearance'));

-- 4.8 ads RLS
ALTER TABLE public.ads ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.ads FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.ads TO anon, authenticated;

DROP POLICY IF EXISTS "Public can view ads" ON public.ads;
CREATE POLICY "Public can view ads"
  ON public.ads FOR SELECT TO anon, authenticated
  USING (true);

DROP POLICY IF EXISTS "Active users can insert own ads" ON public.ads;
CREATE POLICY "Active users can insert own ads"
  ON public.ads FOR INSERT TO anon, authenticated
  WITH CHECK (
    firebase_uid = public.current_firebase_uid()
    AND public.can_current_user_post()
  );

DROP POLICY IF EXISTS "Owners can update own ads" ON public.ads;
CREATE POLICY "Owners can update own ads"
  ON public.ads FOR UPDATE TO anon, authenticated
  USING (
    public.can_current_user_post()
    AND (
      firebase_uid = public.current_firebase_uid()
      OR (
        firebase_uid IS NULL
        AND EXISTS (
          SELECT 1 FROM public.profiles p
          WHERE p.id = ads.user_id
            AND p.firebase_uid = public.current_firebase_uid()
        )
      )
    )
  )
  WITH CHECK (
    public.can_current_user_post()
    AND firebase_uid = public.current_firebase_uid()
  );

DROP POLICY IF EXISTS "Owners and delete_ads staff can delete ads" ON public.ads;
CREATE POLICY "Owners and delete_ads staff can delete ads"
  ON public.ads FOR DELETE TO anon, authenticated
  USING (
    public.has_staff_permission('delete_ads')
    OR (
      NOT EXISTS (
        SELECT 1 FROM public.profiles p
        WHERE p.firebase_uid = public.current_firebase_uid()
          AND COALESCE(p.is_deleted, false) = true
      )
      AND (
        firebase_uid = public.current_firebase_uid()
        OR (
          firebase_uid IS NULL
          AND EXISTS (
            SELECT 1 FROM public.profiles p
            WHERE p.id = ads.user_id
              AND p.firebase_uid = public.current_firebase_uid()
          )
        )
      )
    )
  );

-- 4.9 chat_messages RLS (all writes go through hardened RPCs below)
ALTER TABLE public.chat_messages ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.chat_messages FROM anon, authenticated;
GRANT SELECT ON TABLE public.chat_messages TO anon, authenticated;

DROP POLICY IF EXISTS "Participants can view own chat messages" ON public.chat_messages;
CREATE POLICY "Participants can view own chat messages"
  ON public.chat_messages FOR SELECT TO anon, authenticated
  USING (
    sender_uid = public.current_firebase_uid()
    OR recipient_uid = public.current_firebase_uid()
  );

-- 4.10 store_statuses & store_status_views RLS
ALTER TABLE public.store_statuses ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.store_statuses FROM anon, authenticated;
GRANT SELECT, INSERT, DELETE ON TABLE public.store_statuses TO anon, authenticated;

DROP POLICY IF EXISTS "Public can view active statuses" ON public.store_statuses;
CREATE POLICY "Public can view active statuses"
  ON public.store_statuses FOR SELECT TO anon, authenticated
  USING (
    expires_at > now()
    OR firebase_uid = public.current_firebase_uid()
    OR public.has_staff_permission('delete_statuses')
  );

DROP POLICY IF EXISTS "Users can publish own statuses" ON public.store_statuses;
CREATE POLICY "Users can publish own statuses"
  ON public.store_statuses FOR INSERT TO anon, authenticated
  WITH CHECK (
    firebase_uid = public.current_firebase_uid()
    AND public.can_current_user_post()
  );

DROP POLICY IF EXISTS "Owners and staff can delete statuses" ON public.store_statuses;
CREATE POLICY "Owners and staff can delete statuses"
  ON public.store_statuses FOR DELETE TO anon, authenticated
  USING (
    firebase_uid = public.current_firebase_uid()
    OR public.has_staff_permission('delete_statuses')
  );

ALTER TABLE public.store_status_views ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.store_status_views FROM anon, authenticated;
GRANT SELECT ON TABLE public.store_status_views TO anon, authenticated;

DROP POLICY IF EXISTS "Users can view own status views" ON public.store_status_views;
CREATE POLICY "Users can view own status views"
  ON public.store_status_views FOR SELECT TO anon, authenticated
  USING (
    viewer_key = public.current_firebase_uid()
    OR public.has_staff_permission('delete_statuses')
  );

-- 4.11 contact_messages RLS
ALTER TABLE public.contact_messages ENABLE ROW LEVEL SECURITY;
REVOKE ALL ON TABLE public.contact_messages FROM anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.contact_messages TO anon, authenticated;

DROP POLICY IF EXISTS "Anyone can submit valid support contact message" ON public.contact_messages;
CREATE POLICY "Anyone can submit valid support contact message"
  ON public.contact_messages FOR INSERT TO anon, authenticated
  WITH CHECK (
    LENGTH(BTRIM(sender_name)) > 0
    AND LENGTH(BTRIM(phone_or_email)) > 0
    AND LENGTH(BTRIM(message)) > 0
    AND (firebase_uid IS NULL OR firebase_uid = public.current_firebase_uid())
  );

DROP POLICY IF EXISTS "Owners and support staff can view support messages" ON public.contact_messages;
CREATE POLICY "Owners and support staff can view support messages"
  ON public.contact_messages FOR SELECT TO anon, authenticated
  USING (
    (firebase_uid IS NOT NULL AND firebase_uid = public.current_firebase_uid())
    OR public.has_staff_permission('manage_support')
  );

DROP POLICY IF EXISTS "Support staff can update support messages" ON public.contact_messages;
CREATE POLICY "Support staff can update support messages"
  ON public.contact_messages FOR UPDATE TO anon, authenticated
  USING (public.has_staff_permission('manage_support'))
  WITH CHECK (public.has_staff_permission('manage_support'));

DROP POLICY IF EXISTS "Support staff can delete support messages" ON public.contact_messages;
CREATE POLICY "Support staff can delete support messages"
  ON public.contact_messages FOR DELETE TO anon, authenticated
  USING (public.has_staff_permission('manage_support'));

-- ----------------------------------------------------------------------------
-- 5) Hardened RPCs (Chat, Status Views, Moderation & Verification)
-- ----------------------------------------------------------------------------

-- 5.1 get_my_chat_messages
CREATE OR REPLACE FUNCTION public.get_my_chat_messages(p_ad_id text)
RETURNS TABLE (
  id uuid,
  ad_id text,
  sender_uid text,
  recipient_uid text,
  sender_name text,
  body text,
  read_at timestamptz,
  created_at timestamptz
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_ad text := NULLIF(BTRIM(COALESCE(p_ad_id, '')), '');
BEGIN
  IF v_uid IS NULL OR v_ad IS NULL THEN
    RETURN;
  END IF;

  RETURN QUERY
  SELECT
    cm.id,
    cm.ad_id::text,
    cm.sender_uid::text,
    cm.recipient_uid::text,
    cm.sender_name::text,
    cm.body::text,
    cm.read_at,
    cm.created_at
  FROM public.chat_messages cm
  WHERE cm.ad_id::text = v_ad
    AND (cm.sender_uid = v_uid OR cm.recipient_uid = v_uid)
    AND cm.sender_uid <> cm.recipient_uid
  ORDER BY cm.created_at ASC
  LIMIT 500;
END;
$$;

REVOKE ALL ON FUNCTION public.get_my_chat_messages(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_chat_messages(text) TO anon, authenticated;

-- 5.2 get_my_chat_unread_counts
CREATE OR REPLACE FUNCTION public.get_my_chat_unread_counts()
RETURNS TABLE (
  ad_id text,
  unread_count integer
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
BEGIN
  IF v_uid IS NULL THEN
    RETURN;
  END IF;

  RETURN QUERY
  SELECT
    cm.ad_id::text AS ad_id,
    COUNT(*)::integer AS unread_count
  FROM public.chat_messages cm
  WHERE cm.recipient_uid = v_uid
    AND cm.sender_uid <> v_uid
    AND cm.read_at IS NULL
  GROUP BY cm.ad_id::text;
END;
$$;

REVOKE ALL ON FUNCTION public.get_my_chat_unread_counts() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.get_my_chat_unread_counts() TO anon, authenticated;

-- 5.3 mark_my_chat_messages_read
CREATE OR REPLACE FUNCTION public.mark_my_chat_messages_read(
  p_ad_id text,
  p_other_firebase_uid text
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_ad text := NULLIF(BTRIM(COALESCE(p_ad_id, '')), '');
  v_other text := NULLIF(BTRIM(COALESCE(p_other_firebase_uid, '')), '');
BEGIN
  IF v_uid IS NULL OR v_ad IS NULL OR v_other IS NULL OR v_other = v_uid THEN
    RETURN;
  END IF;

  UPDATE public.chat_messages cm
     SET read_at = now()
   WHERE cm.ad_id::text = v_ad
     AND cm.recipient_uid = v_uid
     AND cm.sender_uid = v_other
     AND cm.read_at IS NULL;
END;
$$;

REVOKE ALL ON FUNCTION public.mark_my_chat_messages_read(text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.mark_my_chat_messages_read(text, text) TO anon, authenticated;

-- 5.4 send_chat_message
CREATE OR REPLACE FUNCTION public.send_chat_message(
  p_ad_id text,
  p_recipient_firebase_uid text,
  p_body text,
  p_sender_name text DEFAULT 'مستخدم'
)
RETURNS uuid
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_ad text := NULLIF(BTRIM(COALESCE(p_ad_id, '')), '');
  v_recipient text := NULLIF(BTRIM(COALESCE(p_recipient_firebase_uid, '')), '');
  v_body text := BTRIM(COALESCE(p_body, ''));
  v_sender_name text := COALESCE(NULLIF(LEFT(BTRIM(COALESCE(p_sender_name, '')), 100), ''), 'مستخدم');
  v_ad_is_uuid boolean := false;
  v_msg_id uuid;
BEGIN
  IF v_uid IS NULL THEN
    RAISE EXCEPTION 'سجّل الدخول لاستخدام الدردشة الخاصة' USING ERRCODE = '42501';
  END IF;
  IF NOT public.can_current_user_message() THEN
    RAISE EXCEPTION 'تم تقييد حسابك أو حذفه ولا يمكنك إرسال رسائل' USING ERRCODE = '42501';
  END IF;
  IF v_ad IS NULL OR v_recipient IS NULL OR v_recipient = v_uid THEN
    RAISE EXCEPTION 'بيانات المحادثة أو المستلم غير صالحة' USING ERRCODE = '22023';
  END IF;
  IF v_body = '' OR LENGTH(v_body) > 4000 THEN
    RAISE EXCEPTION 'الرسالة فارغة أو تتجاوز الحد المسموح' USING ERRCODE = '22023';
  END IF;

  SELECT (c.data_type = 'uuid')
    INTO v_ad_is_uuid
    FROM information_schema.columns c
   WHERE c.table_schema = 'public'
     AND c.table_name = 'chat_messages'
     AND c.column_name = 'ad_id'
   LIMIT 1;

  IF COALESCE(v_ad_is_uuid, false) THEN
    INSERT INTO public.chat_messages (ad_id, sender_uid, recipient_uid, sender_name, body)
    VALUES (v_ad::uuid, v_uid, v_recipient, v_sender_name, v_body)
    RETURNING id INTO v_msg_id;
  ELSE
    INSERT INTO public.chat_messages (ad_id, sender_uid, recipient_uid, sender_name, body)
    VALUES (v_ad, v_uid, v_recipient, v_sender_name, v_body)
    RETURNING id INTO v_msg_id;
  END IF;

  RETURN v_msg_id;
END;
$$;

REVOKE ALL ON FUNCTION public.send_chat_message(text, text, text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.send_chat_message(text, text, text, text) TO anon, authenticated;

-- 5.5 record_store_status_view
CREATE OR REPLACE FUNCTION public.record_store_status_view(
  p_status_id text,
  p_device_key text
)
RETURNS integer
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_status_uuid uuid;
  v_viewer text := COALESCE(public.current_firebase_uid(), NULLIF(LEFT(BTRIM(COALESCE(p_device_key, '')), 160), ''));
  v_inserted_id uuid;
  v_views integer;
BEGIN
  BEGIN
    v_status_uuid := BTRIM(COALESCE(p_status_id, ''))::uuid;
  EXCEPTION WHEN OTHERS THEN
    RETURN NULL;
  END;

  IF NOT EXISTS (SELECT 1 FROM public.store_statuses WHERE id = v_status_uuid) THEN
    RETURN NULL;
  END IF;

  IF v_viewer IS NULL THEN
    SELECT views_count INTO v_views FROM public.store_statuses WHERE id = v_status_uuid;
    RETURN v_views;
  END IF;

  INSERT INTO public.store_status_views (status_id, viewer_key)
  VALUES (v_status_uuid, v_viewer)
  ON CONFLICT (status_id, viewer_key) DO NOTHING
  RETURNING id INTO v_inserted_id;

  IF v_inserted_id IS NOT NULL THEN
    UPDATE public.store_statuses
       SET views_count = COALESCE(views_count, 0) + 1
     WHERE id = v_status_uuid
    RETURNING views_count INTO v_views;
  ELSE
    SELECT views_count INTO v_views
      FROM public.store_statuses
     WHERE id = v_status_uuid;
  END IF;

  RETURN COALESCE(v_views, 0);
END;
$$;

REVOKE ALL ON FUNCTION public.record_store_status_view(text, text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.record_store_status_view(text, text) TO anon, authenticated;

-- 5.6 set_user_restrictions
CREATE OR REPLACE FUNCTION public.set_user_restrictions(
  p_user_id text,
  p_is_restricted boolean,
  p_restrict_posting boolean,
  p_restrict_messaging boolean
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_uid text := public.current_firebase_uid();
  v_target text := NULLIF(BTRIM(COALESCE(p_user_id, '')), '');
  v_updated_id uuid;
  v_target_email text;
  v_target_uid text;
BEGIN
  IF v_uid IS NULL OR NOT public.has_staff_permission('manage_restrictions') THEN
    RETURN jsonb_build_object('success', false, 'error', 'لا تملك صلاحية تقييد ومنع المستخدمين');
  END IF;
  IF v_target IS NULL THEN
    RETURN jsonb_build_object('success', false, 'error', 'معرف المستخدم غير صالح');
  END IF;

  SELECT id, LOWER(COALESCE(email, '')), firebase_uid
    INTO v_updated_id, v_target_email, v_target_uid
    FROM public.profiles
   WHERE id::text = v_target OR firebase_uid = v_target
   LIMIT 1;

  IF v_updated_id IS NULL THEN
    RETURN jsonb_build_object('success', false, 'error', 'لم يتم العثور على المستخدم');
  END IF;
  IF v_target_uid = v_uid THEN
    RETURN jsonb_build_object('success', false, 'error', 'لا يمكنك تقييد حسابك الحالي');
  END IF;
  IF v_target_email = 'harib1store@gmail.com' THEN
    RETURN jsonb_build_object('success', false, 'error', 'لا يمكن تقييد حساب الأدمن الأساسي');
  END IF;

  UPDATE public.profiles
     SET is_restricted = COALESCE(p_is_restricted, false),
         restrict_posting = COALESCE(p_restrict_posting, false),
         restrict_messaging = COALESCE(p_restrict_messaging, false),
         moderation_updated_at = now()
   WHERE id = v_updated_id;

  RETURN jsonb_build_object('success', true);
END;
$$;

REVOKE ALL ON FUNCTION public.set_user_restrictions(text, boolean, boolean, boolean) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_user_restrictions(text, boolean, boolean, boolean) TO anon, authenticated;

-- 5.7 set_user_verified_badge
CREATE OR REPLACE FUNCTION public.set_user_verified_badge(
  p_user_id text,
  p_verified boolean
)
RETURNS jsonb
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
  v_target text := NULLIF(BTRIM(COALESCE(p_user_id, '')), '');
  v_updated_id uuid;
BEGIN
  IF NOT public.is_primary_or_admin_staff() THEN
    RETURN jsonb_build_object('success', false, 'error', 'إدارة شارة التوثيق متاحة للأدمن العام فقط');
  END IF;
  IF v_target IS NULL THEN
    RETURN jsonb_build_object('success', false, 'error', 'معرف المستخدم غير صالح');
  END IF;

  UPDATE public.profiles
     SET verified_badge = COALESCE(p_verified, false),
         moderation_updated_at = now()
   WHERE id::text = v_target OR firebase_uid = v_target
  RETURNING id INTO v_updated_id;

  IF v_updated_id IS NULL THEN
    RETURN jsonb_build_object('success', false, 'error', 'لم يتم العثور على المستخدم');
  END IF;

  RETURN jsonb_build_object('success', true);
END;
$$;

REVOKE ALL ON FUNCTION public.set_user_verified_badge(text, boolean) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.set_user_verified_badge(text, boolean) TO anon, authenticated;

-- ----------------------------------------------------------------------------
-- 6) Storage Bucket (ads-images) & Folder-Scoped RLS Policies
-- ----------------------------------------------------------------------------
INSERT INTO storage.buckets (id, name, public)
VALUES ('ads-images', 'ads-images', true)
ON CONFLICT (id) DO UPDATE SET public = true;

DROP POLICY IF EXISTS "Public read ads-images" ON storage.objects;
CREATE POLICY "Public read ads-images"
  ON storage.objects FOR SELECT TO anon, authenticated
  USING (bucket_id = 'ads-images');

DROP POLICY IF EXISTS "Users can upload own ad and status images" ON storage.objects;
CREATE POLICY "Users can upload own ad and status images"
  ON storage.objects FOR INSERT TO anon, authenticated
  WITH CHECK (
    bucket_id = 'ads-images'
    AND (storage.foldername(name))[1] = public.current_firebase_uid()
    AND public.can_current_user_post()
  );

DROP POLICY IF EXISTS "Appearance staff can upload branding assets" ON storage.objects;
CREATE POLICY "Appearance staff can upload branding assets"
  ON storage.objects FOR INSERT TO anon, authenticated
  WITH CHECK (
    bucket_id = 'ads-images'
    AND (storage.foldername(name))[1] IN ('top-ads', 'category-frames', 'category-icons', 'header-backgrounds')
    AND public.has_staff_permission('manage_appearance')
  );

DROP POLICY IF EXISTS "Owners and authorized staff can delete ads-images objects" ON storage.objects;
CREATE POLICY "Owners and authorized staff can delete ads-images objects"
  ON storage.objects FOR DELETE TO anon, authenticated
  USING (
    bucket_id = 'ads-images'
    AND (
      (storage.foldername(name))[1] = public.current_firebase_uid()
      OR (
        (storage.foldername(name))[1] IN ('top-ads', 'category-frames', 'category-icons', 'header-backgrounds')
        AND public.has_staff_permission('manage_appearance')
      )
      OR (
        (storage.foldername(name))[1] NOT IN ('top-ads', 'category-frames', 'category-icons', 'header-backgrounds')
        AND (public.has_staff_permission('delete_ads') OR public.has_staff_permission('delete_statuses'))
      )
    )
  );
