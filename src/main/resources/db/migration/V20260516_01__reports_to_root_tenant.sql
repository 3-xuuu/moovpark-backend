-- =============================================================================
-- MoovPark — Migration: Move reports + report_templates to root tenant
-- Target DB: PostgreSQL
--
-- BUSINESS CONTEXT
-- ----------------
-- Tiep tuc refactor V20260514 (Teacher/Student ve root tenant). Report la quan
-- sat cua Teacher (root pool) ve Student (root pool), nen anchor tu nhien =
-- root tenant.
--
-- DATA MIGRATION STRATEGY
-- -----------------------
-- 1. Add root_tenant_id NULL.
-- 2. Backfill: copy partner_id -> root_tenant_id. Neu partner_id la zone-leaf,
--    promote len cha (Complex/Center) qua partners.parent_id.
-- 3. Giu partner_id (NULL-ize) cho phase chuyen tiep.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. reports.root_tenant_id
-- ---------------------------------------------------------------------------

-- 1a. Add column NULL
ALTER TABLE reports
    ADD COLUMN IF NOT EXISTS root_tenant_id INT NULL;

-- 1b. Backfill: zone-leaf -> Complex/Center cha. Neu partner_id da la root
--     (parent_id IS NULL) thi copy thang.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='reports' AND column_name='partner_id'
    ) THEN
        EXECUTE '
            UPDATE reports r
            SET    root_tenant_id = COALESCE(p.parent_id, p.id)
            FROM   partners p
            WHERE  p.id = r.partner_id
              AND  r.root_tenant_id IS NULL
              AND  r.partner_id IS NOT NULL;
        ';
    END IF;
END$$;

-- 1c. Index + FK
CREATE INDEX IF NOT EXISTS ix_reports_root_tenant_id ON reports(root_tenant_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_reports_root_tenant'
          AND table_name = 'reports'
    ) THEN
        ALTER TABLE reports
            ADD CONSTRAINT fk_reports_root_tenant
            FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
    END IF;
END$$;

-- ---------------------------------------------------------------------------
-- 2. report_templates.root_tenant_id
-- ---------------------------------------------------------------------------

ALTER TABLE report_templates
    ADD COLUMN IF NOT EXISTS root_tenant_id INT NULL;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='report_templates' AND column_name='partner_id'
    ) THEN
        EXECUTE '
            UPDATE report_templates t
            SET    root_tenant_id = COALESCE(p.parent_id, p.id)
            FROM   partners p
            WHERE  p.id = t.partner_id
              AND  t.root_tenant_id IS NULL
              AND  t.partner_id IS NOT NULL;
        ';
    END IF;
END$$;

CREATE INDEX IF NOT EXISTS ix_report_templates_root_tenant_id ON report_templates(root_tenant_id);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'fk_report_templates_root_tenant'
          AND table_name = 'report_templates'
    ) THEN
        ALTER TABLE report_templates
            ADD CONSTRAINT fk_report_templates_root_tenant
            FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
    END IF;
END$$;

-- ---------------------------------------------------------------------------
-- 3. Make legacy partner_id NULLABLE de entity drop @Column khong throw
--    "cannot insert NULL" tren INSERT moi.
-- ---------------------------------------------------------------------------

-- 3a. Drop NOT NULL constraint tren report_templates.partner_id.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name='report_templates' AND column_name='partner_id'
    ) THEN
        EXECUTE 'ALTER TABLE report_templates ALTER COLUMN partner_id DROP NOT NULL';
    END IF;
END$$;

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- UPDATE reports          SET root_tenant_id = NULL;
-- UPDATE report_templates SET root_tenant_id = NULL;
-- ALTER TABLE reports          DROP CONSTRAINT fk_reports_root_tenant;
-- ALTER TABLE report_templates DROP CONSTRAINT fk_report_templates_root_tenant;
-- ALTER TABLE reports          DROP COLUMN root_tenant_id;
-- ALTER TABLE report_templates DROP COLUMN root_tenant_id;
