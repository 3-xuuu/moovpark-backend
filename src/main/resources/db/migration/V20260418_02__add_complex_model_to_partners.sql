-- =============================================================================
-- MoovPark — Migration: Add complex_model column to partners
-- Target DB: PostgreSQL
--
-- WHY nullable (không set default)?
-- -> Partner type != COMPLEX không quan tâm field này. FE resolve null → 'STANDARD'
--    khi render template. Giữ null tiết kiệm storage + index.
-- =============================================================================

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS complex_model VARCHAR(20) NULL;

-- Optional: backfill existing COMPLEX partners → STANDARD (giữ compatibility với data cũ)
UPDATE partners
SET complex_model = 'STANDARD'
WHERE partner_type = 'COMPLEX' AND complex_model IS NULL;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE partners DROP COLUMN complex_model;
