-- Phase E4: Web Push cho thong bao CRM tren trinh duyet. Chi them bang moi, rollback = DROP TABLE.
-- So V147 lay sau V146; kiem flyway_schema_history tren prod truoc khi merge.

-- Moi trinh duyet dang ky mot endpoint. Endpoint la dinh danh duy nhat toan cau; mot may co the doi user dang nhap
-- nen upsert se chuyen chu so huu theo lan dang ky moi nhat.
CREATE TABLE crm_push_subscriptions (
    id           SERIAL PRIMARY KEY,
    user_id      INTEGER      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    endpoint     TEXT         NOT NULL UNIQUE,
    p256dh       VARCHAR(200) NOT NULL,
    auth         VARCHAR(100) NOT NULL,
    user_agent   VARCHAR(300),
    created_at   TIMESTAMP    NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX idx_crm_push_subscriptions_user ON crm_push_subscriptions (user_id);

-- Rollback: DROP TABLE crm_push_subscriptions;
