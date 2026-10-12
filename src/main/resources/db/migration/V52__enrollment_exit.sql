-- V52 — Rút lớp có kết quả tiền rõ ràng (docs/VONG_DOI_HOC_VIEN_PLAN.md §12.6).
--
-- Trước đây rút lớp giữa chừng (cancelConfirmed) đảo TOÀN BỘ doanh thu dù học viên đã học gần hết khoá. Luật mới: mặc định
-- không hoàn tiền; số doanh thu bị đảo đúng bằng số tiền thực trả lại (tín dụng vào ví điểm hoặc hoàn ngoài hệ thống), và
-- buổi còn lại ghi FORFEIT. Bảng này là bản ghi bất biến của mỗi lần rút: số liệu lúc rút, kết quả, người quyết định, lý do.
--
-- exit_type: WITHDRAWN (học viên / nhân viên chủ động rút) | CENTER_CANCELLED (trung tâm huỷ lớp, đợt sau).
-- outcome:   NO_REFUND | WALLET_CREDIT (cộng điểm vào ví phụ huynh) | REFUNDED_OUTSIDE (đã hoàn ngoài hệ thống).
CREATE TABLE enrollment_exits (
    id                       SERIAL PRIMARY KEY,
    partner_id               INTEGER      NOT NULL REFERENCES partners(id),
    student_id               INTEGER      NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    class_id                 INTEGER      NOT NULL REFERENCES classes(id)  ON DELETE CASCADE,
    registration_request_id  INTEGER      REFERENCES registration_requests(id) ON DELETE SET NULL,
    exit_type                VARCHAR(20)  NOT NULL,
    outcome                  VARCHAR(20)  NOT NULL,
    total_sessions           INTEGER      NOT NULL DEFAULT 0,
    used_sessions            INTEGER      NOT NULL DEFAULT 0,
    forfeited_sessions       INTEGER      NOT NULL DEFAULT 0,
    paid_amount              NUMERIC(18,2) NOT NULL DEFAULT 0,
    suggested_amount         NUMERIC(18,2) NOT NULL DEFAULT 0,
    suggested_rule           VARCHAR(24),
    amount_returned          NUMERIC(18,2) NOT NULL DEFAULT 0,
    point_topup_id           INTEGER,
    reason                   VARCHAR(500) NOT NULL,
    external_ref             VARCHAR(200),
    actor_user_id            INTEGER,
    created_at               TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at               TIMESTAMP,
    CONSTRAINT ck_enrollment_exits_type    CHECK (exit_type IN ('WITHDRAWN', 'CENTER_CANCELLED')),
    CONSTRAINT ck_enrollment_exits_outcome CHECK (outcome IN ('NO_REFUND', 'WALLET_CREDIT', 'REFUNDED_OUTSIDE')),
    CONSTRAINT ck_enrollment_exits_amount  CHECK (amount_returned >= 0 AND amount_returned <= paid_amount)
);
CREATE INDEX idx_enrollment_exits_enrollment ON enrollment_exits(student_id, class_id, created_at);
CREATE INDEX idx_enrollment_exits_partner    ON enrollment_exits(partner_id, created_at);

-- Sổ doanh thu: dòng đảo từng phần cho khoản tiền trả lại khi rút lớp.
ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger ADD CONSTRAINT revenue_ledger_source_type_check CHECK (source_type IN (
    'REGISTRATION_FEE', 'MOOVPASS_STANDALONE', 'MOOVPASS_TOPUP', 'REGISTRATION_REVERSAL',
    'GUEST_ORDER', 'EVENT_TICKET', 'EVENT_TICKET_REVERSAL',
    'POINT_REDEMPTION', 'POINT_REDEMPTION_REVERSAL',
    'POINT_TOPUP', 'POINT_TOPUP_VOID', 'POINT_REFUND', 'POINT_SPEND_OFFSET', 'POINT_SPEND_OFFSET_REVERSAL',
    'ENROLLMENT_REFUND'));

-- Tín dụng từ rút lớp được cộng vào ví phụ huynh dưới dạng một lần nạp kênh CREDIT (không có hoá đơn thu tiền: tiền đã
-- thu lúc đóng học phí, chỉ chuyển từ doanh thu học phí sang doanh thu bán điểm ở root).
ALTER TABLE point_topups DROP CONSTRAINT IF EXISTS ck_point_topups_channel;
ALTER TABLE point_topups ADD CONSTRAINT ck_point_topups_channel CHECK (channel IN ('APP', 'COUNTER', 'CREDIT'));
