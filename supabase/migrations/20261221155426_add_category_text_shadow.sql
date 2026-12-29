-- Category frame text shadow settings.
-- Reconstructed as an idempotent migration from the live schema.
-- Safe for databases where these columns already exist.

ALTER TABLE public.category_frame_settings
  ADD COLUMN IF NOT EXISTS text_shadow_color text NOT NULL DEFAULT '#000000',
  ADD COLUMN IF NOT EXISTS text_shadow_size double precision NOT NULL DEFAULT 4;

COMMENT ON COLUMN public.category_frame_settings.text_shadow_color
  IS 'Shadow color used for category frame labels.';
COMMENT ON COLUMN public.category_frame_settings.text_shadow_size
  IS 'Shadow radius/size used for category frame labels.';
