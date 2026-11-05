-- Brand kit của thư CRM: logo, màu, font, thông tin công ty, mạng xã hội, kiểu chữ ký.
-- market_code NULL = bộ mặc định toàn cầu; mã nước (ISO-2 viết hoa) = ghi đè riêng cho nước đó.
-- Mọi cột giá trị đều NULL được: NULL nghĩa là "dùng giá trị của bộ mặc định, rồi tới cấu hình yml".
-- Không seed dòng nào: chưa có dòng thì thư dựng đúng như trước khi có bảng này.
CREATE TABLE crm_brand_kits (
    id                 SERIAL PRIMARY KEY,
    market_code        VARCHAR(2),
    brand_name         VARCHAR(80),
    logo_url           VARCHAR(500),
    logo_dark_url      VARCHAR(500),
    logo_width         INTEGER,
    primary_color      VARCHAR(7),
    secondary_color    VARCHAR(7),
    accent_color       VARCHAR(7),
    text_color         VARCHAR(7),
    page_bg_color      VARCHAR(7),
    footer_bg_color    VARCHAR(7),
    font_key           VARCHAR(20),
    company_name       VARCHAR(120),
    tagline            VARCHAR(160),
    legal_address      VARCHAR(400),
    site_url           VARCHAR(300),
    privacy_url        VARCHAR(300),
    -- JSON {"facebook":"https://...", ...}; TEXT thay vì JSONB vì chỉ đọc/ghi nguyên khối, không truy vấn bên trong.
    social             TEXT,
    footer_text        VARCHAR(500),
    signature_style    VARCHAR(10),
    revision           INTEGER   NOT NULL DEFAULT 0,
    updated_by_user_id INTEGER,
    created_at         TIMESTAMP NOT NULL DEFAULT now(),
    updated_at         TIMESTAMP NOT NULL DEFAULT now(),
    CONSTRAINT chk_crm_brand_kits_market CHECK (market_code IS NULL OR market_code ~ '^[A-Z]{2}$'),
    CONSTRAINT chk_crm_brand_kits_colors CHECK (
        (primary_color   IS NULL OR primary_color   ~ '^#[0-9a-fA-F]{6}$') AND
        (secondary_color IS NULL OR secondary_color ~ '^#[0-9a-fA-F]{6}$') AND
        (accent_color    IS NULL OR accent_color    ~ '^#[0-9a-fA-F]{6}$') AND
        (text_color      IS NULL OR text_color      ~ '^#[0-9a-fA-F]{6}$') AND
        (page_bg_color   IS NULL OR page_bg_color   ~ '^#[0-9a-fA-F]{6}$') AND
        (footer_bg_color IS NULL OR footer_bg_color ~ '^#[0-9a-fA-F]{6}$')),
    CONSTRAINT chk_crm_brand_kits_signature CHECK (signature_style IS NULL OR signature_style IN ('PLAIN', 'BRANDED')),
    CONSTRAINT chk_crm_brand_kits_logo_width CHECK (logo_width IS NULL OR logo_width BETWEEN 60 AND 400)
);

-- Mỗi nước một dòng, và đúng một dòng mặc định (NULL không bị unique của Postgres coi là trùng nên gộp thành '*').
CREATE UNIQUE INDEX uq_crm_brand_kits_market ON crm_brand_kits (COALESCE(market_code, '*'));
