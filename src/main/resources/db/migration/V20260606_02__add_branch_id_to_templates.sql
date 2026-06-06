-- =============================================================================
-- MoovPark — Migration: Add branch_id to certificate_templates + report_templates
-- Target DB: PostgreSQL
--
-- Branch delegation (Phase 4): cho chi nhánh con (zone/sub-partner) tự thiết kế
-- mẫu chứng chỉ / báo cáo RIÊNG, fallback về mẫu trung tâm khi chưa có.
--
-- Mô hình:
--   branch_id IS NULL  -> mẫu cấp TRUNG TÂM (root quản lý, dùng chung — fallback).
--   branch_id = <zoneId> -> mẫu RIÊNG của chi nhánh đó.
--   root_tenant_id LUÔN set (= root). Mẫu branch có root_tenant_id = parent root
--   nên issuance (query theo root_tenant_id) tự thấy cả mẫu branch lẫn root.
--
-- WHY nullable + không backfill: mẫu hiện tại đều là mẫu trung tâm (branch_id NULL)
--   -> giữ nguyên hành vi cũ, zone chỉ thêm mẫu mới khi muốn.
-- =============================================================================

ALTER TABLE certificate_templates ADD COLUMN IF NOT EXISTS branch_id INTEGER NULL;
ALTER TABLE report_templates      ADD COLUMN IF NOT EXISTS branch_id INTEGER NULL;

-- Index phục vụ list theo scope (root + branch) — tránh seq scan khi chuỗi nhiều mẫu.
CREATE INDEX IF NOT EXISTS idx_cert_tpl_root_branch   ON certificate_templates(root_tenant_id, branch_id);
CREATE INDEX IF NOT EXISTS idx_report_tpl_root_branch ON report_templates(root_tenant_id, branch_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS idx_cert_tpl_root_branch;
-- DROP INDEX IF EXISTS idx_report_tpl_root_branch;
-- ALTER TABLE certificate_templates DROP COLUMN branch_id;
-- ALTER TABLE report_templates DROP COLUMN branch_id;
