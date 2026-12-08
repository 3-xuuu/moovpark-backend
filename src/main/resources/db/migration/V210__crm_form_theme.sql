-- Giao dien rieng cua tung form: logo, anh bia, mau nhan, mau nen, chan trang.
-- Logo va anh bia la URL cua file da tai len kho cong khai cua he thong (dich vu kiem tien to khi luu).
-- Mau la #RRGGBB; neu de trong thi dung mau MoovPark mac dinh.
-- So V210 lay sau V209; kiem flyway_schema_history tren prod truoc khi merge.

ALTER TABLE crm_forms
    ADD COLUMN theme_logo_url   VARCHAR(500),
    ADD COLUMN theme_cover_url  VARCHAR(500),
    ADD COLUMN theme_accent     VARCHAR(7),
    ADD COLUMN theme_background VARCHAR(7),
    ADD COLUMN theme_footer     VARCHAR(1000),
    ADD CONSTRAINT crm_forms_theme_accent_chk CHECK (theme_accent IS NULL OR theme_accent ~ '^#[0-9a-fA-F]{6}$'),
    ADD CONSTRAINT crm_forms_theme_bg_chk CHECK (theme_background IS NULL OR theme_background ~ '^#[0-9a-fA-F]{6}$');
