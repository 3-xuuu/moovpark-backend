-- V47 — Phiếu kỳ (học bạ): vòng đời, duyệt nhiều bước, bản chụp đã phát hành, revision
-- (docs/HOC_BA_DIEN_TU_PLAN.md H1, §3.2–3.3, §4.1).
--
-- Phiếu đánh giá cũ (bảng reports) trộn hai thứ khác bản chất: nhận xét theo BUỔI học và tổng kết theo KỲ. Hai thứ này tách
-- hẳn (plan Q6, luật 8):
--   * reports        → chỉ còn nhận xét theo buổi (period_type = 'SESSION'); API /api/reports giữ nguyên.
--   * period_reports → phiếu kỳ, thứ cấu thành học bạ. Có kỳ, vòng đời, khoá, bản chụp đã phát hành.
-- Chưa có dữ liệu thật (Q7) nên phiếu kỳ cũ (period_type = 'TERM') bị xoá, không backfill. File đính kèm của chúng trên
-- storage mồ côi — chỉ là dữ liệu demo.
DELETE FROM reports WHERE period_type <> 'SESSION';
ALTER TABLE reports ADD CONSTRAINT ck_reports_session_only CHECK (period_type = 'SESSION');

-- Cấu hình quy trình của kỳ. Đặt trên kỳ cho tới khi H3 có cài đặt học bạ theo trung tâm (kế thừa gói quốc gia):
--   approval_steps: số bước duyệt 0–3 (0 = giáo viên nộp là duyệt luôn);
--   release_mode: ON_APPROVE (duyệt xong là thấy), SCHEDULED_DATE (tới release_at của kỳ), MANUAL_BULK (quản lý bấm công bố).
ALTER TABLE academic_periods
    ADD COLUMN approval_steps INTEGER     NOT NULL DEFAULT 1,
    ADD COLUMN release_mode   VARCHAR(16) NOT NULL DEFAULT 'ON_APPROVE';
ALTER TABLE academic_periods
    ADD CONSTRAINT ck_academic_periods_steps   CHECK (approval_steps BETWEEN 0 AND 3),
    ADD CONSTRAINT ck_academic_periods_release CHECK (release_mode IN ('ON_APPROVE', 'SCHEDULED_DATE', 'MANUAL_BULK'));

-- Phiếu kỳ: 1 học viên + 1 lớp + 1 kỳ = tối đa 1 phiếu (luật 5). class_id NOT NULL — NULL sẽ vô hiệu unique của Postgres.
--
-- Nội dung đang sửa nằm ngay trên dòng này; mỗi lần nộp / duyệt / trả / đính chính ghi thêm một dòng report_revisions.
-- Phụ huynh, PDF, AI, growth profile, churn chỉ đọc bản chụp = revision có revision_no = published_revision_no (luật 1).
-- program_id không lưu: chương trình suy từ lớp → khoá, để không lệch khi lớp đổi khoá.
CREATE TABLE period_reports (
    id                    SERIAL PRIMARY KEY,
    root_tenant_id        INTEGER      NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    period_id             INTEGER      NOT NULL REFERENCES academic_periods(id) ON DELETE RESTRICT,
    class_id              INTEGER      NOT NULL REFERENCES classes(id) ON DELETE RESTRICT,
    student_id            INTEGER      NOT NULL REFERENCES students(id) ON DELETE RESTRICT,
    teacher_id            INTEGER      REFERENCES teachers(id) ON DELETE SET NULL,
    report_template_id    INTEGER,
    level                 VARCHAR(50),
    comment               TEXT,
    detail_results        TEXT,
    ai_draft_used         BOOLEAN      NOT NULL DEFAULT FALSE,
    ai_draft_edit_ratio   NUMERIC(5,4),
    ai_strengths          TEXT,
    ai_improvements       TEXT,
    ai_next_steps         TEXT,
    status                VARCHAR(10)  NOT NULL DEFAULT 'DRAFT',
    approval_step         INTEGER      NOT NULL DEFAULT 0,
    submitted_at          TIMESTAMP,
    returned_reason       VARCHAR(500),
    current_revision      INTEGER      NOT NULL DEFAULT 0,
    published_revision_no INTEGER,
    released_at           TIMESTAMP,
    not_released          BOOLEAN      NOT NULL DEFAULT FALSE,
    approved_at           TIMESTAMP,
    approved_by_user_id   INTEGER,
    deleted_at            TIMESTAMP,
    created_at            TIMESTAMP,
    updated_at            TIMESTAMP,
    CONSTRAINT ck_period_reports_status CHECK (status IN ('DRAFT', 'SUBMITTED', 'RETURNED', 'APPROVED')),
    CONSTRAINT ck_period_reports_step   CHECK (approval_step BETWEEN 0 AND 3)
);
CREATE UNIQUE INDEX uq_period_reports_student_class_period
    ON period_reports(student_id, class_id, period_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_period_reports_period_class ON period_reports(period_id, class_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_period_reports_student      ON period_reports(student_id) WHERE deleted_at IS NULL;
CREATE INDEX idx_period_reports_root_status  ON period_reports(root_tenant_id, status) WHERE deleted_at IS NULL;

-- Nhật ký bất biến của phiếu kỳ: nội dung đầy đủ tại mỗi lần chuyển trạng thái (luật 3).
CREATE TABLE report_revisions (
    id             SERIAL PRIMARY KEY,
    report_id      INTEGER     NOT NULL REFERENCES period_reports(id) ON DELETE CASCADE,
    revision_no    INTEGER     NOT NULL,
    action         VARCHAR(16) NOT NULL,
    approval_step  INTEGER ,
    content        TEXT        NOT NULL,
    reason         VARCHAR(500),
    actor_user_id  INTEGER,
    created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_report_revisions UNIQUE (report_id, revision_no),
    CONSTRAINT ck_report_revisions_action CHECK (action IN ('SUBMIT', 'APPROVE_STEP', 'APPROVE', 'RETURN', 'REOPEN', 'RELEASE'))
);
