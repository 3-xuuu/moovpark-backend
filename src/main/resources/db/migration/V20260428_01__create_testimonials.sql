-- =============================================================================
-- MoovPark — Migration: testimonials table
-- Target DB: SQL Server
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
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'testimonials')
BEGIN
    CREATE TABLE testimonials (
        id                  INT IDENTITY(1,1) PRIMARY KEY,
        partner_id          INT             NOT NULL,
        customer_name       NVARCHAR(255)   NOT NULL,
        customer_role       NVARCHAR(255)   NULL,
        customer_role_i18n  NVARCHAR(MAX)   NULL,   -- JSON map { "en": "...", "vi": "..." }
        avatar              NVARCHAR(MAX)   NULL,
        rating              INT             NOT NULL DEFAULT 5,
        content             NVARCHAR(MAX)   NOT NULL,
        content_i18n        NVARCHAR(MAX)   NULL,   -- JSON map
        program             NVARCHAR(255)   NULL,
        display_order       INT             NOT NULL DEFAULT 0,
        is_active           BIT             NOT NULL DEFAULT 1,
        created_at          DATETIME2       NULL,
        updated_at          DATETIME2       NULL,
        CONSTRAINT FK_testimonials_partner
            FOREIGN KEY (partner_id) REFERENCES partners(id),
        CONSTRAINT CK_testimonials_rating CHECK (rating BETWEEN 1 AND 5)
    );

    -- WHY composite index? Public query luon filter partner_id + is_active,
    -- order by display_order → covering index toi uu cho hot path.
    CREATE INDEX IX_testimonials_partner_active_order
        ON testimonials(partner_id, is_active, display_order);
END;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK (chay tay neu can revert)
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS testimonials;
