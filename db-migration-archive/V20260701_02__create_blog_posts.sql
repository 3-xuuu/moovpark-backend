-- Blog per-tenant (nhuong quyen & chi nhanh). PostgreSQL syntax.
-- Mirror cau truc faqs: source + *_i18n cache cho auto-translate.
CREATE TABLE IF NOT EXISTS blog_posts (
    id              SERIAL PRIMARY KEY,
    partner_id      INTEGER       NOT NULL,
    slug            VARCHAR(160)  NOT NULL,
    title           VARCHAR(255)  NOT NULL,
    title_i18n      TEXT,
    excerpt         TEXT,
    excerpt_i18n    TEXT,
    content         TEXT,
    content_i18n    TEXT,
    cover_image_url VARCHAR(255),
    category        VARCHAR(30)   DEFAULT 'GENERAL',
    display_order   INTEGER       DEFAULT 0,
    is_published    BOOLEAN       DEFAULT FALSE,
    published_at    TIMESTAMP,
    created_at      TIMESTAMP,
    updated_at      TIMESTAMP,
    CONSTRAINT uk_blog_partner_slug UNIQUE (partner_id, slug)
);

CREATE INDEX IF NOT EXISTS idx_blog_partner_published
    ON blog_posts (partner_id, is_published);
