-- V90 — Hạn xử lý yêu cầu quyền dữ liệu (audit BUSINESS_AUDIT_2026-10-19.md A13-03, C9).
--
-- Yêu cầu xoá dữ liệu trước đây không có hạn xử lý nên không ai biết yêu cầu nào quá hạn. due_at = ngày gửi + số ngày cấu hình
-- (app.privacy.request-sla-days); sla_reminded_at chặn nhắc lặp chủ trung tâm.
ALTER TABLE data_deletion_requests ADD COLUMN due_at TIMESTAMP;
ALTER TABLE data_deletion_requests ADD COLUMN sla_reminded_at TIMESTAMP;
UPDATE data_deletion_requests SET due_at = created_at + INTERVAL '30 days' WHERE due_at IS NULL;
