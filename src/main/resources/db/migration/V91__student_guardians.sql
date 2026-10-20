-- V91 — Người giám hộ của học viên (audit BUSINESS_AUDIT_2026-10-19.md A9-02/Q25, C5).
--
-- Trước đây mỗi học viên chỉ có một phụ huynh (students.parent_id) và mọi kiểm quyền so đúng id đó: bố và mẹ phải dùng chung một tài
-- khoản, ông bà đưa đón không xem được lịch, bố mẹ ly thân không giới hạn được quyền của một bên. students.parent_id giữ nguyên làm người
-- giám hộ CHÍNH (đủ quyền); bảng này là các người giám hộ PHỤ có tài khoản phụ huynh riêng. Mặc định xem + nhận thông báo (Q25); đóng
-- tiền và đón do người chính hoặc nhân viên cấp. restricted = hạn chế pháp lý: không xem, không nhận tin, không đón.
CREATE TABLE student_guardians (
    id                 SERIAL PRIMARY KEY,
    student_id         INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    parent_id          INTEGER      NOT NULL REFERENCES parents(id) ON DELETE CASCADE,
    relationship       VARCHAR(40)  NOT NULL,
    can_view           BOOLEAN      NOT NULL DEFAULT TRUE,
    can_receive_notices BOOLEAN     NOT NULL DEFAULT TRUE,
    can_pay            BOOLEAN      NOT NULL DEFAULT FALSE,
    can_pickup         BOOLEAN      NOT NULL DEFAULT FALSE,
    restricted         BOOLEAN      NOT NULL DEFAULT FALSE,
    restriction_note   VARCHAR(500),
    created_by_user_id INTEGER,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP,
    CONSTRAINT uq_student_guardians UNIQUE (student_id, parent_id)
);
CREATE INDEX idx_student_guardians_parent ON student_guardians(parent_id);
