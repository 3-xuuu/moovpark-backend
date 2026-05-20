-- Them cot luu i18n map cho Event.ctaText.
-- WHY tach cot rieng thay vi reuse description_i18n? CtaText la button label
--   ngan, dich theo phong cach khac (imperative, ngan gon) so voi description.
--   Goi Azure dich rieng → output chinh xac hon, va admin co the review/sua tach biet.
-- Target DB: PostgreSQL
ALTER TABLE events
    ADD COLUMN IF NOT EXISTS cta_text_i18n TEXT NULL;
