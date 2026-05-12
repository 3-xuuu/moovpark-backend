-- =============================================================================
-- MoovPark — Migration: ticket_code + qr_code_data + check-in fields
-- Target DB: SQL Server
--
-- NOTE: Project dung hibernate.ddl-auto=update (KHONG co Flyway).
--       → File nay can chay THU CONG mot lan tren SSMS / Azure Data Studio
--         truoc khi restart app. Script idempotent: chay lai khong loi.
-- =============================================================================

-- ── 1. Them cot ticket_code ──────────────────────────────────────────────────
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = 'ticket_code'
      AND Object_ID = Object_ID('event_registrations')
)
BEGIN
    ALTER TABLE event_registrations ADD ticket_code VARCHAR(20) NULL;
END;
GO

-- ── 2. Them cot qr_code_data ─────────────────────────────────────────────────
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = 'qr_code_data'
      AND Object_ID = Object_ID('event_registrations')
)
BEGIN
    ALTER TABLE event_registrations ADD qr_code_data NVARCHAR(MAX) NULL;
END;
GO

-- ── 3. Them cot checked_in_at ────────────────────────────────────────────────
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = 'checked_in_at'
      AND Object_ID = Object_ID('event_registrations')
)
BEGIN
    ALTER TABLE event_registrations ADD checked_in_at DATETIME2 NULL;
END;
GO

-- ── 4. Them cot checked_in_count ─────────────────────────────────────────────
-- WHY: row cu phai duoc backfill = 0 truoc khi chuyen sang NOT NULL.
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = 'checked_in_count'
      AND Object_ID = Object_ID('event_registrations')
)
BEGIN
    ALTER TABLE event_registrations ADD checked_in_count INT NOT NULL DEFAULT 0;
END;
GO

-- ── 5. Unique index filtered (chi UNIQUE khi ticket_code NOT NULL) ──────────
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UX_event_reg_ticket_code'
      AND object_id = Object_ID('event_registrations')
)
BEGIN
    CREATE UNIQUE INDEX UX_event_reg_ticket_code
        ON event_registrations(ticket_code)
        WHERE ticket_code IS NOT NULL;
END;
GO

-- ── 6. CHECK constraint: checked_in_count khong vuot qua number_of_people ───
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE name = 'CK_event_reg_checkin_count'
      AND parent_object_id = Object_ID('event_registrations')
)
BEGIN
    ALTER TABLE event_registrations
        ADD CONSTRAINT CK_event_reg_checkin_count
            CHECK (checked_in_count >= 0 AND checked_in_count <= number_of_people);
END;
GO

-- ROLLBACK (chay tay neu can revert):
-- DROP INDEX UX_event_reg_ticket_code ON event_registrations;
-- ALTER TABLE event_registrations DROP CONSTRAINT CK_event_reg_checkin_count;
-- ALTER TABLE event_registrations DROP COLUMN ticket_code, qr_code_data, checked_in_at, checked_in_count;
