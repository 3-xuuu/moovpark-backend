-- V66 — Kết quả tái tục do nhân viên ghi (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6, B16).
--
-- Bảng theo dõi tái tục theo lớp: mỗi (học viên, lớp cũ) một dòng nhân viên ghi "sẽ học tiếp / đang cân nhắc / không học tiếp" kèm
-- lý do và người phụ trách gọi lại. Đề nghị giữ chỗ (renewal_offers) đã nhận thì tự coi là "sẽ học tiếp", không cần ghi tay.
-- outcome: CONTINUING | CONSIDERING | NOT_CONTINUING.
CREATE TABLE renewal_outcomes (
    id                 SERIAL PRIMARY KEY,
    root_tenant_id     INTEGER     NOT NULL REFERENCES partners(id),
    student_id         INTEGER     NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    from_class_id      INTEGER     NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    outcome            VARCHAR(16) NOT NULL,
    reason             VARCHAR(500),
    assignee_user_id   INTEGER,
    updated_by_user_id INTEGER,
    updated_at         TIMESTAMP   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_renewal_outcomes UNIQUE (student_id, from_class_id),
    CONSTRAINT ck_renewal_outcomes_outcome CHECK (outcome IN ('CONTINUING', 'CONSIDERING', 'NOT_CONTINUING'))
);
CREATE INDEX idx_renewal_outcomes_class ON renewal_outcomes(from_class_id);
