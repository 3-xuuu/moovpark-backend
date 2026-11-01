-- Phase 3: mức sử dụng MoovOS của trung tâm, tính sẵn hằng đêm để hồ sơ account không phải đếm học sinh/lớp/nhật ký lúc mở.
-- Chỉ thêm bảng mới. Số V104_18 là tạm: kiểm flyway_schema_history trên prod trước khi merge.
CREATE TABLE crm_account_usage (
    account_id       INTEGER   PRIMARY KEY REFERENCES crm_accounts(id) ON DELETE CASCADE,
    -- Tenant mà số liệu này tính cho: account nối lại sang tenant khác thì dòng cũ không còn khớp và bị bỏ qua khi đọc.
    partner_id       INTEGER   NOT NULL,
    active_students  INTEGER   NOT NULL DEFAULT 0,
    open_classes     INTEGER   NOT NULL DEFAULT 0,
    -- Mốc gần nhất có request của tenant (audit_logs), không phải "đăng nhập": hệ thống không lưu lần đăng nhập cuối.
    last_activity_at TIMESTAMP,
    computed_at      TIMESTAMP NOT NULL DEFAULT now()
);
