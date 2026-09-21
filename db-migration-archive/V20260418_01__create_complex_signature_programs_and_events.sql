-- =============================================================================
-- MoovPark — Migration: Complex showcase tables
-- Target DB: PostgreSQL
--
-- WHY script này khi đã có ddl-auto: update?
-- -> Ghi nhận schema change rõ ràng để review, rollback, hoặc chạy tay khi
--    tắt ddl-auto lúc đưa production (best practice là tắt ddl-auto ở prod).
--    Hibernate sẽ tự tạo bảng khi app start — script chỉ dùng tham chiếu.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- complex_signature_programs
--   Signature programs của Complex (Moov Sports, Moov S.T.E.A.M, ...).
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complex_signature_programs (
    id              SERIAL PRIMARY KEY,
    partner_id      INT             NOT NULL,
    name            VARCHAR(255)    NOT NULL,
    short_desc      TEXT            NULL,
    icon            VARCHAR(50)     NULL,
    image           TEXT            NULL,
    theme_color     VARCHAR(20)     NULL,
    display_order   INT             NOT NULL DEFAULT 0,
    is_published    BOOLEAN         NOT NULL DEFAULT TRUE,
    gallery         TEXT            NULL,   -- JSON array of string
    created_at      TIMESTAMP       NULL,
    updated_at      TIMESTAMP       NULL,
    CONSTRAINT fk_complex_sig_prog_partner
        FOREIGN KEY (partner_id) REFERENCES partners(id)
);

CREATE INDEX IF NOT EXISTS ix_complex_sig_prog_partner
    ON complex_signature_programs(partner_id, is_published, display_order);

-- ---------------------------------------------------------------------------
-- complex_events
--   Showcase events (Birthday Party service, Sports Day, Family Day, Workshop...).
--   start_date / end_date nullable → null = dịch vụ luôn sẵn sàng.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complex_events (
    id              SERIAL PRIMARY KEY,
    partner_id      INT             NOT NULL,
    title           VARCHAR(255)    NOT NULL,
    tag             VARCHAR(100)    NULL,
    description     TEXT            NULL,
    cover_image     TEXT            NULL,
    gallery         TEXT            NULL,   -- JSON array of string
    start_date      TIMESTAMP       NULL,
    end_date        TIMESTAMP       NULL,
    location        VARCHAR(100)    NULL,
    cta_text        VARCHAR(100)    NULL,
    cta_phone       VARCHAR(50)     NULL,
    is_published    BOOLEAN         NOT NULL DEFAULT TRUE,
    display_order   INT             NOT NULL DEFAULT 0,
    created_at      TIMESTAMP       NULL,
    updated_at      TIMESTAMP       NULL,
    CONSTRAINT fk_complex_events_partner
        FOREIGN KEY (partner_id) REFERENCES partners(id)
);

CREATE INDEX IF NOT EXISTS ix_complex_events_partner
    ON complex_events(partner_id, is_published, display_order);

CREATE INDEX IF NOT EXISTS ix_complex_events_timerange
    ON complex_events(partner_id, start_date, end_date);

-- ---------------------------------------------------------------------------
-- ROLLBACK (chạy tay nếu cần revert)
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS complex_events;
-- DROP TABLE IF EXISTS complex_signature_programs;
