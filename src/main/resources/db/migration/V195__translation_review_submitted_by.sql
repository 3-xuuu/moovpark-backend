-- TC-F-10: a rejected translation must tell whoever submitted it, not only the tenant owner.
-- Nullable on purpose: rows created before this migration have no known submitter and notify the owner only.
ALTER TABLE translation_reviews ADD COLUMN IF NOT EXISTS submitted_by_user_id INTEGER;
