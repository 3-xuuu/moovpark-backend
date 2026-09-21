-- =============================================================================
-- MoovPark — Migration: Support MoovPass top-up invoices in invoices table
-- Target DB: PostgreSQL
--
-- invoices ban đầu được thiết kế 1:1 với registration_request (học phí).
-- Nay mở rộng để support hóa đơn nạp buổi MoovPass (top-up).
--
-- Chiến lược:
--   • Thả NOT NULL trên registration_request_id → nullable FK.
--   • Thêm moov_pass_key_id FK (nullable) cho top-up invoices.
--   • CHECK constraint đảm bảo luôn có đúng 1 nguồn (XOR).
--     Mỗi invoice thuộc về đăng ký lớp HOẶC top-up MoovPass, không thể cả hai.
--
-- WHY XOR thay vì chỉ "at least one":
--   Tránh trường hợp ambiguous khi query: 1 invoice ko nên gắn cả 2 nguồn.
-- =============================================================================

-- 1. Thả NOT NULL constraint trên registration_request_id
ALTER TABLE invoices ALTER COLUMN registration_request_id DROP NOT NULL;

-- 2. Thêm cột moov_pass_key_id (nullable FK → moov_pass_keys)
ALTER TABLE invoices ADD COLUMN IF NOT EXISTS moov_pass_key_id INT
    REFERENCES moov_pass_keys(id) ON DELETE SET NULL;

-- 3. XOR constraint: đúng 1 trong 2 phải có giá trị
ALTER TABLE invoices ADD CONSTRAINT invoices_source_xor_check
    CHECK (
        (registration_request_id IS NOT NULL AND moov_pass_key_id IS NULL)
        OR
        (registration_request_id IS NULL AND moov_pass_key_id IS NOT NULL)
    );

-- Index hỗ trợ lookup invoice theo moov_pass_key_id (same pattern as reg_req_id index)
CREATE INDEX IF NOT EXISTS idx_invoices_moov_pass_key_id ON invoices(moov_pass_key_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS idx_invoices_moov_pass_key_id;
-- ALTER TABLE invoices DROP CONSTRAINT IF EXISTS invoices_source_xor_check;
-- ALTER TABLE invoices DROP COLUMN IF EXISTS moov_pass_key_id;
-- ALTER TABLE invoices ALTER COLUMN registration_request_id SET NOT NULL;
