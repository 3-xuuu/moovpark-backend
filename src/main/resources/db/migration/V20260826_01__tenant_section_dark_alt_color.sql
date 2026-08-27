-- ============================================================================
-- V20260826_01: section_dark_color / section_alt_color.
--
-- WHY 2 cot nay: FE (template-defaults.ts, tenant-page-client.tsx, ca 4 theme
--   mapper build*ThemeVars) da doc/ghi/gui field nay tu truoc (thuoc PATCH
--   UpdateProfileRequest) nhung TenantSetting entity chua tung co cot tuong
--   ung -> Jackson bind vao request record thanh cong nhung khong co noi
--   luu -> tenant sua 2 mau nay, luu "thanh cong", reload mat trang thai,
--   trang khong doi mau. Migration nay va dut diem bug do, khong doi hanh vi
--   mac dinh (NULL -> FE fallback ve default hex cua tung template, giong
--   moi cot mau khac).
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS section_dark_color VARCHAR(20),
    ADD COLUMN IF NOT EXISTS section_alt_color  VARCHAR(20);
