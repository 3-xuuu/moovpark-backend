-- =============================================================================
-- MoovPark — Migration: ticket_code + qr_code_data + check-in fields
-- Target DB: PostgreSQL
--
-- NOTE: Script idempotent: chay lai khong loi (dung IF NOT EXISTS / DO block).
-- =============================================================================

-- ── 1. Them cot ticket_code ──────────────────────────────────────────────────
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS ticket_code VARCHAR(20) NULL;

-- ── 2. Them cot qr_code_data ─────────────────────────────────────────────────
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS qr_code_data TEXT NULL;

-- ── 3. Them cot checked_in_at ────────────────────────────────────────────────
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS checked_in_at TIMESTAMP NULL;

-- ── 4. Them cot checked_in_count ─────────────────────────────────────────────
-- WHY default 0 + NOT NULL: row cu se duoc backfill = 0 ngay khi ADD COLUMN.
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS checked_in_count INT NOT NULL DEFAULT 0;

-- ── 5. Unique index partial (chi UNIQUE khi ticket_code NOT NULL) ──────────
CREATE UNIQUE INDEX IF NOT EXISTS ux_event_reg_ticket_code
    ON event_registrations(ticket_code)
    WHERE ticket_code IS NOT NULL;

-- ── 6. CHECK constraint: checked_in_count khong vuot qua number_of_people ───
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'event_registrations'
          AND constraint_name = 'ck_event_reg_checkin_count'
    ) THEN
        ALTER TABLE event_registrations
            ADD CONSTRAINT ck_event_reg_checkin_count
            CHECK (checked_in_count >= 0 AND checked_in_count <= number_of_people);
    END IF;
END$$;

-- ROLLBACK (chay tay neu can revert):
-- DROP INDEX IF EXISTS ux_event_reg_ticket_code;
-- ALTER TABLE event_registrations DROP CONSTRAINT ck_event_reg_checkin_count;
-- ALTER TABLE event_registrations DROP COLUMN ticket_code;
-- ALTER TABLE event_registrations DROP COLUMN qr_code_data;
-- ALTER TABLE event_registrations DROP COLUMN checked_in_at;
-- ALTER TABLE event_registrations DROP COLUMN checked_in_count;
