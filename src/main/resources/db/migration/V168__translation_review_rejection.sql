-- TC-F-10: reviewers can reject a machine translation with a reason instead of
-- silently approving or leaving it in NEEDS_REVIEW forever.
ALTER TABLE translation_reviews ADD COLUMN IF NOT EXISTS rejection_reason TEXT;
