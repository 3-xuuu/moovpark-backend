-- Trang giới thiệu nhượng quyền (singleton per partner). PostgreSQL.
CREATE TABLE IF NOT EXISTS franchise_pages (
    id                 SERIAL PRIMARY KEY,
    partner_id         INTEGER       NOT NULL UNIQUE,
    is_enabled         BOOLEAN       DEFAULT FALSE,
    hero_title         VARCHAR(255),
    hero_title_i18n    TEXT,
    hero_subtitle      TEXT,
    hero_subtitle_i18n TEXT,
    cover_image_url    VARCHAR(255),
    content            TEXT,
    content_i18n       TEXT,
    cta_heading        VARCHAR(255),
    created_at         TIMESTAMP,
    updated_at         TIMESTAMP
);
