-- =============================================================================
-- MoovPark — Migration: them capacity + current_bookings vao events
-- Target DB: SQL Server
--
-- WHY them 2 cot nay?
-- -> Event/workshop co the bi dat dong qua so cho — admin can biet de chot
--    danh sach va tu choi them. Mirror pattern cua classes.capacity.
-- =============================================================================

IF EXISTS (SELECT 1 FROM sys.tables WHERE name = 'events')
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('events') AND name = 'capacity'
    )
    BEGIN
        -- nullable = unlimited (event tu do, free workshop...)
        ALTER TABLE events ADD capacity INT NULL;
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('events') AND name = 'current_bookings'
    )
    BEGIN
        ALTER TABLE events ADD current_bookings INT NOT NULL DEFAULT 0;
    END;

    -- Constraint: current_bookings >= 0 (chong admin nhap am).
    IF NOT EXISTS (
        SELECT 1 FROM sys.check_constraints
        WHERE name = 'CK_events_current_bookings_nonneg'
    )
    BEGIN
        ALTER TABLE events ADD CONSTRAINT CK_events_current_bookings_nonneg
            CHECK (current_bookings >= 0);
    END;
END;
GO

-- ROLLBACK
-- ALTER TABLE events DROP CONSTRAINT CK_events_current_bookings_nonneg;
-- ALTER TABLE events DROP COLUMN current_bookings;
-- ALTER TABLE events DROP COLUMN capacity;
