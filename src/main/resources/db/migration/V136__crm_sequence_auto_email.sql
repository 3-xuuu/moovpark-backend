-- Phase 7b: bước AUTO_EMAIL cho chuỗi chăm sóc.
-- Bước AUTO_EMAIL dùng mẫu 1:1 (ONE_TO_ONE), gửi trong luồng mới hoặc trả lời trong luồng cũ.
-- Chỉ THÊM cột/ràng buộc/trạng thái; rollback code an toàn (app cũ bỏ qua cột mới). Script rollback đầy đủ ở cuối file.

-- ───────────────────────── 1) Bước AUTO_EMAIL ─────────────────────────
-- ON DELETE RESTRICT, không SET NULL: bước AUTO_EMAIL bắt buộc có template_id, nên SET NULL sẽ làm chính CHECK dưới
-- thất bại lúc xoá mẫu. Mẫu chỉ được archive; xoá cứng phải xử lý bước trước.
ALTER TABLE crm_sequence_steps
    ADD COLUMN template_id INTEGER REFERENCES crm_templates(id) ON DELETE RESTRICT,
    ADD COLUMN thread_mode VARCHAR(10);

ALTER TABLE crm_sequence_steps
    ADD CONSTRAINT ck_crm_sequence_steps_thread_mode
        CHECK (thread_mode IS NULL OR thread_mode IN ('NEW', 'REPLY')),
    -- Bước AUTO_EMAIL phải có mẫu và cách gửi; bước MANUAL không được mang dữ liệu của thư tự động.
    ADD CONSTRAINT ck_crm_sequence_steps_auto_email CHECK (
        (kind = 'AUTO_EMAIL' AND template_id IS NOT NULL AND thread_mode IN ('NEW', 'REPLY') AND channel IS NULL)
        OR (kind = 'MANUAL' AND template_id IS NULL AND thread_mode IS NULL));

-- ───────────────────────── 2) Trạng thái run của thư đã xếp hàng ─────────────────────────
ALTER TABLE crm_sequence_step_runs
    DROP CONSTRAINT ck_crm_sequence_step_runs_status;
ALTER TABLE crm_sequence_step_runs
    ADD CONSTRAINT ck_crm_sequence_step_runs_status CHECK
        (status IN ('TASK_CREATED', 'MESSAGE_QUEUED', 'COMPLETED', 'SKIPPED', 'FAILED'));

-- ───────────────────────── 3) Lý do tạm dừng / dừng mới ─────────────────────────
-- TEMPLATE_ARCHIVED/MISSING_VARIABLES dài hơn 16 ký tự của cột 7a.
ALTER TABLE crm_sequence_enrollments
    ALTER COLUMN pause_reason TYPE VARCHAR(24);
ALTER TABLE crm_sequence_enrollments
    DROP CONSTRAINT ck_crm_sequence_enrollments_pause;
ALTER TABLE crm_sequence_enrollments
    DROP CONSTRAINT ck_crm_sequence_enrollments_pause_until;
ALTER TABLE crm_sequence_enrollments
    ADD CONSTRAINT ck_crm_sequence_enrollments_pause_until CHECK (
        -- Chỉ lượt PAUSED mới được mang lý do tạm dừng; lý do đó phải khớp mốc tự mở lại.
        (status <> 'PAUSED' AND pause_reason IS NULL AND paused_until IS NULL)
        OR (status = 'PAUSED' AND pause_reason IS NOT NULL AND paused_at IS NOT NULL
            AND ((pause_reason = 'AUTO_REPLY' AND paused_until IS NOT NULL)
                 OR (pause_reason IN ('MANUAL', 'TEMPLATE_ARCHIVED', 'MISSING_VARIABLES', 'NO_EMAIL')
                     AND paused_until IS NULL))));

ALTER TABLE crm_sequence_enrollments
    DROP CONSTRAINT ck_crm_sequence_enrollments_close;
ALTER TABLE crm_sequence_enrollments
    ADD CONSTRAINT ck_crm_sequence_enrollments_close CHECK (close_reason IS NULL OR close_reason IN
        ('COMPLETED', 'REPLIED', 'STAGE_CLOSED', 'MANUAL', 'ARCHIVED', 'CONTACT_ERASED',
         'UNSUBSCRIBED', 'BOUNCED', 'COMPLAINED', 'CONSENT', 'ERROR'));

-- ───────────────────────── 4) Chỉ mục cho làn sequence của outbox và hạn mức theo sales ─────────────────────────
-- Làn sequence chạy sau làn 1:1, trước làn chiến dịch; chỉ mục bộ phận giữ câu lấy lô kế tiếp rẻ.
CREATE INDEX idx_crm_messages_sequence_outbox ON crm_messages (id)
    WHERE status = 'QUEUED' AND campaign_id IS NULL AND sequence_enrollment_id IS NOT NULL;
-- Đếm thư tự động trong ngày của một sales (hạn mức 40/sales/ngày).
CREATE INDEX idx_crm_messages_sequence_owner_day ON crm_messages (sent_by_user_id, COALESCE(sent_at, created_at))
    WHERE sequence_enrollment_id IS NOT NULL;

COMMENT ON COLUMN crm_sequence_steps.template_id IS 'Mẫu 1:1 dùng cho bước AUTO_EMAIL (Phase 7b)';
COMMENT ON COLUMN crm_sequence_steps.thread_mode IS 'NEW = mở luồng mới; REPLY = trả lời trong luồng gần nhất';
COMMENT ON COLUMN crm_sequence_step_runs.status IS
    'TASK_CREATED = việc đang chờ sales; MESSAGE_QUEUED = thư đang chờ outbox/gửi xong; COMPLETED/FAILED/SKIPPED = kết thúc';

-- ───────────────────────── 5) Rollback (chạy tay, không nằm trong Flyway) ─────────────────────────
-- Chuyển dữ liệu về đúng miền giá trị V135 trước khi hạ cột/ràng buộc.
-- UPDATE crm_sequence_enrollments SET close_reason = 'ERROR' WHERE close_reason = 'CONSENT';
-- UPDATE crm_sequence_enrollments SET pause_reason = 'MANUAL', paused_until = NULL
--     WHERE pause_reason IS NOT NULL AND pause_reason NOT IN ('MANUAL', 'AUTO_REPLY');
-- ALTER TABLE crm_sequence_enrollments ALTER COLUMN pause_reason TYPE VARCHAR(16);
-- ALTER TABLE crm_sequence_enrollments DROP CONSTRAINT IF EXISTS ck_crm_sequence_enrollments_pause_until;
-- ALTER TABLE crm_sequence_enrollments ADD CONSTRAINT ck_crm_sequence_enrollments_pause
--     CHECK (pause_reason IS NULL OR pause_reason IN ('MANUAL', 'AUTO_REPLY'));
-- ALTER TABLE crm_sequence_enrollments ADD CONSTRAINT ck_crm_sequence_enrollments_pause_until CHECK (
--     (pause_reason IS NULL AND paused_until IS NULL)
--     OR (pause_reason = 'AUTO_REPLY' AND paused_until IS NOT NULL)
--     OR (pause_reason = 'MANUAL' AND paused_until IS NULL));
-- ALTER TABLE crm_sequence_enrollments DROP CONSTRAINT IF EXISTS ck_crm_sequence_enrollments_close;
-- ALTER TABLE crm_sequence_enrollments ADD CONSTRAINT ck_crm_sequence_enrollments_close CHECK (close_reason IS NULL OR close_reason IN
--     ('COMPLETED', 'REPLIED', 'STAGE_CLOSED', 'MANUAL', 'ARCHIVED', 'CONTACT_ERASED',
--      'UNSUBSCRIBED', 'BOUNCED', 'COMPLAINED', 'ERROR'));
-- UPDATE crm_sequence_step_runs SET status = 'COMPLETED', completed_at = COALESCE(completed_at, now())
--     WHERE status = 'MESSAGE_QUEUED';
-- ALTER TABLE crm_sequence_step_runs DROP CONSTRAINT IF EXISTS ck_crm_sequence_step_runs_status;
-- ALTER TABLE crm_sequence_step_runs ADD CONSTRAINT ck_crm_sequence_step_runs_status
--     CHECK (status IN ('TASK_CREATED', 'COMPLETED', 'SKIPPED', 'FAILED'));
-- DELETE FROM crm_sequence_steps WHERE kind = 'AUTO_EMAIL';
-- UPDATE crm_sequences SET kind = 'MANUAL' WHERE kind = 'AUTO_EMAIL';
-- ALTER TABLE crm_sequence_steps DROP CONSTRAINT IF EXISTS ck_crm_sequence_steps_auto_email;
-- ALTER TABLE crm_sequence_steps DROP CONSTRAINT IF EXISTS ck_crm_sequence_steps_thread_mode;
-- ALTER TABLE crm_sequence_steps DROP COLUMN IF EXISTS thread_mode;
-- ALTER TABLE crm_sequence_steps DROP COLUMN IF EXISTS template_id;
-- DROP INDEX IF EXISTS idx_crm_messages_sequence_owner_day;
-- DROP INDEX IF EXISTS idx_crm_messages_sequence_outbox;
