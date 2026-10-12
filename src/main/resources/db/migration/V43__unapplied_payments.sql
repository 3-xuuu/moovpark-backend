-- V43 — Tiền đã vào cổng nhưng hệ thống không áp được vào đơn (docs/VONG_DOI_HOC_VIEN_PLAN.md, Đợt 0 / B3).
--
-- Trước đây khi webhook báo "đã trả" mà nguồn không còn chờ tiền (đơn đã xác nhận tay, đơn đã huỷ, sai số
-- tiền...) thì chỉ ghi một dòng log: tiền nằm ở cổng, không có hoá đơn, không ai biết. Bảng này giữ lại từng
-- khoản đó để kế toán xử lý (áp tay, hoặc ghi nhận đã hoàn ngoài hệ thống).
--
-- Không có FK tới tuition_payment_intents để giữ được dòng cả khi intent bị dọn dẹp sau này.
CREATE TABLE unapplied_payments (
    id                  SERIAL PRIMARY KEY,
    partner_id          INTEGER NOT NULL REFERENCES partners(id) ON DELETE CASCADE,
    intent_id           BIGINT NOT NULL,
    source_type         VARCHAR(30) NOT NULL,
    source_ref_id       INTEGER NOT NULL,
    provider_tag        VARCHAR(20) NOT NULL,
    transaction_id      VARCHAR(255),
    paid_amount_vendor  BIGINT NOT NULL,
    expected_amount     NUMERIC(18, 2),
    currency_code       VARCHAR(3),
    reason              VARCHAR(30) NOT NULL,
    status              VARCHAR(12) NOT NULL DEFAULT 'OPEN',
    resolution          VARCHAR(30),
    resolution_note     TEXT,
    resolved_by         INTEGER,
    resolved_at         TIMESTAMP,
    created_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_unapplied_payment_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT ck_unapplied_payment_reason CHECK (reason IN ('INTENT_CANCELLED', 'NOT_APPLIED')),
    CONSTRAINT ck_unapplied_payment_resolution CHECK (
        resolution IS NULL OR resolution IN ('HANDLED_MANUALLY', 'REFUNDED_OUTSIDE')),
    CONSTRAINT ck_unapplied_payment_resolved CHECK (
        status <> 'RESOLVED' OR (resolution IS NOT NULL AND resolved_at IS NOT NULL AND resolution_note IS NOT NULL))
);

-- Webhook được vendor gửi lại nhiều lần: một (intent, mã giao dịch) chỉ ghi một dòng.
-- COALESCE vì transaction_id có thể NULL và Postgres coi NULL là khác nhau trong unique.
CREATE UNIQUE INDEX uq_unapplied_payment_intent_txn
    ON unapplied_payments (intent_id, COALESCE(transaction_id, ''));

CREATE INDEX idx_unapplied_payment_partner_status ON unapplied_payments (partner_id, status, created_at DESC);
