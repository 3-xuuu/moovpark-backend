-- V65 — Đề nghị tái tục (docs/VONG_DOI_HOC_VIEN_PLAN.md L5, §4.6).
--
-- Trung tâm đề nghị một học viên học tiếp ở lớp khác (khoá tiếp theo, học lại, bổ trợ). Đề nghị còn hiệu lực GIỮ MỘT CHỖ của lớp
-- đích tới priority_hold_until (SeatWaitlistService.seatsTaken tính cả đề nghị này) nên người đăng ký chung không chiếm mất.
-- Phụ huynh nhận → tạo đơn đăng ký thường (kèm điều khoản) và duyệt luôn; từ chối / quá hạn → nhả chỗ, mời hàng chờ.
-- status: OFFERED | ACCEPTED | DECLINED | EXPIRED | WITHDRAWN.
CREATE TABLE renewal_offers (
    id                      SERIAL PRIMARY KEY,
    root_tenant_id          INTEGER      NOT NULL REFERENCES partners(id),
    student_id              INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    from_class_id           INTEGER      NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    to_class_id             INTEGER      NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
    status                  VARCHAR(12)  NOT NULL DEFAULT 'OFFERED',
    created_by_user_id      INTEGER,
    offered_at              TIMESTAMP    NOT NULL DEFAULT NOW(),
    priority_hold_until     TIMESTAMP    NOT NULL,
    responded_at            TIMESTAMP,
    registration_request_id INTEGER,
    note                    VARCHAR(500),
    decline_reason          VARCHAR(500),
    CONSTRAINT ck_renewal_offers_status CHECK (status IN ('OFFERED', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN'))
);
-- Một đề nghị còn sống cho mỗi (học viên, lớp đích).
CREATE UNIQUE INDEX uq_renewal_offers_live ON renewal_offers(student_id, to_class_id) WHERE status = 'OFFERED';
CREATE INDEX idx_renewal_offers_to_class_live ON renewal_offers(to_class_id) WHERE status = 'OFFERED';
CREATE INDEX idx_renewal_offers_root ON renewal_offers(root_tenant_id, status);
