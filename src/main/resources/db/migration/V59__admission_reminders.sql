-- V59 — Nhắc lead trước giờ kiểm tra đầu vào / học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.7).
-- Mỗi lịch nhắc đúng một lần: AdmissionReminderJob đặt reminder_sent_at sau khi xử lý (kể cả lead không có email).
ALTER TABLE placement_tests ADD COLUMN reminder_sent_at TIMESTAMP;
ALTER TABLE trial_bookings  ADD COLUMN reminder_sent_at TIMESTAMP;
CREATE INDEX idx_trial_bookings_remind ON trial_bookings(class_schedule_id) WHERE status = 'BOOKED' AND reminder_sent_at IS NULL;
CREATE INDEX idx_placement_tests_remind ON placement_tests(scheduled_at) WHERE status = 'SCHEDULED' AND reminder_sent_at IS NULL;
