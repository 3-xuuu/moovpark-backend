-- =============================================================================
-- MoovPark — Migration: them source + customer_email vao testimonials
-- Target DB: SQL Server
--
-- WHY them 2 cot nay?
-- -> Cho phep visitor (khong dang nhap) submit review qua landing page.
--    Tach ADMIN-curated vs CUSTOMER-submitted de moderate.
-- =============================================================================

IF EXISTS (SELECT 1 FROM sys.tables WHERE name = 'testimonials')
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('testimonials') AND name = 'source'
    )
    BEGIN
        ALTER TABLE testimonials ADD source VARCHAR(20) NOT NULL DEFAULT 'ADMIN';
    END;

    IF NOT EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('testimonials') AND name = 'customer_email'
    )
    BEGIN
        ALTER TABLE testimonials ADD customer_email VARCHAR(255) NULL;
    END;

    -- Index ho tro admin filter "pending submissions" nhanh.
    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE name = 'IX_testimonials_partner_source_active'
    )
    BEGIN
        CREATE INDEX IX_testimonials_partner_source_active
            ON testimonials(partner_id, source, is_active);
    END;
END;
GO

-- ROLLBACK
-- ALTER TABLE testimonials DROP COLUMN source;
-- ALTER TABLE testimonials DROP COLUMN customer_email;
-- DROP INDEX IX_testimonials_partner_source_active ON testimonials;
