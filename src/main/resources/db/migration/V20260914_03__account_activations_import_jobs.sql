-- ============================================================================
-- V20260914_03: account_activations + import_jobs
--   (docs/MIGRATION_CENTER_PLAN.md đợt A — A1 kích hoạt tài khoản, A6 lịch sử import)
--
-- account_activations
--   Thay mật khẩu mặc định chung "Moovpark@123" (import Excel + convert lead) bằng
--   mã kích hoạt 1 lần. Tài khoản tạo ra ở users.is_active=false + mật khẩu ngẫu
--   nhiên; phụ huynh/giáo viên tự đặt mật khẩu khi kích hoạt.
--   channel: EMAIL (gửi link) | CODE (in mã, giao tay — khi không có email).
--   Chỉ lưu HASH của mã (SHA-256), không lưu mã thô. 1 user có thể có nhiều dòng
--   (phát lại mã) — dòng cũ bị vô hiệu bằng used_at/expires_at, không xoá.
--
-- import_jobs
--   Lịch sử mỗi lần COMMIT import Excel (preview không ghi). Đợt B mở rộng thành
--   migration_jobs (progress/rollback) — KHÔNG tạo bảng thứ 2.
-- ============================================================================

CREATE TABLE IF NOT EXISTS account_activations (
    id           BIGSERIAL PRIMARY KEY,
    user_id      INTEGER      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    channel      VARCHAR(16)  NOT NULL,
    code_hash    VARCHAR(64)  NOT NULL,
    expires_at   TIMESTAMP    NOT NULL,
    used_at      TIMESTAMP    NULL,
    issued_by    INTEGER      NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_account_activations_channel CHECK (channel IN ('EMAIL', 'CODE'))
);
CREATE INDEX IF NOT EXISTS ix_account_activations_user ON account_activations(user_id);
CREATE INDEX IF NOT EXISTS ix_account_activations_code ON account_activations(code_hash);

CREATE TABLE IF NOT EXISTS import_jobs (
    id               BIGSERIAL PRIMARY KEY,
    root_partner_id  INTEGER      NOT NULL,
    actor_user_id    INTEGER      NULL,
    kind             VARCHAR(20)  NOT NULL,
    file_name        VARCHAR(255) NULL,
    file_sha256      VARCHAR(64)  NULL,
    mode             VARCHAR(10)  NOT NULL,
    status           VARCHAR(12)  NOT NULL,
    rows_total       INTEGER      NOT NULL DEFAULT 0,
    created_count    INTEGER      NOT NULL DEFAULT 0,
    linked_count     INTEGER      NOT NULL DEFAULT 0,
    duplicate_count  INTEGER      NOT NULL DEFAULT 0,
    error_count      INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_import_jobs_kind   CHECK (kind IN ('STUDENT', 'ACADEMIC', 'CLASS', 'PAYROLL')),
    CONSTRAINT ck_import_jobs_mode   CHECK (mode IN ('STRICT', 'LENIENT')),
    CONSTRAINT ck_import_jobs_status CHECK (status IN ('COMMITTED', 'REJECTED'))
);
CREATE INDEX IF NOT EXISTS ix_import_jobs_partner_created ON import_jobs(root_partner_id, created_at DESC);
