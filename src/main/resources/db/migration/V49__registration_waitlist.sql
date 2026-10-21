-- V49 — Danh sách chờ khi lớp đầy (docs/VONG_DOI_HOC_VIEN_PLAN.md L1, §3.3, §4.2).
--
-- Lớp đủ sĩ số (học viên đang học + chỗ đang giữ chờ tiền + lời mời đang còn hạn) thì đơn mới vào hàng chờ thay vì bị từ
-- chối. Chính đơn là mục chờ: WAITLISTED, xếp theo created_at. Có chỗ → mời người đầu hàng, giữ chỗ cho họ tới
-- waitlist_offer_expires_at; nhận → đơn thành "đã duyệt, chờ tiền" (PAID) với hạn giữ chỗ mới; không nhận kịp → EXPIRED
-- và mời người kế.
ALTER TABLE registration_requests
    ADD COLUMN waitlist_offered_at       TIMESTAMP,
    ADD COLUMN waitlist_offer_expires_at TIMESTAMP;

ALTER TABLE registration_requests DROP CONSTRAINT registration_requests_status_check;
ALTER TABLE registration_requests ADD CONSTRAINT registration_requests_status_check
    CHECK (status IN ('PENDING', 'PAID', 'CONFIRMED', 'CANCELLED', 'EXPIRED', 'WAITLISTED'));

-- Hàng chờ của một lớp theo thứ tự đến; và lời mời còn hạn (để tính chỗ đang giữ).
CREATE INDEX idx_registration_requests_waitlist ON registration_requests(class_id, created_at)
    WHERE status = 'WAITLISTED';
CREATE INDEX idx_registration_requests_offer_expiry ON registration_requests(waitlist_offer_expires_at)
    WHERE status = 'WAITLISTED' AND waitlist_offer_expires_at IS NOT NULL;
