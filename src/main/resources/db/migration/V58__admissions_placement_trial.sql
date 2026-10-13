-- V58 — Tuyển sinh có lịch (docs/VONG_DOI_HOC_VIEN_PLAN.md L3, §4.1).
--
-- Kiểm tra đầu vào (placement_tests) và học thử (trial_bookings) là hai hoạt động có lịch gắn vào lead. Học thử chiếm một chỗ
-- của một buổi thật, chỉ ở lớp bật allow_trial. Kết quả kiểm tra nhập tay (điểm / mức), tuỳ chọn tính theo một khung đánh giá.
-- leads.enrolled_at là mốc "đã nhập học" (có ghi danh ACTIVE) để KPI phễu tính theo nhập học thay vì lúc chốt WON.

ALTER TABLE classes ADD COLUMN allow_trial BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE leads   ADD COLUMN enrolled_at TIMESTAMP;

-- status: SCHEDULED | COMPLETED | NO_SHOW | CANCELLED.
CREATE TABLE placement_tests (
    id                    SERIAL PRIMARY KEY,
    root_tenant_id        INTEGER      NOT NULL REFERENCES partners(id),
    partner_id            INTEGER      NOT NULL REFERENCES partners(id),
    lead_id               INTEGER      NOT NULL REFERENCES leads(id) ON DELETE CASCADE,
    course_id             INTEGER      REFERENCES courses(id) ON DELETE SET NULL,
    framework_id          INTEGER      REFERENCES assessment_frameworks(id) ON DELETE SET NULL,
    scheduled_at          TIMESTAMP    NOT NULL,
    examiner_staff_id     INTEGER      REFERENCES staffs(id) ON DELETE SET NULL,
    examiner_teacher_id   INTEGER      REFERENCES teachers(id) ON DELETE SET NULL,
    status                VARCHAR(12)  NOT NULL DEFAULT 'SCHEDULED',
    result_score          NUMERIC(9,3),
    result_level          VARCHAR(100),
    result_notes          TEXT,
    result_entries        TEXT,
    result_calc           TEXT,
    external_certificate  TEXT,
    recommended_course_id INTEGER      REFERENCES courses(id) ON DELETE SET NULL,
    valid_until           DATE,
    completed_at          TIMESTAMP,
    created_by_user_id    INTEGER,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP,
    CONSTRAINT ck_placement_tests_status CHECK (status IN ('SCHEDULED', 'COMPLETED', 'NO_SHOW', 'CANCELLED'))
);
CREATE INDEX idx_placement_tests_lead  ON placement_tests(lead_id);
CREATE INDEX idx_placement_tests_tenant ON placement_tests(root_tenant_id, scheduled_at);

-- status: BOOKED | ATTENDED | NO_SHOW | CANCELLED | CONVERTED.
CREATE TABLE trial_bookings (
    id                    SERIAL PRIMARY KEY,
    root_tenant_id        INTEGER      NOT NULL REFERENCES partners(id),
    partner_id            INTEGER      NOT NULL REFERENCES partners(id),
    lead_id               INTEGER      NOT NULL REFERENCES leads(id) ON DELETE CASCADE,
    class_id              INTEGER      NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    class_schedule_id     INTEGER      NOT NULL REFERENCES class_schedules(id) ON DELETE CASCADE,
    status                VARCHAR(12)  NOT NULL DEFAULT 'BOOKED',
    teacher_feedback      TEXT,
    recommended_course_id INTEGER      REFERENCES courses(id) ON DELETE SET NULL,
    feedback_by_user_id   INTEGER,
    feedback_at           TIMESTAMP,
    created_by_user_id    INTEGER,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP,
    CONSTRAINT ck_trial_bookings_status CHECK (status IN ('BOOKED', 'ATTENDED', 'NO_SHOW', 'CANCELLED', 'CONVERTED'))
);
CREATE INDEX idx_trial_bookings_lead     ON trial_bookings(lead_id);
CREATE INDEX idx_trial_bookings_schedule ON trial_bookings(class_schedule_id) WHERE status IN ('BOOKED', 'ATTENDED', 'CONVERTED');
-- Một lead chỉ giữ một chỗ còn sống ở mỗi buổi.
CREATE UNIQUE INDEX uq_trial_bookings_live ON trial_bookings(lead_id, class_schedule_id) WHERE status IN ('BOOKED', 'ATTENDED', 'CONVERTED');
