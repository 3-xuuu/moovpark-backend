-- V84 — Sổ đồng ý xử lý dữ liệu theo từng mục đích (audit BUSINESS_AUDIT_2026-10-19.md A13-01/Q37, nền cho C9).
--
-- Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15 Điều 9: đồng ý phải theo từng mục đích, im lặng không phải đồng ý.
-- Một ô đồng ý chung (như marketing_consent hiện có từ V74) không đủ cho vận hành học tập, xử lý AI, công bố
-- hình ảnh/tên bé. Append-only: mỗi lần đồng ý/rút đồng ý ghi một dòng mới, không update dòng cũ, để giữ lịch
-- sử cho yêu cầu của chủ thể dữ liệu (xem/xuất/xoá) và cho việc rút đồng ý sau này.
CREATE TABLE parent_consents (
    id              SERIAL PRIMARY KEY,
    parent_id       INTEGER     NOT NULL REFERENCES parents(id) ON DELETE CASCADE,
    purpose         VARCHAR(32) NOT NULL,
    granted         BOOLEAN     NOT NULL,
    source          VARCHAR(16),
    notice_version  VARCHAR(32),
    actor_user_id   INTEGER,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP,
    CONSTRAINT ck_parent_consents_purpose CHECK (purpose IN
        ('LEARNING_OPERATIONS', 'AI_PROCESSING', 'IMAGE_NAME_PUBLICATION', 'MARKETING')),
    CONSTRAINT ck_parent_consents_source CHECK (source IS NULL OR source IN ('WEBSITE', 'APP', 'STAFF', 'PAPER'))
);
-- Đọc trạng thái hiện tại = dòng mới nhất theo (parent_id, purpose); sắp theo id vì append-only tăng dần cùng thời gian.
CREATE INDEX idx_parent_consents_parent_purpose ON parent_consents(parent_id, purpose, id DESC);
