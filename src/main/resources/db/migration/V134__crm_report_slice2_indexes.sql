-- CRM Phase 6 slice 2: mốc gửi duyệt của báo giá + index cho báo cáo chiến dịch và quyết định duyệt.
-- Additive: thêm một cột nullable, backfill một lần từ nhật ký, và CHỈ thêm index. Không đổi cột/bảng cũ.
-- App cũ chạy được trên schema này; rollback chỉ cần DROP các index và cột dưới (xem cuối file).
-- Số V134 là tạm: kiểm flyway_schema_history trên prod trước khi merge, đổi số nếu nhánh khác lấy mất.

-- ───────────────────────── báo giá: mốc bắt đầu chờ duyệt ─────────────────────────
-- Duyệt bao lâu phải tính từ lúc bấm Gửi duyệt, không phải lúc tạo nháp. Báo giá cũ chưa có cột này thì backfill từ
-- nhật ký QUOTE_SUBMITTED; bản nào không có nhật ký (tạo trước Phase D hoặc audit đã bị dọn) dùng created_at khi đọc.
ALTER TABLE crm_quotes ADD COLUMN submitted_at TIMESTAMP;

-- detail là JSON chữ do CrmAuditService ghi. Lấy lần QUOTE_SUBMITTED SỚM NHẤT của mỗi quote làm mốc chờ duyệt.
-- Dùng regex thay vì cast JSONB: migration không được chết vì một dòng audit cũ/không đúng định dạng.
WITH submitted AS (
    SELECT DISTINCT ON ((substring(e.detail FROM '"quoteId"\s*:\s*([0-9]+)'))::int)
           (substring(e.detail FROM '"quoteId"\s*:\s*([0-9]+)'))::int AS quote_id,
           e.created_at
    FROM crm_audit_events e
    WHERE e.action = 'QUOTE_SUBMITTED'
      AND e.detail ~ '"quoteId"\s*:\s*[0-9]+'
    ORDER BY (substring(e.detail FROM '"quoteId"\s*:\s*([0-9]+)'))::int, e.created_at, e.id
)
UPDATE crm_quotes q
SET submitted_at = s.created_at
FROM submitted s
WHERE q.id = s.quote_id
  AND q.submitted_at IS NULL;

-- ───────────────────────── chiến dịch: đếm thư theo kỳ gửi ─────────────────────────
-- Báo cáo lọc sent_at trong kỳ rồi gom theo campaign_id. V130 đã có index (contact_id, sent_at) cho trần tần suất;
-- index này là chiều ngược lại cho báo cáo theo từng chiến dịch.
CREATE INDEX idx_crm_messages_campaign_id_sent
    ON crm_messages (campaign_id, sent_at)
    WHERE campaign_id IS NOT NULL AND sent_at IS NOT NULL;

-- ───────────────────────── báo giá: quyết định duyệt trong kỳ ─────────────────────────
-- Báo cáo thời gian duyệt lấy quyết định cuối của từng revision (index cũ dẫn bằng quote_id), rồi lọc decided_at
-- trong kỳ. Index này phục vụ truy vấn quyết định duyệt theo khoảng thời gian (báo cáo/tra soát sau này).
CREATE INDEX idx_crm_quote_approvals_decided
    ON crm_quote_approvals (decided_at, decision, quote_id);

-- Rollback (chạy tay khi cần quay lại bản trước; không nằm trong Flyway):
-- DROP INDEX IF EXISTS idx_crm_quote_approvals_decided;
-- DROP INDEX IF EXISTS idx_crm_messages_campaign_id_sent;
-- ALTER TABLE crm_quotes DROP COLUMN IF EXISTS submitted_at;
