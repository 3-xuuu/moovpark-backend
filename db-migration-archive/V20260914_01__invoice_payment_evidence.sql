-- ============================================================================
-- V20260914_01: Chứng cứ thanh toán thống nhất trên invoices + người gửi trên
--   manual_payment_proofs (docs/COLLECTION_HUB_PLAN.md đợt A).
--
-- WHY thêm cột vào invoices thay vì bảng payment_transactions mới?
--   invoices đã là bản ghi "giao dịch đã thu" cho cả 4 nguồn (registration /
--   moovpass top-up / guest order / event) với provider, reference, bank
--   snapshot, ảnh chứng từ. Thiếu đúng 3 nhóm: phương thức, ai xác nhận, ai
--   chuyển. Thêm cột = 6 write-site hiện có tự đủ; bảng mới = dual-write + drift.
--
-- payment_method: BANK_TRANSFER | CASH | PAYOS | VNPAY | STRIPE. Online trùng
--   payment_provider — giữ cả 2 cột, provider là contract cũ của luồng webhook.
-- confirmed_by: users.id của staff bấm xác nhận. NULL = webhook tự động.
-- sender_*: người thực chuyển tiền — PH tự khai (proof) hoặc staff gõ từ sao kê.
--   KHÔNG mã hoá: parents.full_name vốn plaintext, last4 là partial.
-- ============================================================================

ALTER TABLE invoices
    ADD COLUMN IF NOT EXISTS payment_method        VARCHAR(20),
    ADD COLUMN IF NOT EXISTS confirmed_by          INTEGER,
    ADD COLUMN IF NOT EXISTS sender_name           VARCHAR(255),
    ADD COLUMN IF NOT EXISTS sender_bank           VARCHAR(100),
    ADD COLUMN IF NOT EXISTS sender_account_last4  VARCHAR(4),
    ADD COLUMN IF NOT EXISTS transferred_at        TIMESTAMP,
    ADD COLUMN IF NOT EXISTS transfer_ref          VARCHAR(100);

ALTER TABLE manual_payment_proofs
    ADD COLUMN IF NOT EXISTS sender_name           VARCHAR(255),
    ADD COLUMN IF NOT EXISTS sender_bank           VARCHAR(100),
    ADD COLUMN IF NOT EXISTS sender_account_last4  VARCHAR(4),
    ADD COLUMN IF NOT EXISTS transferred_at        TIMESTAMP,
    ADD COLUMN IF NOT EXISTS transfer_ref          VARCHAR(100);

-- Backfill payment_method cho dữ liệu cũ theo chứng cứ đã có. Dòng không có
-- chứng cứ nào (guest order / event xác nhận tay trước đợt này) để NULL — không
-- đoán, UI hiện "không rõ".
UPDATE invoices
SET payment_method = UPPER(payment_provider)
WHERE payment_method IS NULL
  AND payment_provider IS NOT NULL
  AND UPPER(payment_provider) IN ('PAYOS', 'VNPAY', 'STRIPE');

UPDATE invoices
SET payment_method = 'BANK_TRANSFER'
WHERE payment_method IS NULL
  AND (bank_info_snapshot IS NOT NULL OR payment_proof_url IS NOT NULL);

-- Proof đã duyệt trước đợt này: chép reviewed_by sang invoice tương ứng không
-- làm được an toàn (proof không giữ invoice_id) — chấp nhận NULL cho lịch sử.

CREATE INDEX IF NOT EXISTS idx_invoices_transfer_ref ON invoices (transfer_ref);
