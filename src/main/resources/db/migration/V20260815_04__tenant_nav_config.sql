-- ============================================================================
-- V20260815_04: nav_config — menu header tuy bien (Pha D2/D3, tiep sau top bar
-- o V20260815_03).
--
-- NULL nav_config = chua tuy bien -> FE tu sinh nav mac dinh qua
-- libs/tenant-nav.ts defaultNav() (giu nguyen 100% link/label/thu tu dang hardcode
-- trong 4 header hom nay -> 0 thay doi hien thi cho tenant hien tai).
--
-- WHY JSON List<NavItem> (khong phai cot rieng nhu top bar)?
--   -> Nav la LIST dong (tenant them/bot/doi thu tu muc menu) -> mirror layout_config
--      (List<LayoutSection>), khong phai shape co dinh nhu top bar.
--
-- WHY nav_config_i18n rieng, chua co UI ghi trong lan nay?
--   -> Ghi 1 lan chung migration voi cot data de D4 (editor) sau nay khong can them
--      migration nua. Composite key "<navItemId>.label" mirror landing_copy_i18n.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS nav_config       TEXT,
    ADD COLUMN IF NOT EXISTS nav_config_i18n  TEXT;
