-- Trang "Về chúng tôi" động (block builder, singleton per partner). PostgreSQL.
CREATE TABLE IF NOT EXISTS about_pages (
    id          SERIAL PRIMARY KEY,
    partner_id  INTEGER NOT NULL UNIQUE,
    is_enabled  BOOLEAN DEFAULT FALSE,
    blocks      TEXT,       -- JSON: List<AboutBlock> (source theo sourceLang)
    blocks_i18n TEXT,       -- JSON: Map<"<blockId>.<field>", Map<lang, text>>
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP
);
