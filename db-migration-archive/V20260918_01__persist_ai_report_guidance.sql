-- Persist the structured guidance returned with an AI report draft.
-- Existing reports remain valid and expose empty arrays at the DTO boundary.
ALTER TABLE reports ADD COLUMN IF NOT EXISTS ai_strengths TEXT;
ALTER TABLE reports ADD COLUMN IF NOT EXISTS ai_improvements TEXT;
ALTER TABLE reports ADD COLUMN IF NOT EXISTS ai_next_steps TEXT;
