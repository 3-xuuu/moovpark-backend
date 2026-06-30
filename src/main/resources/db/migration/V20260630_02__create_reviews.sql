-- Phụ huynh đánh giá (sao 1-5 + nhận xét) cho SESSION / CLASS / TEACHER.
CREATE TABLE IF NOT EXISTS reviews (
    id          SERIAL PRIMARY KEY,
    partner_id  INTEGER NOT NULL,
    parent_id   INTEGER NOT NULL,
    student_id  INTEGER NOT NULL,
    target_type VARCHAR(16) NOT NULL,
    target_id   INTEGER NOT NULL,
    rating      INTEGER NOT NULL,
    comment     TEXT,
    created_at  TIMESTAMP,
    updated_at  TIMESTAMP,
    CONSTRAINT uq_review_parent_student_target UNIQUE (parent_id, student_id, target_type, target_id),
    CONSTRAINT ck_review_rating CHECK (rating BETWEEN 1 AND 5)
);

-- List + aggregate theo target (teacher/admin xem review của 1 target).
CREATE INDEX IF NOT EXISTS idx_reviews_target ON reviews (target_type, target_id);
-- Scope admin/center theo root tenant.
CREATE INDEX IF NOT EXISTS idx_reviews_partner ON reviews (partner_id);
