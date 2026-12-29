-- Top ads banner reveal repeat setting and expanded display_effect values.
-- Prepared strictly from the live schema of project niitdwgaeqnlgutnpxda.
-- Does NOT drop tables, delete rows, alter existing banner rows, or change RLS policies.
-- Do NOT execute automatically on production without explicit approval.

ALTER TABLE public.banners
  ADD COLUMN IF NOT EXISTS auto_repeat_reveal boolean
  NOT NULL DEFAULT false;

COMMENT ON COLUMN public.banners.auto_repeat_reveal
  IS 'When true, repeats the reveal animation for two phases on curtain_reveal and scan_reveal effects only.';

ALTER TABLE public.banners
  DROP CONSTRAINT IF EXISTS banners_display_effect_check;

ALTER TABLE public.banners
  ADD CONSTRAINT banners_display_effect_check
  CHECK (
    display_effect IN (
      'animated_media',
      'fade',
      'rotate',
      'pulse',
      'quadrants',
      'ken_burns',
      'glass_shine',
      'curtain_reveal',
      'scan_reveal',
      'perspective_fold',
      'shutter_blinds',
      'center_split'
    )
  );

GRANT SELECT (auto_repeat_reveal),
      INSERT (auto_repeat_reveal),
      UPDATE (auto_repeat_reveal)
ON TABLE public.banners TO anon, authenticated;
