-- V63 — Kết thúc khoá (docs/VONG_DOI_HOC_VIEN_PLAN.md L4, §4.5).
--
-- Kết quả hoàn thành là CỘT RIÊNG của ghi danh, không phải trạng thái mới: `status` giữ ACTIVE nên hơn 40 truy vấn đọc
-- cũ (danh sách lớp, phiếu kỳ, điểm danh) vẫn thấy học viên sau khi khoá kết thúc — phiếu cuối kỳ và chứng chỉ cần họ.
ALTER TABLE student_classes
    ADD COLUMN completion_result VARCHAR(16),
    ADD COLUMN completed_at      TIMESTAMP,
    ADD COLUMN completion_detail JSONB;
ALTER TABLE student_classes
    ADD CONSTRAINT ck_student_classes_completion CHECK (completion_result IS NULL OR completion_result IN ('COMPLETED', 'NOT_COMPLETED'));

-- Mỗi lớp theo khoá có tối đa một đợt rà soát cuối khoá. status: OPEN (job mở khi quá ngày kết thúc) | COMPLETED (học vụ chốt).
CREATE TABLE class_end_reviews (
    id                   SERIAL PRIMARY KEY,
    root_tenant_id       INTEGER     NOT NULL REFERENCES partners(id),
    class_id             INTEGER     NOT NULL UNIQUE REFERENCES classes(id) ON DELETE CASCADE,
    status               VARCHAR(12) NOT NULL DEFAULT 'OPEN',
    opened_at            TIMESTAMP   NOT NULL DEFAULT NOW(),
    completed_at         TIMESTAMP,
    completed_by_user_id INTEGER,
    summary              JSONB,
    CONSTRAINT ck_class_end_reviews_status CHECK (status IN ('OPEN', 'COMPLETED'))
);
CREATE INDEX idx_class_end_reviews_root_status ON class_end_reviews(root_tenant_id, status);

ALTER TABLE enrollment_events DROP CONSTRAINT ck_enrollment_event_type;
ALTER TABLE enrollment_events ADD CONSTRAINT ck_enrollment_event_type
    CHECK (event_type IN ('ENROLLED', 'WITHDRAWN', 'RE_ENROLLED', 'RESTORED', 'FROZEN', 'UNFROZEN', 'TRANSFERRED',
                          'COMPLETED', 'NOT_COMPLETED'));
