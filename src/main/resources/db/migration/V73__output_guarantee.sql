-- V73 — Cam kết đầu ra có điều kiện đo được (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5).
--
-- Khoá bật `guarantee.enabled` trong academic policy thì mỗi học viên được chốt COMPLETED có một dòng ở đây. Điều kiện (chuyên cần,
-- % bài tập đã nộp, mức xếp loại phiếu kỳ cuối) được CHỤP lại lúc chốt kết quả, để chính sách đổi sau không đổi cái đã cam kết.
-- Học viên nộp / trung tâm ghi kết quả đầu ra (vd. điểm IELTS) trước result_deadline:
--   đạt                       → ACHIEVED
--   chưa đạt + đủ điều kiện   → RETAKE_GRANTED (quyền học lại miễn phí, dùng trước retake_valid_until) → REDEEMED khi đã xếp lớp 0 đồng
--   chưa đạt + thiếu điều kiện → NOT_ELIGIBLE
--   quá hạn mà chưa có kết quả / chưa dùng quyền → EXPIRED
CREATE TABLE output_guarantees (
    id                      SERIAL PRIMARY KEY,
    root_tenant_id          INTEGER      NOT NULL REFERENCES partners(id),
    student_id              INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_id                INTEGER      NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    status                  VARCHAR(16)  NOT NULL DEFAULT 'TRACKING',
    conditions_met          BOOLEAN      NOT NULL,
    conditions              JSONB        NOT NULL,
    result_deadline         DATE         NOT NULL,
    result_recorded_at      TIMESTAMP,
    result_note             VARCHAR(500),
    result_evidence_url     VARCHAR(500),
    result_by_user_id       INTEGER,
    retake_valid_until      DATE,
    retake_registration_id  INTEGER      REFERENCES registration_requests(id) ON DELETE SET NULL,
    deadline_reminded_at    TIMESTAMP,
    created_at              TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP,
    CONSTRAINT ck_output_guarantees_status CHECK (status IN
        ('TRACKING', 'ACHIEVED', 'RETAKE_GRANTED', 'NOT_ELIGIBLE', 'REDEEMED', 'EXPIRED')),
    CONSTRAINT uq_output_guarantees_student_class UNIQUE (student_id, class_id)
);
CREATE INDEX idx_output_guarantees_root_status ON output_guarantees(root_tenant_id, status);
CREATE INDEX idx_output_guarantees_deadline ON output_guarantees(status, result_deadline);
