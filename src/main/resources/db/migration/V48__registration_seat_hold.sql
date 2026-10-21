-- V48 — Giữ chỗ có hạn cho đơn đã duyệt chờ tiền (docs/VONG_DOI_HOC_VIEN_PLAN.md L1, §3.3, §4.2).
--
-- Đơn đã duyệt (PAID = "đã duyệt, chờ tiền") đang chiếm một chỗ trong sĩ số nhưng không bao giờ hết hạn: phụ huynh im lặng
-- là chỗ bị giữ mãi. Thêm hạn giữ chỗ và trạng thái EXPIRED (khác CANCELLED để còn thống kê "bỏ vì không trả tiền").
--
-- hold_expires_at NULL = không hết hạn (đơn duyệt trước migration này, hoặc chủ trung tâm gỡ hạn).
ALTER TABLE registration_requests ADD COLUMN hold_expires_at TIMESTAMP;

ALTER TABLE registration_requests DROP CONSTRAINT registration_requests_status_check;
ALTER TABLE registration_requests ADD CONSTRAINT registration_requests_status_check
    CHECK (status IN ('PENDING', 'PAID', 'CONFIRMED', 'CANCELLED', 'EXPIRED'));

-- Job quét hằng giờ chỉ cần các đơn còn đang giữ chỗ và có hạn.
CREATE INDEX idx_registration_requests_hold ON registration_requests(hold_expires_at)
    WHERE status = 'PAID' AND hold_expires_at IS NOT NULL;
