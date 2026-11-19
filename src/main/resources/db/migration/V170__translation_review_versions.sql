-- TC-F-10: keep a decision trail for each translation review instead of overwriting
-- the previous draft on approve/reject.
CREATE TABLE IF NOT EXISTS translation_review_versions (
    id serial PRIMARY KEY,
    review_id integer NOT NULL REFERENCES translation_reviews(id) ON DELETE CASCADE,
    status varchar(20) NOT NULL,
    i18n text,
    rejection_reason text,
    reviewed_by integer,
    created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_translation_review_versions_review
    ON translation_review_versions (review_id, created_at DESC);
