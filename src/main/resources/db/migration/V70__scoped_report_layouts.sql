-- H3: layout riêng theo chương trình hoặc khoá; ROOT vẫn là mặc định/fallback.
DROP INDEX uq_report_layouts_published;
ALTER TABLE report_layouts ADD COLUMN scope VARCHAR(12) NOT NULL DEFAULT 'ROOT';
ALTER TABLE report_layouts ADD COLUMN scope_id INTEGER;
UPDATE report_layouts SET scope_id = root_tenant_id;
ALTER TABLE report_layouts ALTER COLUMN scope_id SET NOT NULL;
ALTER TABLE report_layouts ADD CONSTRAINT ck_report_layouts_scope CHECK (scope IN ('ROOT', 'PROGRAM', 'COURSE'));
CREATE UNIQUE INDEX uq_report_layouts_published_scope
    ON report_layouts(root_tenant_id, scope, scope_id) WHERE status = 'PUBLISHED';
CREATE INDEX idx_report_layouts_scope ON report_layouts(root_tenant_id, scope, scope_id, version DESC);
