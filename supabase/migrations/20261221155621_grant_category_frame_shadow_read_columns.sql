-- Public read access for category frame shadow appearance fields only.
-- The table already has a public SELECT RLS policy for visible category frames.
-- Keep audit identity (updated_by_email) unavailable for public SELECT.

GRANT SELECT (category_key, image_url, background_color, frame_width_dp,
              frame_height_dp, text_color, text_size_sp,
              text_shadow_color, text_shadow_size, updated_at)
ON TABLE public.category_frame_settings TO anon, authenticated;

REVOKE SELECT (updated_by_email)
ON TABLE public.category_frame_settings FROM anon, authenticated;
