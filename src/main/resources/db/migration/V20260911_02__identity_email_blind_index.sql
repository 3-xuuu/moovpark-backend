-- Blind index cho users.username / users.email / parents.email / teachers.email
-- de ma hoa 4 cot nay (AES-GCM random IV) ma login + findByEmail + dedupe import
-- van exact-match duoc. Xem IdentityBlindIndex.java.
--   *_hash = HMAC-SHA256(trim + lowercase)
-- Khong backfill o day (can khoa HMAC) -> PiiIndexBackfill chay luc boot.
-- Khong dat UNIQUE tren cot hash: hash lowercase co the trung o 2 tai khoan cu
-- chi khac hoa/thuong -> backfill vo boot prod. UNIQUE cu tren users.username/
-- users.email gio vo hieu (ciphertext random luon khac nhau); dedupe dua vao
-- existsBy* o tang service nhu truoc. Them UNIQUE sau khi da backfill + ra soat.
ALTER TABLE users    ADD COLUMN IF NOT EXISTS username_hash VARCHAR(64);
ALTER TABLE users    ADD COLUMN IF NOT EXISTS email_hash    VARCHAR(64);
ALTER TABLE parents  ADD COLUMN IF NOT EXISTS email_hash    VARCHAR(64);
ALTER TABLE teachers ADD COLUMN IF NOT EXISTS email_hash    VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_users_username_hash  ON users    (username_hash);
CREATE INDEX IF NOT EXISTS idx_users_email_hash     ON users    (email_hash);
CREATE INDEX IF NOT EXISTS idx_parents_email_hash   ON parents  (email_hash);
CREATE INDEX IF NOT EXISTS idx_teachers_email_hash  ON teachers (email_hash);
