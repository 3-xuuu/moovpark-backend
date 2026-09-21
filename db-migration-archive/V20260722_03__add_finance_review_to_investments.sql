-- Duyệt tài chính (accountant) — chốt chặn TRƯỚC bước admin/sales duyệt hồ sơ.
ALTER TABLE investments ADD COLUMN finance_status VARCHAR(16) NOT NULL DEFAULT 'PENDING';
ALTER TABLE investments ADD COLUMN finance_reviewed_by BIGINT;
ALTER TABLE investments ADD COLUMN finance_reviewed_at TIMESTAMP;
ALTER TABLE investments ADD COLUMN finance_review_note TEXT;
