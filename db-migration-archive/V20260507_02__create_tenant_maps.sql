-- =============================================================================
-- MoovPark - Migration: tenant_maps + tenant_map_pins
-- Target DB: PostgreSQL
--
-- WHY tach 2 bang thay vi nhet pins vao 1 cot JSON?
--   -> Pin link FK toi partners (zone_partner_id) -> can ref-int constraint cua DB,
--      JSON column khong enforce duoc. Khi 1 zone bi xoa, DB tu cascade pin
--      tuong ung -> tranh orphan pin tro toi zone khong ton tai.
--
-- WHY partner_id UNIQUE tren tenant_maps?
--   -> 1 Partner (COMPLEX) chi co 1 cau hinh map. Neu partner muon update,
--      service goi UPSERT (insert hoac update theo partner_id) thay vi tao moi.
-- =============================================================================

CREATE TABLE IF NOT EXISTS tenant_maps (
    id              SERIAL PRIMARY KEY,
    partner_id      INT             NOT NULL,
    image_url       VARCHAR(500)    NULL,
    natural_width   INT             NULL,
    natural_height  INT             NULL,
    mode            VARCHAR(20)     NOT NULL DEFAULT 'IMAGE_2D',
    created_at      TIMESTAMP       NULL,
    updated_at      TIMESTAMP       NULL,
    CONSTRAINT uq_tenant_maps_partner UNIQUE (partner_id),
    CONSTRAINT fk_tenant_maps_partner FOREIGN KEY (partner_id)
        REFERENCES partners(id) ON DELETE CASCADE,
    CONSTRAINT ck_tenant_maps_mode
        CHECK (mode IN ('IMAGE_2D', 'SCENE_3D_AUTO', 'NONE'))
);

CREATE TABLE IF NOT EXISTS tenant_map_pins (
    id                  SERIAL PRIMARY KEY,
    map_id              INT             NOT NULL,
    zone_partner_id     INT             NOT NULL,
    x_percent           DECIMAL(6,3)    NOT NULL,
    y_percent           DECIMAL(6,3)    NOT NULL,
    custom_label        VARCHAR(120)    NULL,
    icon_key            VARCHAR(40)     NULL,
    display_order       INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMP       NULL,
    updated_at          TIMESTAMP       NULL,
    -- WHY ON DELETE CASCADE cho map_id?
    --   -> Khi tenant xoa map (revert ve scene 3D mac dinh), pins tu mat.
    CONSTRAINT fk_tenant_map_pins_map FOREIGN KEY (map_id)
        REFERENCES tenant_maps(id) ON DELETE CASCADE,
    -- WHY NO ACTION cho zone_partner_id?
    --   -> Postgres cho phep nhieu cascade path nhung de tranh xoa day chuyen
    --      ngoai y (service co business rule rieng), giu NO ACTION default.
    --      Service layer tu xoa pin truoc khi xoa zone (defensive).
    CONSTRAINT fk_tenant_map_pins_zone FOREIGN KEY (zone_partner_id)
        REFERENCES partners(id),
    -- Pin phai nam trong khung hinh (cho phep 0..100 voi tolerance nho).
    CONSTRAINT ck_tenant_map_pins_x CHECK (x_percent BETWEEN 0 AND 100),
    CONSTRAINT ck_tenant_map_pins_y CHECK (y_percent BETWEEN 0 AND 100)
);

-- Hot path: GET /map -> luon load pins theo map_id, sort theo display_order.
CREATE INDEX IF NOT EXISTS ix_tenant_map_pins_map_order
    ON tenant_map_pins(map_id, display_order);

-- Reverse lookup: khi xoa zone -> can tim pin nao tro toi zone do.
CREATE INDEX IF NOT EXISTS ix_tenant_map_pins_zone
    ON tenant_map_pins(zone_partner_id);

-- ROLLBACK
-- DROP TABLE IF EXISTS tenant_map_pins;
-- DROP TABLE IF EXISTS tenant_maps;
