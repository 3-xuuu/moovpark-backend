-- Phase C: SLA phản hồi tính theo giờ làm việc của nước khách.
-- Số V127 là số kế tiếp sau V126 trên main; đổi lại lúc merge nếu nhánh khác lấy mất.
-- Chỉ thêm cột nullable (trừ sla_status có default) và index: rollback an toàn, không đụng dữ liệu cũ.
-- Không backfill: khách cũ bắt đầu đo từ lần gán hoặc lần khách gửi thư/tin kế tiếp, tránh bắn một loạt "quá SLA" giả.

ALTER TABLE crm_contacts ADD COLUMN sla_status VARCHAR(10) NOT NULL DEFAULT 'NONE';
ALTER TABLE crm_contacts ADD COLUMN sla_started_at TIMESTAMP;
ALTER TABLE crm_contacts ADD COLUMN sla_due_at TIMESTAMP;
ALTER TABLE crm_contacts ADD COLUMN first_response_at TIMESTAMP;
ALTER TABLE crm_contacts ADD COLUMN sla_breached_at TIMESTAMP;

ALTER TABLE crm_contacts ADD CONSTRAINT ck_crm_contacts_sla_status
    CHECK (sla_status IN ('NONE', 'RUNNING', 'MET', 'BREACHED'));

-- Job 5 phút chỉ quét khách đang chạy; index hẹp để không phải đọc cả bảng khách.
CREATE INDEX idx_crm_contacts_sla_running ON crm_contacts (sla_due_at, id) WHERE sla_status = 'RUNNING';
-- Danh sách vi phạm cho giám đốc lọc theo nước.
CREATE INDEX idx_crm_contacts_sla_breached ON crm_contacts (country, sla_due_at) WHERE sla_status = 'BREACHED';
