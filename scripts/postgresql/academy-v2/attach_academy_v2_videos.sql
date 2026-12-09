-- 21 video mới quay ngày 2026-12-09. File nằm trên bucket public.
-- Chạy sau seed; script chỉ set video_url, không đổi lesson type/nội dung.
BEGIN;

CREATE TEMP TABLE _academy_v2_videos (slug TEXT PRIMARY KEY, duration_sec INTEGER NOT NULL) ON COMMIT DROP;
INSERT INTO _academy_v2_videos (slug, duration_sec) VALUES
    ('root-overview-and-early-warning', 58),
    ('root-academic-operations', 62),
    ('root-revenue-settlements-permissions', 61),
    ('root-points-and-pos', 57),
    ('root-events-scan-trials', 58),
    ('root-billing-addons-and-governance', 86),
    ('partner-frontdesk-moovpass-points-trials', 65),
    ('partner-notifications-settings-translation', 55),
    ('parent-wallet-points-growth', 64),
    ('parent-privacy-data-deletion', 63),
    ('teacher-wallet-points-coaching', 69),
    ('teacher-settings-privacy-security', 62),
    ('reception-points-trials-catalog', 60),
    ('academic-teacher-assignments-holidays', 60),
    ('academic-trials-churn-renewals', 71),
    ('sales-lookups-classes-and-tuition', 70),
    ('sales-payslip-and-boundaries', 60),
    ('accountant-revenue-settlements', 61),
    ('accountant-points-and-permissions', 62),
    ('cashier-pos-daily-flow', 48),
    ('cashier-shift-and-security', 52);

UPDATE academy_lessons lesson
SET video_url = 'https://storage.googleapis.com/moovpark-media/web/academy-videos/' || lesson.slug || '.mp4',
    lesson_type = 'VIDEO',
    duration_sec = video.duration_sec,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_v2_videos video
WHERE lesson.slug = video.slug;

COMMIT;
