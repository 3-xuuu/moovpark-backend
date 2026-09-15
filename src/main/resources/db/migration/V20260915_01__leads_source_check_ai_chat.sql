-- =============================================================================
-- Leads — thêm nguồn AI_CHAT vào CHECK constraint leads.source
-- Target DB: PostgreSQL
--
-- Sự cố prod 2026-09-15: Moov AI gọi POST /api/public/ai/leads → 500
--   "new row for relation "leads" violates check constraint "leads_source_check"".
-- Hibernate tạo CHECK từ @Enumerated(STRING) lúc tạo bảng; ddl-auto=update KHÔNG
-- sửa CHECK cũ khi enum LeadSource thêm AI_CHAT → phải DROP/ADD tường minh
-- (cùng cách V20260806_03 / V20260528_02). Ghi chú Phase 1 "leads.source không có
-- CHECK" là SAI.
--
-- Danh sách = toàn bộ enum LeadSource hiện hành (ZALO giữ cho data cũ).
-- =============================================================================

ALTER TABLE leads DROP CONSTRAINT IF EXISTS leads_source_check;
ALTER TABLE leads ADD CONSTRAINT leads_source_check
    CHECK (source IN ('WEB_FORM', 'FANPAGE', 'INSTAGRAM', 'ZALO', 'HOTLINE',
                      'WALK_IN', 'MANUAL', 'AI_CHAT', 'OTHER'));

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE leads DROP CONSTRAINT IF EXISTS leads_source_check;
-- ALTER TABLE leads ADD CONSTRAINT leads_source_check
--     CHECK (source IN ('WEB_FORM','FANPAGE','INSTAGRAM','ZALO','HOTLINE','WALK_IN','MANUAL','OTHER'));
