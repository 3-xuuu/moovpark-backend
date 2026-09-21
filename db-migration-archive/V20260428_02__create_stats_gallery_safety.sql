-- =============================================================================
-- MoovPark — Migration: stats / gallery_images / safety_pillars
-- Target DB: PostgreSQL
--
-- WHY gop 3 bang vao 1 migration?
-- -> Cung phat hanh chung trong 1 sprint (UI showcase enhancement). Roll-out
--    + rollback se atomic, tranh truong hop chay 2/3 migration roi loi.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- stats — KPI counter trip o landing
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS stats (
    id              SERIAL PRIMARY KEY,
    partner_id      INT             NOT NULL,
    icon_name       VARCHAR(50)     NULL,
    value           BIGINT          NOT NULL DEFAULT 0,
    suffix          VARCHAR(10)     NULL,
    label           VARCHAR(255)    NOT NULL,
    label_i18n      TEXT            NULL,
    accent          VARCHAR(20)     NULL,
    display_order   INT             NOT NULL DEFAULT 0,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NULL,
    updated_at      TIMESTAMP       NULL,
    CONSTRAINT fk_stats_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
);

CREATE INDEX IF NOT EXISTS ix_stats_partner_active_order
    ON stats(partner_id, is_active, display_order);

-- ---------------------------------------------------------------------------
-- gallery_images — virtual tour hinh anh co so
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS gallery_images (
    id              SERIAL PRIMARY KEY,
    partner_id      INT             NOT NULL,
    url             TEXT            NOT NULL,
    alt             VARCHAR(255)    NULL,
    caption         VARCHAR(255)    NULL,
    caption_i18n    TEXT            NULL,
    display_order   INT             NOT NULL DEFAULT 0,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NULL,
    updated_at      TIMESTAMP       NULL,
    CONSTRAINT fk_gallery_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
);

CREATE INDEX IF NOT EXISTS ix_gallery_partner_active_order
    ON gallery_images(partner_id, is_active, display_order);

-- ---------------------------------------------------------------------------
-- safety_pillars — cam ket an toan hien thi tren landing
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS safety_pillars (
    id                  SERIAL PRIMARY KEY,
    partner_id          INT             NOT NULL,
    icon_name           VARCHAR(50)     NULL,
    title               VARCHAR(255)    NOT NULL,
    title_i18n          TEXT            NULL,
    description         TEXT            NOT NULL,
    description_i18n    TEXT            NULL,
    accent              VARCHAR(20)     NULL,
    display_order       INT             NOT NULL DEFAULT 0,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP       NULL,
    updated_at          TIMESTAMP       NULL,
    CONSTRAINT fk_safety_pillars_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
);

CREATE INDEX IF NOT EXISTS ix_safety_pillars_partner_active_order
    ON safety_pillars(partner_id, is_active, display_order);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS safety_pillars;
-- DROP TABLE IF EXISTS gallery_images;
-- DROP TABLE IF EXISTS stats;
