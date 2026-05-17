-- ============================================================================
-- V20260516_04: Revenue Ledger (append-only, immutable).
--
-- WHY tach bang rieng thay vi query Invoice + MoovPassKey + Partner moi lan:
--  - Audit trail: ke toan/legal yeu cau dong tien khong bi UPDATE/DELETE.
--    Cancel registration -> ghi reversal entry am, KHONG sua entry goc.
--  - Performance: dashboard Complex/Zone scan 1 bang theo (complex_id,
--    occurred_at) thay vi multi-table JOIN.
--  - Multi-source: hoc phi + MoovPass + tuong lai (Event ticket, Wallet)
--    cung vao 1 bang voi enum source_type — Complex dashboard 1 query.
--
-- KHONG dung FOREIGN KEY cung tren complex_id/zone_id/source_ref_id de
-- giu kha nang soft-delete cua project + tranh circular dependency khi
-- xoa entity goc.
-- ============================================================================

IF OBJECT_ID(N'dbo.revenue_ledger', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.revenue_ledger (
        id              INT IDENTITY(1,1) PRIMARY KEY,
        occurred_at     DATETIME2     NOT NULL,
        complex_id      INT           NOT NULL,
        zone_id         INT           NULL,
        source_type     NVARCHAR(40)  NOT NULL,
        source_ref_id   INT           NOT NULL,
        gross_amount    DECIMAL(18,2) NOT NULL,
        commission_rate DECIMAL(5,4)  NOT NULL CONSTRAINT DF_revenue_ledger_commission DEFAULT 0,
        zone_net        DECIMAL(18,2) NOT NULL,
        complex_net     DECIMAL(18,2) NOT NULL,
        note            NVARCHAR(500) NULL,
        created_at      DATETIME2     NULL,
        updated_at      DATETIME2     NULL,

        -- WHY CHECK constraint: source_type chi nhan 3 gia tri hop le.
        -- Khong dung enum SQL Server (khong co) — CHECK la cach native nhat.
        CONSTRAINT CK_revenue_ledger_source_type
            CHECK (source_type IN ('REGISTRATION_FEE', 'MOOVPASS_STANDALONE', 'REGISTRATION_REVERSAL'))
    );
END
GO

-- Index chinh: roll-up theo Complex theo time range (dashboard Complex).
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_revenue_ledger_complex_time'
      AND object_id = OBJECT_ID(N'dbo.revenue_ledger')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_revenue_ledger_complex_time
        ON dbo.revenue_ledger(complex_id, occurred_at)
        INCLUDE (source_type, gross_amount, zone_net, complex_net);
END
GO

-- Index theo Zone (dashboard Partner dashboard view).
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_revenue_ledger_zone_time'
      AND object_id = OBJECT_ID(N'dbo.revenue_ledger')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_revenue_ledger_zone_time
        ON dbo.revenue_ledger(zone_id, occurred_at)
        WHERE zone_id IS NOT NULL
        INCLUDE (source_type, gross_amount, zone_net);
END
GO

-- Index doi soat (source_type, source_ref_id) — tim entry goc khi reversal,
-- check idempotent "registration X da co ledger entry chua".
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_revenue_ledger_source_ref'
      AND object_id = OBJECT_ID(N'dbo.revenue_ledger')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_revenue_ledger_source_ref
        ON dbo.revenue_ledger(source_type, source_ref_id);
END
GO
