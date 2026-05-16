-- =============================================================================
-- MoovPark — Migration: Move reports + report_templates to root tenant
-- Target DB: SQL Server
--
-- BUSINESS CONTEXT
-- ----------------
-- Tiep tuc refactor V20260514 (Teacher/Student ve root tenant). Report la quan
-- sat cua Teacher (root pool) ve Student (root pool), nen anchor tu nhien =
-- root tenant. Truoc day partner_id luu zone-leaf -> admin root khong thay
-- report tu teacher mobile (teacher gui partnerId = root); va teacher mobile
-- khong thay template do PARTNER (zone) tao.
--
-- DATA MIGRATION STRATEGY
-- -----------------------
-- 1. Add root_tenant_id NULL.
-- 2. Backfill: copy partner_id -> root_tenant_id. Neu partner_id la zone-leaf,
--    promote len cha (Complex/Center) qua partners.parent_id.
-- 3. Giu partner_id (NULL-ize) cho phase chuyen tiep: code se ngung doc/ghi
--    partner_id (entity drop @Column). Migration sau (V20260517+) drop hoan
--    toan partner_id khi confirm zero-reference.
--
-- WHY khong drop partner_id ngay:
--   -> An toan rollback: neu service moi co bug, partner_id van con data goc.
--   -> Migration sau (V20260517) chay khi smoke test pass.
--
-- IDEMPOTENT: re-run safe.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. reports.root_tenant_id
-- ---------------------------------------------------------------------------

-- 1a. Add column NULL
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('reports') AND name = 'root_tenant_id')
    ALTER TABLE reports ADD root_tenant_id INT NULL;
GO

-- 1b. Backfill: zone-leaf -> Complex/Center cha. Neu partner_id da la root
--     (parent_id IS NULL) thi copy thang.
UPDATE r
SET    r.root_tenant_id = COALESCE(p.parent_id, p.id)
FROM   reports r
       INNER JOIN partners p ON p.id = r.partner_id
WHERE  r.root_tenant_id IS NULL
   AND r.partner_id IS NOT NULL;
GO

-- 1c. Index + FK
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_reports_root_tenant_id' AND object_id = OBJECT_ID('reports'))
    CREATE INDEX IX_reports_root_tenant_id ON reports(root_tenant_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_reports_root_tenant')
    ALTER TABLE reports
        ADD CONSTRAINT FK_reports_root_tenant
        FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
GO

-- ---------------------------------------------------------------------------
-- 2. report_templates.root_tenant_id
-- ---------------------------------------------------------------------------

IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('report_templates') AND name = 'root_tenant_id')
    ALTER TABLE report_templates ADD root_tenant_id INT NULL;
GO

UPDATE t
SET    t.root_tenant_id = COALESCE(p.parent_id, p.id)
FROM   report_templates t
       INNER JOIN partners p ON p.id = t.partner_id
WHERE  t.root_tenant_id IS NULL
   AND t.partner_id IS NOT NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_report_templates_root_tenant_id' AND object_id = OBJECT_ID('report_templates'))
    CREATE INDEX IX_report_templates_root_tenant_id ON report_templates(root_tenant_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_report_templates_root_tenant')
    ALTER TABLE report_templates
        ADD CONSTRAINT FK_report_templates_root_tenant
        FOREIGN KEY (root_tenant_id) REFERENCES partners(id);
GO

-- ---------------------------------------------------------------------------
-- 3. Make legacy partner_id NULLABLE de entity drop @Column khong throw
--    "cannot insert NULL" tren INSERT moi.
--
-- WHY khong drop ngay: rollback safety. Drop o migration sau.
-- ---------------------------------------------------------------------------

-- 3a. Drop NOT NULL constraint tren report_templates.partner_id (entity hien
--     mark nullable = false). Reports.partner_id da NULL roi, skip.
IF EXISTS (
    SELECT 1 FROM sys.columns
    WHERE object_id = OBJECT_ID('report_templates')
      AND name = 'partner_id'
      AND is_nullable = 0
)
    ALTER TABLE report_templates ALTER COLUMN partner_id INT NULL;
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- UPDATE reports          SET root_tenant_id = NULL;
-- UPDATE report_templates SET root_tenant_id = NULL;
-- ALTER TABLE reports          DROP CONSTRAINT FK_reports_root_tenant;
-- ALTER TABLE report_templates DROP CONSTRAINT FK_report_templates_root_tenant;
-- ALTER TABLE reports          DROP COLUMN root_tenant_id;
-- ALTER TABLE report_templates DROP COLUMN root_tenant_id;
