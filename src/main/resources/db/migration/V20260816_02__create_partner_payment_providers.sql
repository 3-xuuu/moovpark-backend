-- ============================================================================
-- V20260816_02: partner_payment_providers — credential cong thu hoc phi
--   PER-TENANT (moi center tu ket noi vendor rieng: PayOS truoc, SePay/Casso
--   du dia sau). KHAC HAN InvoiceSubscription/PaymentGatewayResolver (VNPAY/
--   Stripe) — do la merchant CUA MOOVPARK cho subscription, khong lien quan.
--
-- WHY 1 dong / partner (UNIQUE partner_id), khong phai N dong?
--   Center chi dung 1 vendor thu hoc phi tai 1 thoi diem — doi vendor la ghi
--   de len cau hinh cu, khong chay song song 2 vendor cho cung 1 luong tien.
--
-- WHY client_id la cot PLAINTEXT rieng, KHONG nam trong credentials_enc?
--   PayOS x-client-id la dinh danh merchant gui qua HEADER THUONG (khong phai
--   bi mat cung muc api-key/checksum-key — tuong tu OAuth client_id hay
--   Stripe publishable key). Tach rieng de: (1) admin XEM LAI duoc client_id
--   da luu de doi chieu, khong can giai ma; (2) credentials_enc chi chua phan
--   THAT SU nhay cam (api-key + checksum-key).
--
-- WHY credentials_enc la 1 cot TEXT (JSON ma hoa nguyen khoi) thay vi tach
--   tung cot api_key/checksum_key rieng?
--   Moi vendor credential shape khac nhau (PayOS: 2 field con lai; SePay du
--   kien chi 1 api-key + 1 webhook-secret). Cot rong voi nhieu field nullable
--   theo tung vendor se rac hon — JSON blob linh hoat, ma hoa CA KHOI bang
--   TokenCipher (AES-GCM co san, dung chung voi Meta Page token, xem
--   utils/TokenCipher.java) don gian hon ma hoa tung field rieng le.
--
-- WHY khong CHECK constraint whitelist gia tri provider?
--   Se mo rong (SEPAY, CASSO) — CHECK constraint phai ALTER moi lan them
--   vendor moi. Validate whitelist o tang Java (enum TuitionPaymentProvider)
--   du an toan vi day la entrypoint ghi duy nhat.
-- ============================================================================

CREATE TABLE IF NOT EXISTS partner_payment_providers (
    id              SERIAL PRIMARY KEY,
    partner_id      INTEGER NOT NULL UNIQUE REFERENCES partners(id),
    provider        VARCHAR(20) NOT NULL,
    client_id       VARCHAR(255),
    credentials_enc TEXT NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP
);
