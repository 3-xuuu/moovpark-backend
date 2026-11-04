-- CRM Phase 6 slice 1: index cho báo cáo 3 tầng (pipeline, funnel, activity, response-time).
-- Chỉ THÊM index; không đổi cột/bảng/dữ liệu. App cũ chạy được trên schema này và rollback chỉ cần DROP các index dưới.
-- Số V133 là tạm: kiểm flyway_schema_history trên prod trước khi merge, đổi số nếu nhánh khác lấy mất.

-- ───────────────────────── deal: tạo mới / đóng trong kỳ ─────────────────────────
-- Dòng chảy lọc theo created_at, WON/LOST lọc theo closed_at; kèm nước vì báo cáo luôn ghép phạm vi.
CREATE INDEX idx_crm_deals_country_created ON crm_deals (country, created_at, id);
CREATE INDEX idx_crm_deals_country_closed ON crm_deals (country, closed_at, stage) WHERE closed_at IS NOT NULL;
-- Phạm vi GLOBAL không có country để dẫn index: câu pipelineFlow dùng OR(created_at, closed_at) nên cần bản toàn bảng.
-- Planner có thể chọn BitmapOr của hai index này; kế hoạch cụ thể phụ thuộc dữ liệu/ANALYZE nên test không assert plan.
CREATE INDEX idx_crm_deals_created ON crm_deals (created_at, id);
CREATE INDEX idx_crm_deals_closed ON crm_deals (closed_at, stage) WHERE closed_at IS NOT NULL;

-- ───────────────────────── lead: gán / nhận / từ chối / quá hạn ─────────────────────────
-- Đếm lần gán trong kỳ (created_at) và quyết định trong kỳ (decided_at). Index cũ chỉ có theo khách và người nhận.
CREATE INDEX idx_crm_lead_assignments_created ON crm_lead_assignments (created_at, to_user_id);
CREATE INDEX idx_crm_lead_assignments_decided ON crm_lead_assignments (decided_at, status)
    WHERE decided_at IS NOT NULL;

-- ───────────────────────── hoạt động: ghi chú / cuộc gọi / việc xong ─────────────────────────
CREATE INDEX idx_crm_notes_occurred ON crm_notes (occurred_at, author_user_id);
CREATE INDEX idx_crm_tasks_done ON crm_tasks (done_at, assignee_user_id) WHERE done_at IS NOT NULL;

-- ───────────────────────── SLA: mẫu đã kết thúc và ảnh chụp đang chạy ─────────────────────────
-- Mẫu SLA lọc theo lúc kết thúc lần đo (phản hồi đầu tiên hoặc lúc ghi nhận vượt hạn) và phạm vi nước.
CREATE INDEX idx_crm_contacts_sla_response ON crm_contacts (country, sla_status, first_response_at)
    WHERE sla_status IN ('MET', 'BREACHED');

-- ───────────────────────── thư: trả lời đến và trả lời chiến dịch ─────────────────────────
-- Đếm thư trả lời trong kỳ (direction = IN) và p50/p90 thời gian trả lời chiến dịch (replied_at).
CREATE INDEX idx_crm_messages_in_created ON crm_messages (created_at, contact_id) WHERE direction = 'IN';
CREATE INDEX idx_crm_messages_campaign_replied ON crm_messages (replied_at, contact_id)
    WHERE campaign_id IS NOT NULL AND replied_at IS NOT NULL;

-- ───────────────────────── khách mới trong kỳ ─────────────────────────
-- V104_12 đã có idx_crm_contacts_created (created_at DESC, id); báo cáo còn lọc theo phạm vi nước nên thêm bản có country.
CREATE INDEX idx_crm_contacts_country_created ON crm_contacts (country, created_at, owner_user_id);

-- Rollback (chạy tay khi cần quay lại bản trước; không nằm trong Flyway):
-- DROP INDEX IF EXISTS idx_crm_contacts_country_created;
-- DROP INDEX IF EXISTS idx_crm_messages_campaign_replied;
-- DROP INDEX IF EXISTS idx_crm_messages_in_created;
-- DROP INDEX IF EXISTS idx_crm_contacts_sla_response;
-- DROP INDEX IF EXISTS idx_crm_tasks_done;
-- DROP INDEX IF EXISTS idx_crm_notes_occurred;
-- DROP INDEX IF EXISTS idx_crm_lead_assignments_decided;
-- DROP INDEX IF EXISTS idx_crm_lead_assignments_created;
-- DROP INDEX IF EXISTS idx_crm_deals_closed;
-- DROP INDEX IF EXISTS idx_crm_deals_created;
-- DROP INDEX IF EXISTS idx_crm_deals_country_closed;
-- DROP INDEX IF EXISTS idx_crm_deals_country_created;
