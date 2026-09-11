-- Blind index cho parents.phone de ma hoa cot phone (AES-GCM random IV) ma le tan
-- van tra cuu HS theo SDT duoc. Xem PhoneBlindIndex.java.
--   phone_hash = HMAC-SHA256(chu so cua phone) -> khop chinh xac
--   phone_tail = 4 so cuoi plaintext          -> khop duoi so
-- Khong backfill o day (can khoa HMAC, SQL khong co) -> ParentPhoneIndexBackfill
-- chay luc boot, dien row co phone_hash IS NULL va ma hoa luon cot phone.
ALTER TABLE parents ADD COLUMN IF NOT EXISTS phone_hash VARCHAR(64);
ALTER TABLE parents ADD COLUMN IF NOT EXISTS phone_tail VARCHAR(8);

CREATE INDEX IF NOT EXISTS idx_parents_phone_hash ON parents (phone_hash);
CREATE INDEX IF NOT EXISTS idx_parents_phone_tail ON parents (phone_tail);
