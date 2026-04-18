-- =============================================================================
-- MoovPark — Migration: Complex showcase tables
-- Target DB: SQL Server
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
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'complex_signature_programs')
BEGIN
    CREATE TABLE complex_signature_programs (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        partner_id      INT             NOT NULL,
        name            NVARCHAR(255)   NOT NULL,
        short_desc      NVARCHAR(MAX)   NULL,
        icon            VARCHAR(50)     NULL,
        image           NVARCHAR(MAX)   NULL,
        theme_color     VARCHAR(20)     NULL,
        display_order   INT             NOT NULL DEFAULT 0,
        is_published    BIT             NOT NULL DEFAULT 1,
        gallery         NVARCHAR(MAX)   NULL,   -- JSON array of string
        created_at      DATETIME2       NULL,
        updated_at      DATETIME2       NULL,
        CONSTRAINT FK_complex_sig_prog_partner
            FOREIGN KEY (partner_id) REFERENCES partners(id)
    );

    CREATE INDEX IX_complex_sig_prog_partner
        ON complex_signature_programs(partner_id, is_published, display_order);
END;
GO

-- ---------------------------------------------------------------------------
-- complex_events
--   Showcase events (Birthday Party service, Sports Day, Family Day, Workshop...).
--   start_date / end_date nullable → null = dịch vụ luôn sẵn sàng.
-- ---------------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'complex_events')
BEGIN
    CREATE TABLE complex_events (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        partner_id      INT             NOT NULL,
        title           NVARCHAR(255)   NOT NULL,
        tag             NVARCHAR(100)   NULL,
        description     NVARCHAR(MAX)   NULL,
        cover_image     NVARCHAR(MAX)   NULL,
        gallery         NVARCHAR(MAX)   NULL,   -- JSON array of string
        start_date      DATETIME2       NULL,
        end_date        DATETIME2       NULL,
        location        NVARCHAR(100)   NULL,
        cta_text        NVARCHAR(100)   NULL,
        cta_phone       VARCHAR(50)     NULL,
        is_published    BIT             NOT NULL DEFAULT 1,
        display_order   INT             NOT NULL DEFAULT 0,
        created_at      DATETIME2       NULL,
        updated_at      DATETIME2       NULL,
        CONSTRAINT FK_complex_events_partner
            FOREIGN KEY (partner_id) REFERENCES partners(id)
    );

    CREATE INDEX IX_complex_events_partner
        ON complex_events(partner_id, is_published, display_order);

    CREATE INDEX IX_complex_events_timerange
        ON complex_events(partner_id, start_date, end_date);
END;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK (chạy tay nếu cần revert)
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS complex_events;
-- DROP TABLE IF EXISTS complex_signature_programs;
