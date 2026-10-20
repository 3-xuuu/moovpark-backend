-- V88 — Lịch ngày nghỉ của trung tâm (audit BUSINESS_AUDIT_2026-10-19.md A6-01/Q29, C6).
--
-- Trước đây bộ tạo lịch theo tuần sinh buổi vào mọi ngày khớp thứ, kể cả Tết và ngày lễ; học vụ phải huỷ tay từng buổi.
-- Nay mỗi trung tâm gốc có danh sách ngày nghỉ; bộ tạo lịch bỏ qua các ngày này.
CREATE TABLE center_holidays (
    id                 SERIAL PRIMARY KEY,
    root_tenant_id     INTEGER      NOT NULL,
    holiday_date       DATE         NOT NULL,
    name               VARCHAR(160) NOT NULL,
    created_by_user_id INTEGER,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_center_holidays UNIQUE (root_tenant_id, holiday_date)
);
