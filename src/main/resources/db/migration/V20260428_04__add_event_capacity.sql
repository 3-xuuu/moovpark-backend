-- =============================================================================
-- MoovPark — Migration: them capacity + current_bookings vao events
-- Target DB: PostgreSQL
--
-- WHY them 2 cot nay?
-- -> Event/workshop co the bi dat dong qua so cho — admin can biet de chot
--    danh sach va tu choi them. Mirror pattern cua classes.capacity.
-- =============================================================================

-- nullable = unlimited (event tu do, free workshop...)
ALTER TABLE events
    ADD COLUMN IF NOT EXISTS capacity INT NULL;

ALTER TABLE events
    ADD COLUMN IF NOT EXISTS current_bookings INT NOT NULL DEFAULT 0;

-- Constraint: current_bookings >= 0 (chong admin nhap am).
-- WHY DO block: Postgres khong ho tro IF NOT EXISTS cho ADD CONSTRAINT.
--   Tra information_schema de check truoc khi ADD -> idempotent.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'events'
          AND constraint_name = 'ck_events_current_bookings_nonneg'
    ) THEN
        ALTER TABLE events
            ADD CONSTRAINT ck_events_current_bookings_nonneg
            CHECK (current_bookings >= 0);
    END IF;
END$$;

-- ROLLBACK
-- ALTER TABLE events DROP CONSTRAINT ck_events_current_bookings_nonneg;
-- ALTER TABLE events DROP COLUMN current_bookings;
-- ALTER TABLE events DROP COLUMN capacity;
