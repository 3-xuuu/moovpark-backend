-- ============================================================================
-- V20260815_03: Top bar thong bao (Pha D — header sua duoc, lat dau tien).
--
-- WHY chi 1 lat nho (top bar) thay vi full header_config/nav ngay?
--   Nav dang la JSX cung 100% o CA 4 template — sua an toan can (1) TenantFeatures
--   (A2, CHUA lam) de biet link nao hop le theo goi, (2) preview de kiem thi giac
--   4 template cung luc (khong co kha nang xem browser trong phien nay). Top bar
--   la tinh nang MOI HOAN TOAN (khong sua nav cu) — rui ro thap, co gia tri ngay,
--   khong phu thuoc A2.
--
-- WHY 4 cot rieng (khong phai 1 JSON record nhu HeaderConfig da phac thao trong
-- plan)? -> Shape co dinh (khong phai list) -> mirror slogan/sloganI18n (cot rieng
-- + i18n cache rieng), khong can JSON. Dung JSON record khi thuc su lam nav/footer
-- (list dong) o cac buoc D2+ sau nay.
--
-- WHY topBarText + topBarLinkLabel co i18n rieng con topBarLinkUrl/topBarTone thi
-- khong? -> URL/tone la token ky thuat (khong dich duoc, dich se pha link/gia tri
-- enum), giong pattern icon ".icon" trong landing_copy da co.
-- ============================================================================

ALTER TABLE tenant_settings
    ADD COLUMN IF NOT EXISTS top_bar_text            VARCHAR(200),
    ADD COLUMN IF NOT EXISTS top_bar_text_i18n        TEXT,
    ADD COLUMN IF NOT EXISTS top_bar_link_label       VARCHAR(60),
    ADD COLUMN IF NOT EXISTS top_bar_link_label_i18n  TEXT,
    ADD COLUMN IF NOT EXISTS top_bar_link_url         VARCHAR(500),
    ADD COLUMN IF NOT EXISTS top_bar_tone             VARCHAR(20);

-- NULL top_bar_text = khong hien top bar (mac dinh) -> 0 thay doi hien thi cho
-- moi tenant hien tai, tenant chi thay khi CHU DONG dien text.
