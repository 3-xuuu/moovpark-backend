-- =============================================================================
-- MoovPark — Migration: Add branch_id (sending zone) to notifications
-- Target DB: PostgreSQL
--
-- Branch delegation (Phase 7): cho phép zone tự gửi thông báo NHƯNG chỉ nhắm
-- theo LỚP của zone (không broadcast cả zone — tránh đụng OneSignal device tag +
-- topic STOMP chung root). Mirror pattern branch_id của cert/report templates.
--
-- Mô hình:
--   partner_id = root_tenant_id (Complex/Center) — GIỮ NGUYÊN. Topic STOMP +
--     audience matching (OneSignal tag partnerId) đều key theo root → notif zone
--     vẫn tới đúng teacher/parent của lớp (audience lọc theo classId).
--   branch_id = NULL   -> thông báo do ROOT gửi (broadcast toàn tenant, như cũ).
--   branch_id = zoneId -> thông báo do ZONE gửi (luôn kèm class_id thuộc zone).
--
-- Cô lập DANH SÁCH admin: zone chỉ thấy notif branch_id=zone; root thấy hết.
-- Audience (parent/teacher đọc) KHÔNG đổi — vẫn lọc theo class_id, branch_id chỉ
-- phục vụ tách list phía quản trị.
-- WHY nullable + không backfill: notif cũ giữ NULL (root vẫn thấy đủ).
-- =============================================================================

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS branch_id INTEGER NULL;

-- Index (partner_id, branch_id): tăng tốc list zone (WHERE partner_id=root AND branch_id=zone).
CREATE INDEX IF NOT EXISTS idx_notifications_partner_branch
    ON notifications(partner_id, branch_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS idx_notifications_partner_branch;
-- ALTER TABLE notifications DROP COLUMN branch_id;
