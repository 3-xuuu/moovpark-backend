-- ============================================================================
-- V20260516_04: Revenue Ledger (append-only, immutable).
-- Target DB: PostgreSQL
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

CREATE TABLE IF NOT EXISTS revenue_ledger (
    id              SERIAL PRIMARY KEY,
    occurred_at     TIMESTAMP     NOT NULL,
    complex_id      INT           NOT NULL,
    zone_id         INT           NULL,
    source_type     VARCHAR(40)   NOT NULL,
    source_ref_id   INT           NOT NULL,
    gross_amount    DECIMAL(18,2) NOT NULL,
    commission_rate DECIMAL(5,4)  NOT NULL DEFAULT 0,
    zone_net        DECIMAL(18,2) NOT NULL,
    complex_net     DECIMAL(18,2) NOT NULL,
    note            VARCHAR(500)  NULL,
    created_at      TIMESTAMP     NULL,
    updated_at      TIMESTAMP     NULL,

    -- WHY CHECK constraint: source_type chi nhan 3 gia tri hop le.
    CONSTRAINT ck_revenue_ledger_source_type
        CHECK (source_type IN ('REGISTRATION_FEE', 'MOOVPASS_STANDALONE', 'REGISTRATION_REVERSAL'))
);

-- ────────────────────────────────────────────────────────────────────────────
-- PostgreSQL khong co rang buoc parser nhu T-SQL — CREATE INDEX INCLUDE /
-- WHERE chay binh thuong, khong can wrap sp_executesql.
-- ────────────────────────────────────────────────────────────────────────────

-- Index chinh: roll-up theo Complex theo time range (dashboard Complex).
CREATE INDEX IF NOT EXISTS ix_revenue_ledger_complex_time
    ON revenue_ledger(complex_id, occurred_at)
    INCLUDE (source_type, gross_amount, zone_net, complex_net);

-- Index theo Zone — PARTIAL INDEX (chi index row co zone_id NOT NULL).
CREATE INDEX IF NOT EXISTS ix_revenue_ledger_zone_time
    ON revenue_ledger(zone_id, occurred_at)
    INCLUDE (source_type, gross_amount, zone_net)
    WHERE zone_id IS NOT NULL;

-- Index doi soat (source_type, source_ref_id) — tim entry goc khi reversal,
-- check idempotent "registration X da co ledger entry chua".
CREATE INDEX IF NOT EXISTS ix_revenue_ledger_source_ref
    ON revenue_ledger(source_type, source_ref_id);
