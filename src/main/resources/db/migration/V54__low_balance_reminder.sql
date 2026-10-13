-- V54 — Nhắc còn ít buổi (docs/VONG_DOI_HOC_VIEN_PLAN.md L2/L5, §4.6).
--
-- Lớp liên tục (ROLLING) học theo gói buổi: còn ≤ ngưỡng thì nhắc phụ huynh nạp thêm đúng một lần. Cột này đánh dấu đã nhắc;
-- job xoá dấu khi số buổi trên thẻ lại vượt ngưỡng (đã nạp), để lần cạn sau nhắc lại được.
ALTER TABLE moov_pass_keys ADD COLUMN low_balance_notified_at TIMESTAMP;
