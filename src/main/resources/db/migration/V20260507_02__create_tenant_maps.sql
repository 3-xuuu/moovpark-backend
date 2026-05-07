-- =============================================================================
-- MoovPark - Migration: tenant_maps + tenant_map_pins
-- Target DB: SQL Server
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

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'tenant_maps')
BEGIN
    CREATE TABLE tenant_maps (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        partner_id      INT             NOT NULL,
        image_url       VARCHAR(500)    NULL,
        natural_width   INT             NULL,
        natural_height  INT             NULL,
        mode            VARCHAR(20)     NOT NULL DEFAULT 'IMAGE_2D',
        created_at      DATETIME2       NULL,
        updated_at      DATETIME2       NULL,
        CONSTRAINT UQ_tenant_maps_partner UNIQUE (partner_id),
        CONSTRAINT FK_tenant_maps_partner FOREIGN KEY (partner_id)
            REFERENCES partners(id) ON DELETE CASCADE,
        CONSTRAINT CK_tenant_maps_mode
            CHECK (mode IN ('IMAGE_2D', 'SCENE_3D_AUTO', 'NONE'))
    );
END;
GO

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'tenant_map_pins')
BEGIN
    CREATE TABLE tenant_map_pins (
        id                  INT IDENTITY(1,1) PRIMARY KEY,
        map_id              INT             NOT NULL,
        zone_partner_id     INT             NOT NULL,
        x_percent           DECIMAL(6,3)    NOT NULL,
        y_percent           DECIMAL(6,3)    NOT NULL,
        custom_label        NVARCHAR(120)   NULL,
        icon_key            VARCHAR(40)     NULL,
        display_order       INT             NOT NULL DEFAULT 0,
        created_at          DATETIME2       NULL,
        updated_at          DATETIME2       NULL,
        -- WHY ON DELETE CASCADE cho map_id?
        --   -> Khi tenant xoa map (revert ve scene 3D mac dinh), pins tu mat.
        CONSTRAINT FK_tenant_map_pins_map FOREIGN KEY (map_id)
            REFERENCES tenant_maps(id) ON DELETE CASCADE,
        -- WHY NO ACTION cho zone_partner_id?
        --   -> SQL Server chi cho phep 1 cascade path tu partners. Neu set CASCADE
        --      o ca FK_tenant_maps_partner va FK day -> "may cause cycles".
        --      No action: service layer tu xoa pin truoc khi xoa zone (defensive).
        CONSTRAINT FK_tenant_map_pins_zone FOREIGN KEY (zone_partner_id)
            REFERENCES partners(id),
        -- Pin phai nam trong khung hinh (cho phep 0..100 voi tolerance nho).
        CONSTRAINT CK_tenant_map_pins_x CHECK (x_percent BETWEEN 0 AND 100),
        CONSTRAINT CK_tenant_map_pins_y CHECK (y_percent BETWEEN 0 AND 100)
    );

    -- Hot path: GET /map -> luon load pins theo map_id, sort theo display_order.
    CREATE INDEX IX_tenant_map_pins_map_order
        ON tenant_map_pins(map_id, display_order);

    -- Reverse lookup: khi xoa zone -> can tim pin nao tro toi zone do.
    CREATE INDEX IX_tenant_map_pins_zone
        ON tenant_map_pins(zone_partner_id);
END;
GO

-- ROLLBACK
-- DROP TABLE IF EXISTS tenant_map_pins;
-- DROP TABLE IF EXISTS tenant_maps;
