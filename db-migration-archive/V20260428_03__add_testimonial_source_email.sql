-- =============================================================================
-- MoovPark — Migration: them source + customer_email vao testimonials
-- Target DB: PostgreSQL
--
-- WHY them 2 cot nay?
-- -> Cho phep visitor (khong dang nhap) submit review qua landing page.
--    Tach ADMIN-curated vs CUSTOMER-submitted de moderate.
-- =============================================================================

ALTER TABLE testimonials
    ADD COLUMN IF NOT EXISTS source VARCHAR(20) NOT NULL DEFAULT 'ADMIN';

ALTER TABLE testimonials
    ADD COLUMN IF NOT EXISTS customer_email VARCHAR(255) NULL;

-- Index ho tro admin filter "pending submissions" nhanh.
CREATE INDEX IF NOT EXISTS ix_testimonials_partner_source_active
    ON testimonials(partner_id, source, is_active);

-- ROLLBACK
-- ALTER TABLE testimonials DROP COLUMN source;
-- ALTER TABLE testimonials DROP COLUMN customer_email;
-- DROP INDEX IF EXISTS ix_testimonials_partner_source_active;
