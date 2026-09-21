-- =============================================================================
-- MoovPark — Migration: testimonials table
-- Target DB: PostgreSQL
--
-- WHY script nay khi da co ddl-auto: update?
-- -> Ghi nhan schema change ro rang de review, rollback, hoac chay tay khi
--    tat ddl-auto luc dua production. Hibernate se tu tao bang khi app start
--    — script chi dung tham chieu / source-of-truth khi prod tat ddl-auto.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- testimonials
--   Danh gia tu phu huynh / hoc vien hien thi tren landing page Standard.
--   Partner curate qua admin panel.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS testimonials (
    id                  SERIAL PRIMARY KEY,
    partner_id          INT             NOT NULL,
    customer_name       VARCHAR(255)    NOT NULL,
    customer_role       VARCHAR(255)    NULL,
    customer_role_i18n  TEXT            NULL,   -- JSON map { "en": "...", "vi": "..." }
    avatar              TEXT            NULL,
    rating              INT             NOT NULL DEFAULT 5,
    content             TEXT            NOT NULL,
    content_i18n        TEXT            NULL,   -- JSON map
    program             VARCHAR(255)    NULL,
    display_order       INT             NOT NULL DEFAULT 0,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP       NULL,
    updated_at          TIMESTAMP       NULL,
    CONSTRAINT fk_testimonials_partner
        FOREIGN KEY (partner_id) REFERENCES partners(id),
    CONSTRAINT ck_testimonials_rating CHECK (rating BETWEEN 1 AND 5)
);

-- WHY composite index? Public query luon filter partner_id + is_active,
-- order by display_order → covering index toi uu cho hot path.
CREATE INDEX IF NOT EXISTS ix_testimonials_partner_active_order
    ON testimonials(partner_id, is_active, display_order);

-- ---------------------------------------------------------------------------
-- ROLLBACK (chay tay neu can revert)
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS testimonials;
