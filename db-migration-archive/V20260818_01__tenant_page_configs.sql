-- ============================================================================
-- V20260818_01: page_configs cho tenant_settings — Lat 04 cua Tenant Page
--   Builder. Mo rong layout_config (chi ap dung trang chu) sang tung trang
--   con (/faq, /teachers, /gallery, /reviews, /schedule, ...): tenant tu bat/
--   tat + sap xep section cua TUNG TRANG, khong chi trang chu.
--
-- WHY Map<pageKey, List<LayoutSection>> (khong phai 1 List rieng nhu
--   layout_config)?
--   -> Trang chu chi co 1 danh sach section. Trang con co NHIEU trang (hien
--      16 route), moi trang can 1 danh sach rieng. Map giu 1 cot JSON duy
--      nhat thay vi 16 cot rieng (them trang moi khong can migration).
--
-- WHY tai dung record LayoutSection (khong tao PageSection rieng)?
--   -> Shape giong het (key/enabled/options) — 1 section trong trang con van
--      la "1 section co san cua template, bat/tat/co options". Dung chung
--      giup editor tai dung nguyen component keo-tha cua layout_config.
--
-- WHY KHONG co cot _i18n (khac landing_copy/nav_config/content_blocks)?
--   -> Mirror layout_config: page_configs chi la CAU TRUC (key/enabled/
--      options), khong chua TEXT can dich. Section tu render text cua no
--      qua dictionary — khong co gi trong cot nay can Azure dich.
--
-- WHY page_configs_draft nhung KHONG co page_configs_i18n_draft?
--   -> Cung ly do tren, mirror layout_config_draft (cung khong co i18n
--      draft) — chi landing_copy/nav_config/content_blocks moi can vi
--      chung MANG text.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS page_configs       TEXT,
    ADD COLUMN IF NOT EXISTS page_configs_draft TEXT;
