-- Talent: "Làm mới tin" (docs/TALENT_HOT_JOBS_REVIEW.md P1-5). Tin tự nhiên xếp theo bumped_at (mặc định = published_at):
-- trả Credits để kéo tin lên đầu, tối đa 1 lần mỗi ngày.
ALTER TABLE job_posts ADD COLUMN bumped_at TIMESTAMP;
UPDATE job_posts SET bumped_at = published_at WHERE published_at IS NOT NULL;
CREATE INDEX idx_job_posts_newest ON job_posts ((COALESCE(bumped_at, published_at)) DESC) WHERE status = 'PUBLISHED';

ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_type;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_type CHECK (
    entry_type IN ('TOPUP', 'FEE', 'FEE_REVERSAL', 'EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'BUMP', 'EXPIRY'));
ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_sign;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_sign CHECK (
    (entry_type IN ('FEE', 'EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'BUMP', 'EXPIRY') AND amount < 0)
    OR (entry_type IN ('TOPUP', 'FEE_REVERSAL') AND amount > 0));
ALTER TABLE talent_wallet_ledger DROP CONSTRAINT IF EXISTS ck_talent_ledger_refs;
ALTER TABLE talent_wallet_ledger ADD CONSTRAINT ck_talent_ledger_refs CHECK (
    (entry_type = 'TOPUP' AND invoice_id IS NOT NULL)
    OR (entry_type IN ('FEE', 'FEE_REVERSAL') AND schedule_id IS NOT NULL AND placement_id IS NOT NULL)
    OR entry_type IN ('EXTRA_POST', 'BOOST', 'UNLOCK_CONTACT', 'HOME_SLOT', 'BUMP', 'EXPIRY'));
