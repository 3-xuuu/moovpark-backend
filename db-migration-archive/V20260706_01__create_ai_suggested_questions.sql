-- Câu hỏi gợi ý per-tenant cho Moov AI (center/complex tự thiết lập, tối đa 5).
-- Mirror cấu trúc faqs: source `question` + `question_i18n` cache cho auto-translate.
-- PostgreSQL syntax.
CREATE TABLE IF NOT EXISTS ai_suggested_questions (
    id             SERIAL PRIMARY KEY,
    partner_id     INTEGER      NOT NULL,
    question       VARCHAR(500) NOT NULL,
    question_i18n  TEXT,
    display_order  INTEGER      DEFAULT 0,
    is_active      BOOLEAN      DEFAULT TRUE,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ai_suggested_questions_partner
    ON ai_suggested_questions (partner_id, is_active);
