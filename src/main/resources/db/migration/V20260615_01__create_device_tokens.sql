-- ──────────────────────────────────────────────────────────────────────────
-- Device push tokens cho "chuông gọi killed-state" (CallKit/ConnectionService).
--
-- WHY tach khoi OneSignal: chuong goi full-screen luc app TAT can:
--   • Android: FCM data-only priority=high → background handler bat CallKit.
--   • iOS:     PushKit VoIP push (APNs) — OneSignal KHONG gui duoc VoIP.
-- Nen ta luu rieng token cua tung thiet bi de BE tu day FCM/APNs-VoIP.
--
-- token_type: FCM (Android, ca iOS-data neu can) | VOIP (iOS PushKit).
-- 1 user nhieu thiet bi → nhieu dong; token UNIQUE de register idempotent (upsert).
-- DB la PostgreSQL.
-- ──────────────────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS device_tokens (
    id         SERIAL PRIMARY KEY,
    user_id    INTEGER      NOT NULL,
    platform   VARCHAR(16)  NOT NULL,   -- ANDROID | IOS
    token_type VARCHAR(8)   NOT NULL,   -- FCM | VOIP
    token      VARCHAR(512) NOT NULL,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

-- token la dinh danh thiet bi-kenh → UNIQUE de upsert (re-register chi update user_id).
CREATE UNIQUE INDEX IF NOT EXISTS ux_device_tokens_token ON device_tokens (token);
-- Lookup khi gui push cho 1 callee.
CREATE INDEX IF NOT EXISTS ix_device_tokens_user ON device_tokens (user_id);
