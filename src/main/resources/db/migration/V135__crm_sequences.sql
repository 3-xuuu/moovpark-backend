-- Phase 7a: chuỗi chăm sóc khách, chỉ bước MANUAL (tạo việc cho sales).
-- AUTO_EMAIL có trong CHECK nhưng API/runner 7a chưa tạo hoặc chạy bước đó; 7b mở sau.
-- Chỉ THÊM bảng/cột/index. Rollback code an toàn: app cũ bỏ qua bảng/cột mới; muốn rollback schema thì drop
-- crm_sequence_step_runs, crm_sequence_enrollments, crm_sequence_steps, crm_sequences và hai cột nối ở cuối.

-- ───────────────────────── 1) Chuỗi và bước ─────────────────────────
CREATE TABLE crm_sequences (
    id                SERIAL PRIMARY KEY,
    name              VARCHAR(160) NOT NULL,
    description       TEXT,
    kind              VARCHAR(20)  NOT NULL DEFAULT 'MANUAL',
    status            VARCHAR(12)  NOT NULL DEFAULT 'ACTIVE',
    archived_at       TIMESTAMP,
    -- Khoá lạc quan cho PUT: client gửi version đang xem, lệch thì 409.
    version           INTEGER      NOT NULL DEFAULT 1,
    created_by_user_id INTEGER     REFERENCES users(id) ON DELETE SET NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at        TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT ck_crm_sequences_kind CHECK (kind IN ('MANUAL', 'AUTO_EMAIL')),
    CONSTRAINT ck_crm_sequences_status CHECK (status IN ('ACTIVE', 'ARCHIVED')),
    CONSTRAINT ck_crm_sequences_archived CHECK ((status = 'ARCHIVED') = (archived_at IS NOT NULL))
);
CREATE INDEX idx_crm_sequences_status_updated ON crm_sequences (status, updated_at DESC);
CREATE INDEX idx_crm_sequences_name ON crm_sequences (lower(name));

CREATE TABLE crm_sequence_steps (
    id                  SERIAL PRIMARY KEY,
    sequence_id         INTEGER      NOT NULL REFERENCES crm_sequences(id) ON DELETE CASCADE,
    -- Số bước 1..n; runner đọc theo thứ tự này.
    step_no             INTEGER      NOT NULL,
    kind                VARCHAR(20)  NOT NULL DEFAULT 'MANUAL',
    -- MANUAL: CALL/ZALO/EMAIL/OTHER. AUTO_EMAIL 7b để trống rồi dùng template.
    channel             VARCHAR(10),
    title               VARCHAR(255),
    -- Số ngày LÀM VIỆC chờ sau bước trước; 0 = ngay/đầu giờ làm kế tiếp tuỳ thời điểm.
    delay_working_days  INTEGER      NOT NULL DEFAULT 0,
    created_at          TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT uq_crm_sequence_steps_no UNIQUE (sequence_id, step_no),
    CONSTRAINT ck_crm_sequence_steps_no CHECK (step_no > 0 AND step_no <= 100),
    CONSTRAINT ck_crm_sequence_steps_kind CHECK (kind IN ('MANUAL', 'AUTO_EMAIL')),
    CONSTRAINT ck_crm_sequence_steps_channel CHECK (channel IS NULL OR channel IN ('CALL', 'ZALO', 'EMAIL', 'OTHER')),
    CONSTRAINT ck_crm_sequence_steps_delay CHECK (delay_working_days >= 0 AND delay_working_days <= 30),
    -- Bước MANUAL phải đủ dữ liệu để tạo việc; CHECK giữ cả khi có client khác ghi thẳng DB.
    CONSTRAINT ck_crm_sequence_steps_manual CHECK
        (kind <> 'MANUAL' OR (channel IS NOT NULL AND title IS NOT NULL AND btrim(title) <> ''))
);
-- Không tạo index riêng (sequence_id, step_no): UNIQUE ở trên đã tạo index cùng cột.

-- ───────────────────────── 2) Lượt đăng ký chuỗi ─────────────────────────
CREATE TABLE crm_sequence_enrollments (
    id                  BIGSERIAL PRIMARY KEY,
    sequence_id         INTEGER      NOT NULL REFERENCES crm_sequences(id) ON DELETE CASCADE,
    contact_id          INTEGER      NOT NULL REFERENCES crm_contacts(id) ON DELETE CASCADE,
    status              VARCHAR(12)  NOT NULL DEFAULT 'ACTIVE',
    close_reason        VARCHAR(24),
    pause_reason        VARCHAR(16),
    paused_at           TIMESTAMP,
    paused_until        TIMESTAMP,
    -- Bước cuối đã tạo việc (0 = chưa chạy bước nào).
    current_step_no     INTEGER      NOT NULL DEFAULT 0,
    -- Lúc runner được phép xét lượt này; tính theo lịch làm việc của nước khách.
    next_run_at         TIMESTAMP    NOT NULL,
    enrolled_by_user_id INTEGER      REFERENCES users(id) ON DELETE SET NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at          TIMESTAMP    NOT NULL DEFAULT now(),
    closed_at           TIMESTAMP,
    CONSTRAINT ck_crm_sequence_enrollments_status CHECK (status IN ('ACTIVE', 'PAUSED', 'FINISHED', 'STOPPED')),
    CONSTRAINT ck_crm_sequence_enrollments_close CHECK (close_reason IS NULL OR close_reason IN
        ('COMPLETED', 'REPLIED', 'STAGE_CLOSED', 'MANUAL', 'ARCHIVED', 'CONTACT_ERASED',
         'UNSUBSCRIBED', 'BOUNCED', 'COMPLAINED', 'ERROR')),
    CONSTRAINT ck_crm_sequence_enrollments_pause CHECK (pause_reason IS NULL OR pause_reason IN ('MANUAL', 'AUTO_REPLY')),
    -- AUTO_REPLY phải có mốc tự mở lại; MANUAL thì không có (null = chờ người bấm).
    CONSTRAINT ck_crm_sequence_enrollments_pause_until CHECK (
        (pause_reason IS NULL AND paused_until IS NULL)
        OR (pause_reason = 'AUTO_REPLY' AND paused_until IS NOT NULL)
        OR (pause_reason = 'MANUAL' AND paused_until IS NULL)),
    CONSTRAINT ck_crm_sequence_enrollments_step CHECK (current_step_no >= 0),
    CONSTRAINT ck_crm_sequence_enrollments_closed CHECK ((status IN ('FINISHED', 'STOPPED')) = (closed_at IS NOT NULL)),
    CONSTRAINT ck_crm_sequence_enrollments_paused CHECK (status <> 'PAUSED' OR paused_at IS NOT NULL)
);

-- Một khách tối đa MỘT chuỗi đang mở. PAUSED vẫn tính là mở: khách không bị hai chuỗi giành nhau.
CREATE UNIQUE INDEX uq_crm_sequence_enrollments_open
    ON crm_sequence_enrollments (contact_id) WHERE status IN ('ACTIVE', 'PAUSED');
-- Runner quét cả ACTIVE lẫn PAUSED để đóng lượt lỗi thời; ACTIVE mới được tạo việc.
CREATE INDEX idx_crm_sequence_enrollments_open_due
    ON crm_sequence_enrollments (next_run_at, id) WHERE status IN ('ACTIVE', 'PAUSED');
CREATE INDEX idx_crm_sequence_enrollments_sequence
    ON crm_sequence_enrollments (sequence_id, status, created_at DESC);
CREATE INDEX idx_crm_sequence_enrollments_contact
    ON crm_sequence_enrollments (contact_id, created_at DESC);
-- Tự mở lại sau thư tự động vắng mặt.
CREATE INDEX idx_crm_sequence_enrollments_auto_resume
    ON crm_sequence_enrollments (paused_until)
    WHERE status = 'PAUSED' AND pause_reason = 'AUTO_REPLY';

-- ───────────────────────── 3) Từng bước đã chạy ─────────────────────────
CREATE TABLE crm_sequence_step_runs (
    id            BIGSERIAL PRIMARY KEY,
    enrollment_id BIGINT       NOT NULL REFERENCES crm_sequence_enrollments(id) ON DELETE CASCADE,
    step_id       INTEGER      NOT NULL REFERENCES crm_sequence_steps(id) ON DELETE CASCADE,
    -- Sao chép số bước để lịch sử vẫn đọc được nếu bước bị sửa/xoá (7b).
    step_no       INTEGER      NOT NULL,
    status        VARCHAR(16)  NOT NULL DEFAULT 'TASK_CREATED',
    task_id       INTEGER      REFERENCES crm_tasks(id) ON DELETE SET NULL,
    message_id    INTEGER      REFERENCES crm_messages(id) ON DELETE SET NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT now(),
    completed_at  TIMESTAMP,
    CONSTRAINT uq_crm_sequence_step_runs_step UNIQUE (enrollment_id, step_id),
    CONSTRAINT uq_crm_sequence_step_runs_no UNIQUE (enrollment_id, step_no),
    CONSTRAINT ck_crm_sequence_step_runs_status CHECK
        (status IN ('TASK_CREATED', 'COMPLETED', 'SKIPPED', 'FAILED')),
    CONSTRAINT ck_crm_sequence_step_runs_no CHECK (step_no > 0)
);
CREATE INDEX idx_crm_sequence_step_runs_enrollment ON crm_sequence_step_runs (enrollment_id, created_at);
CREATE INDEX idx_crm_sequence_step_runs_task
    ON crm_sequence_step_runs (task_id) WHERE task_id IS NOT NULL;
CREATE INDEX idx_crm_sequence_step_runs_message
    ON crm_sequence_step_runs (message_id) WHERE message_id IS NOT NULL;

-- ───────────────────────── 4) Nối thư/việc về lượt chuỗi ─────────────────────────
ALTER TABLE crm_messages
    ADD COLUMN sequence_enrollment_id BIGINT REFERENCES crm_sequence_enrollments(id) ON DELETE SET NULL;
ALTER TABLE crm_tasks
    ADD COLUMN sequence_enrollment_id BIGINT REFERENCES crm_sequence_enrollments(id) ON DELETE SET NULL;

CREATE INDEX idx_crm_messages_sequence_enrollment
    ON crm_messages (sequence_enrollment_id) WHERE sequence_enrollment_id IS NOT NULL;
CREATE INDEX idx_crm_tasks_sequence_enrollment
    ON crm_tasks (sequence_enrollment_id) WHERE sequence_enrollment_id IS NOT NULL;

COMMENT ON TABLE crm_sequences IS 'Chuỗi chăm sóc (Phase 7). 7a chỉ MANUAL; AUTO_EMAIL bật ở 7b';
COMMENT ON COLUMN crm_sequence_enrollments.next_run_at IS 'Giờ máy chủ; ACTIVE tới hạn mới tạo việc, PAUSED vẫn được quét để đóng';
COMMENT ON COLUMN crm_sequence_enrollments.current_step_no IS 'Bước cuối đã tạo việc; 0 = chưa chạy';
COMMENT ON COLUMN crm_sequence_step_runs.status IS 'TASK_CREATED = đã tạo việc, đang chờ sales đánh dấu xong';
