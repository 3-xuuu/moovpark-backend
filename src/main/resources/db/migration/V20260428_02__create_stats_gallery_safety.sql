-- =============================================================================
-- MoovPark — Migration: stats / gallery_images / safety_pillars
-- Target DB: SQL Server
--
-- WHY gop 3 bang vao 1 migration?
-- -> Cung phat hanh chung trong 1 sprint (UI showcase enhancement). Roll-out
--    + rollback se atomic, tranh truong hop chay 2/3 migration roi loi.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- stats — KPI counter trip o landing
-- ---------------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'stats')
BEGIN
    CREATE TABLE stats (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        partner_id      INT             NOT NULL,
        icon_name       VARCHAR(50)     NULL,
        value           BIGINT          NOT NULL DEFAULT 0,
        suffix          VARCHAR(10)     NULL,
        label           NVARCHAR(255)   NOT NULL,
        label_i18n      NVARCHAR(MAX)   NULL,
        accent          VARCHAR(20)     NULL,
        display_order   INT             NOT NULL DEFAULT 0,
        is_active       BIT             NOT NULL DEFAULT 1,
        created_at      DATETIME2       NULL,
        updated_at      DATETIME2       NULL,
        CONSTRAINT FK_stats_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
    );

    CREATE INDEX IX_stats_partner_active_order
        ON stats(partner_id, is_active, display_order);
END;
GO

-- ---------------------------------------------------------------------------
-- gallery_images — virtual tour hinh anh co so
-- ---------------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'gallery_images')
BEGIN
    CREATE TABLE gallery_images (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        partner_id      INT             NOT NULL,
        url             NVARCHAR(MAX)   NOT NULL,
        alt             NVARCHAR(255)   NULL,
        caption         NVARCHAR(255)   NULL,
        caption_i18n    NVARCHAR(MAX)   NULL,
        display_order   INT             NOT NULL DEFAULT 0,
        is_active       BIT             NOT NULL DEFAULT 1,
        created_at      DATETIME2       NULL,
        updated_at      DATETIME2       NULL,
        CONSTRAINT FK_gallery_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
    );

    CREATE INDEX IX_gallery_partner_active_order
        ON gallery_images(partner_id, is_active, display_order);
END;
GO

-- ---------------------------------------------------------------------------
-- safety_pillars — cam ket an toan hien thi tren landing
-- ---------------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'safety_pillars')
BEGIN
    CREATE TABLE safety_pillars (
        id                  INT IDENTITY(1,1) PRIMARY KEY,
        partner_id          INT             NOT NULL,
        icon_name           VARCHAR(50)     NULL,
        title               NVARCHAR(255)   NOT NULL,
        title_i18n          NVARCHAR(MAX)   NULL,
        description         NVARCHAR(MAX)   NOT NULL,
        description_i18n    NVARCHAR(MAX)   NULL,
        accent              VARCHAR(20)     NULL,
        display_order       INT             NOT NULL DEFAULT 0,
        is_active           BIT             NOT NULL DEFAULT 1,
        created_at          DATETIME2       NULL,
        updated_at          DATETIME2       NULL,
        CONSTRAINT FK_safety_pillars_partner FOREIGN KEY (partner_id) REFERENCES partners(id)
    );

    CREATE INDEX IX_safety_pillars_partner_active_order
        ON safety_pillars(partner_id, is_active, display_order);
END;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS safety_pillars;
-- DROP TABLE IF EXISTS gallery_images;
-- DROP TABLE IF EXISTS stats;
