-- TC-F-10: rejecting a translation sets status REJECTED, but the baseline CHECK only allowed
-- PENDING/NEEDS_REVIEW/APPROVED/FAILED (V168 added only rejection_reason), so reject returned 500.
ALTER TABLE translation_reviews DROP CONSTRAINT IF EXISTS translation_reviews_status_check;
ALTER TABLE translation_reviews ADD CONSTRAINT translation_reviews_status_check
    CHECK (status IN ('PENDING','NEEDS_REVIEW','APPROVED','FAILED','REJECTED'));
