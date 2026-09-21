-- ============================================================================
-- V20260817_01: Hero variant (Pha B4, lat dau tien).
--
-- WHY Hero KHONG di qua layoutConfig (mang LayoutSection)?
--   Hero la khung co dinh (khong cho an/doi cho) theo dung kien truc da chot o
--   tenant-layout.ts ("Hero/Header/Footer KHONG nam trong danh sach section").
--   Them 1 field rieng (mirror topBarTone) tranh phai dau tranh voi ngu nghia
--   enabled/supported/reorder cua LayoutSection - Hero chi can DUY NHAT 1 thuoc
--   tinh: dang dung bien the nao.
--
-- WHY nullable, khong default?
--   NULL = "classic" (bien the hien tai, khong doi gi ca) -> 0 tenant nao doi
--   giao dien khi migration nay chay. Chi hien khi tenant CHU DONG chon.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS hero_variant VARCHAR(20);
