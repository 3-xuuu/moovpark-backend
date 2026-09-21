-- ============================================================================
-- V20260818_02: Pale color (B5 token-hoa, tiep tuc).
--
-- WHY them mau moi thay vi map #b0d6f7 vao primary/secondary/accent co san?
--   B5 (docs/TENANT_TEMPLATE_BUILDER_PLAN.md) dang thay hex cung trong
--   Standard bang CSS var --mp-*. #b0d6f7 (border/nen nhat, 65 cho trong
--   Standard) khong khop default cua bat ky mau nao trong 3 mau chinh (thu
--   color-mix() tu primary o moi ty le deu cho ra kenh mau khong dong nhat -
--   day la mau THAT SU khac he, khong phai ban nhat cua primary/secondary/
--   accent). Map tam vao 1 trong 3 mau se doi giao dien mac dinh ngay lap tuc
--   (thay doi thay duoc bang mat) - khong chap nhan duoc cho 1 lat token-hoa
--   von phai 0 doi hanh vi. Them token rieng la duong an toan duy nhat.
--
-- WHY nullable, khong default o DB?
--   NULL = tenant chua tuy bien -> FE (buildStandardThemeVars) tu fallback ve
--   default hex #b0d6f7 (STANDARD_DEFAULTS.pale) -> 0 tenant nao doi mau khi
--   migration nay chay, giong moi cot mau khac trong tenant_settings.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS pale_color VARCHAR(20);
