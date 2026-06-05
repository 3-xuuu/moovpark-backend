-- ============================================================================
-- V20260605_01: Payment IPN / init audit log.
-- Target DB: PostgreSQL
--
-- WHY bang rieng (khong nhet vao invoice_subscriptions)?
--  - VNPAY yeu cau go-live: luu log CHIEU KHOI TAO (INIT) + CHIEU IPN NHAN LAI
--    (IP nguon + data) toi thieu 2 thang de doi soat / giai quyet tranh chap.
--  - 1 don hang co the co N ban ghi (1 INIT + nhieu IPN retry) -> quan he 1-N,
--    khong the gan vao 1 dong invoice.
--  - Append-only: chi INSERT, khong UPDATE/DELETE (tru cleanup job theo tuoi).
--
-- KHONG dung FOREIGN KEY order_id -> invoice_subscriptions vi:
--  - IPN co the toi truoc khi invoice commit (race) hoac orderId rac (attacker
--    probe). Van phai log de dieu tra -> khong rang buoc cung.
-- ============================================================================

CREATE TABLE IF NOT EXISTS payment_ipn_log (
    id              BIGSERIAL     PRIMARY KEY,
    -- INIT = chieu khoi tao (BE -> VNPAY) | IPN_IN = chieu IPN nhan lai (VNPAY -> BE)
    direction       VARCHAR(16)   NOT NULL,
    provider        VARCHAR(16)   NOT NULL DEFAULT 'VNPAY',
    order_id        VARCHAR(50)   NULL,
    -- IP nguon goi IPN (da resolve qua X-Forwarded-For). NULL cho ban ghi INIT.
    source_ip       VARCHAR(64)   NULL,
    -- true neu source_ip nam trong whitelist VNPAY; false = bi chan/nghi van.
    ip_allowed      BOOLEAN       NULL,
    -- Toan bo payload: INIT = payment URL; IPN_IN = query string vnp_* raw.
    raw_data        TEXT          NULL,
    -- RspCode BE tra ve VNPAY (00/01/02/04/97/99). NULL cho INIT.
    response_code   VARCHAR(8)    NULL,
    response_body   VARCHAR(500)  NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT now(),

    CONSTRAINT ck_payment_ipn_log_direction
        CHECK (direction IN ('INIT', 'IPN_IN'))
);

-- Index tra cuu theo don hang (doi soat 1 giao dich).
CREATE INDEX IF NOT EXISTS ix_payment_ipn_log_order
    ON payment_ipn_log(order_id);

-- Index cho cleanup job xoa ban ghi qua tuoi (scan theo created_at).
CREATE INDEX IF NOT EXISTS ix_payment_ipn_log_created
    ON payment_ipn_log(created_at);
