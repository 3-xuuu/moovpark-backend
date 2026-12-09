-- 21 video mới quay ngày 2026-12-09. File nằm trên bucket public.
-- Chạy sau seed; script chỉ set video_url, không đổi lesson type/nội dung.
BEGIN;

CREATE TEMP TABLE _academy_v2_videos (slug TEXT PRIMARY KEY) ON COMMIT DROP;
INSERT INTO _academy_v2_videos (slug) VALUES
    ('root-overview-and-early-warning'),
    ('root-academic-operations'),
    ('root-revenue-settlements-permissions'),
    ('root-points-and-pos'),
    ('root-events-scan-trials'),
    ('root-billing-addons-and-governance'),
    ('partner-frontdesk-moovpass-points-trials'),
    ('partner-notifications-settings-translation'),
    ('parent-wallet-points-growth'),
    ('parent-privacy-data-deletion'),
    ('teacher-wallet-points-coaching'),
    ('teacher-settings-privacy-security'),
    ('reception-points-trials-catalog'),
    ('academic-teacher-assignments-holidays'),
    ('academic-trials-churn-renewals'),
    ('sales-lookups-classes-and-tuition'),
    ('sales-payslip-and-boundaries'),
    ('accountant-revenue-settlements'),
    ('accountant-points-and-permissions'),
    ('cashier-pos-daily-flow'),
    ('cashier-shift-and-security');

UPDATE academy_lessons lesson
SET video_url = 'https://storage.googleapis.com/moovpark-media/web/academy-videos/' || lesson.slug || '.mp4',
    lesson_type = 'VIDEO',
    updated_at = CURRENT_TIMESTAMP
FROM _academy_v2_videos video
WHERE lesson.slug = video.slug;

COMMIT;
