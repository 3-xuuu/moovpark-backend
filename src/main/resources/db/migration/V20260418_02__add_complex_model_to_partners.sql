-- =============================================================================
-- MoovPark — Migration: Add complex_model column to partners
-- Target DB: SQL Server
--
-- WHY nullable (không set default)?
-- -> Partner type != COMPLEX không quan tâm field này. FE resolve null → 'STANDARD'
--    khi render template. Giữ null tiết kiệm storage + index.
-- =============================================================================

IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('partners')
      AND name = 'complex_model'
)
BEGIN
    ALTER TABLE partners
        ADD complex_model NVARCHAR(20) NULL;
END;
GO

-- Optional: backfill existing COMPLEX partners → STANDARD (giữ compatibility với data cũ)
UPDATE partners
SET complex_model = 'STANDARD'
WHERE partner_type = 'COMPLEX' AND complex_model IS NULL;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE partners DROP COLUMN complex_model;
