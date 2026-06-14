-- ──────────────────────────────────────────────────────────────────────────
-- Layout config cho landing tenant (L1: bật/tắt + sắp xếp lại thứ tự section).
--
-- WHY 1 cot JSON (khong bang rieng):
--   Day la mang co thu tu [{key, enabled}, ...] — nho, luon load cung TenantSetting,
--   khong ai query doc lap. Mirror pass_configs/bank_accounts cua Partner (JSON column,
--   tranh JOIN thua). NULL = tenant chua tuy bien → FE render thu tu mac dinh cua template.
-- ──────────────────────────────────────────────────────────────────────────

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS layout_config TEXT;
