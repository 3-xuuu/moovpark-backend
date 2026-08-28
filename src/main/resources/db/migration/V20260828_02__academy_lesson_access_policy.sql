-- One Academy course may contain CENTER Pro, CENTER Hyper, COMPLEX and PARTNER tracks.
-- Course ROLE_LOCKED remains the outer gate; these columns gate individual lessons.
ALTER TABLE academy_lessons
    ADD COLUMN IF NOT EXISTS access_policy VARCHAR(40) NOT NULL DEFAULT 'INHERIT_COURSE',
    ADD COLUMN IF NOT EXISTS required_capabilities VARCHAR(500);

COMMENT ON COLUMN academy_lessons.access_policy IS
    'Server-enforced learner track inside a shared course; see AcademyLessonAccessPolicy.';
COMMENT ON COLUMN academy_lessons.required_capabilities IS
    'CSV DelegatedCapability values; every value is required. Empty means no delegation gate.';
