-- 21 video mới quay ngày 2026-12-09. File nằm trên bucket public.
-- Chạy sau seed; script chỉ set video_url, không đổi lesson type/nội dung.
BEGIN;

CREATE TEMP TABLE _academy_v2_videos (slug TEXT PRIMARY KEY, duration_sec INTEGER NOT NULL) ON COMMIT DROP;
INSERT INTO _academy_v2_videos (slug, duration_sec) VALUES
    ('root-overview-and-early-warning', 65),
    ('root-academic-operations', 76),
    ('root-revenue-settlements-permissions', 72),
    ('root-points-and-pos', 64),
    ('root-events-scan-trials', 71),
    ('root-billing-addons-and-governance', 99),
    ('partner-frontdesk-moovpass-points-trials', 83),
    ('partner-notifications-settings-translation', 65),
    ('parent-wallet-points-growth', 74),
    ('parent-privacy-data-deletion', 73),
    ('teacher-wallet-points-coaching', 81),
    ('teacher-settings-privacy-security', 73),
    ('reception-points-trials-catalog', 74),
    ('academic-teacher-assignments-holidays', 71),
    ('academic-trials-churn-renewals', 78),
    ('sales-lookups-classes-and-tuition', 83),
    ('sales-payslip-and-boundaries', 70),
    ('accountant-revenue-settlements', 71),
    ('accountant-points-and-permissions', 74),
    ('cashier-pos-daily-flow', 62),
    ('cashier-shift-and-security', 62);

UPDATE academy_lessons lesson
SET video_url = 'https://storage.googleapis.com/moovpark-media/web/academy-videos/' || lesson.slug || '.mp4',
    lesson_type = 'VIDEO',
    duration_sec = video.duration_sec,
    updated_at = CURRENT_TIMESTAMP
FROM _academy_v2_videos video
WHERE lesson.slug = video.slug;

COMMIT;
