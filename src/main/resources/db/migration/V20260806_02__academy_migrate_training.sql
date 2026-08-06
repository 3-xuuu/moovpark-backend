-- =============================================================================
-- MoovPark Academy — migrate tài liệu train.moovpark.com sang cấu trúc khoá học
-- Target DB: PostgreSQL
--
-- Mục tiêu: Academy KHÔNG rỗng vào ngày đầu tiên. Mỗi `category` của tài liệu cũ
-- thành 1 khoá học, mỗi file thành 1 bài; tick "đã đọc" cũ thành tiến độ mới.
--
-- WHY giữ nguyên bảng cũ (attachments.mandatory + training_material_reads)?
--   Cổng onboarding ĐANG CHẶN CENTER trên production qua 2 bảng đó. Phase này chỉ
--   COPY dữ liệu sang; cổng vẫn đọc nguồn cũ cho tới Phase 5. Drop bảng cũ là một
--   migration riêng, chạy sau khi cổng mới ổn định.
--
-- Idempotent: mọi INSERT đều có ON CONFLICT DO NOTHING / NOT EXISTS, chạy lại
-- không nhân bản dữ liệu.
-- =============================================================================

-- ───────────────── 1. Mỗi category tài liệu cũ → 1 khoá học ─────────────────
INSERT INTO academy_courses (slug, title, summary, level, source_lang,
                             is_published, is_mandatory, sort_order,
                             created_at, updated_at)
SELECT DISTINCT
    'tai-lieu-' || COALESCE(NULLIF(a.category, ''), 'other')                   AS slug,
    -- Tên hiển thị tạm; admin đổi lại trong /admin/academy sau khi migrate.
    CASE COALESCE(NULLIF(a.category, ''), 'other')
        WHEN 'getting-started' THEN 'Bắt đầu với MoovPark'
        WHEN 'admin-panel'     THEN 'Trang quản trị'
        WHEN 'moovpass'        THEN 'MoovPass'
        WHEN 'teacher-app'     THEN 'Ứng dụng Giáo viên'
        WHEN 'parent-app'      THEN 'Ứng dụng Phụ huynh'
        ELSE 'Tài liệu khác'
    END                                                                        AS title,
    'Tài liệu đào tạo chuyển từ train.moovpark.com.'                           AS summary,
    'BEGINNER',
    'vi',
    true,   -- publish để admin thấy ngay trong danh sách
    false,  -- CHƯA bật bắt buộc: cổng onboarding vẫn chạy trên dữ liệu cũ tới Phase 5
    0,
    NOW(), NOW()
FROM attachments a
WHERE a.attachable_type = 'TRAINING_MATERIAL'
ON CONFLICT (slug) DO NOTHING;

-- ───────────────── 2. Mỗi khoá vừa tạo → 1 chương "Tài liệu" ─────────────────
INSERT INTO academy_modules (course_id, title, sort_order, created_at, updated_at)
SELECT c.id, 'Tài liệu', 0, NOW(), NOW()
FROM academy_courses c
WHERE c.slug LIKE 'tai-lieu-%'
  AND NOT EXISTS (SELECT 1 FROM academy_modules m WHERE m.course_id = c.id);

-- ───────────────── 3. Mỗi file → 1 bài học trong chương đó ─────────────────
-- lesson_type suy từ MIME: image/* → IMAGE, video/* → VIDEO, còn lại → PDF.
INSERT INTO academy_lessons (module_id, slug, title, lesson_type, video_url,
                             attachment_id, duration_sec, is_free_preview,
                             sort_order, created_at, updated_at)
SELECT
    m.id,
    'tai-lieu-' || a.id,
    COALESCE(NULLIF(a.description, ''), 'Tài liệu #' || a.id),
    CASE
        WHEN a.file_type LIKE 'image/%' THEN 'IMAGE'
        WHEN a.file_type LIKE 'video/%' THEN 'VIDEO'
        ELSE 'PDF'
    END,
    CASE WHEN a.file_type LIKE 'video/%' THEN a.file_url END,
    a.id,
    0,
    false,
    a.id,   -- giữ thứ tự upload cũ
    NOW(), NOW()
FROM attachments a
JOIN academy_courses c
  ON c.slug = 'tai-lieu-' || COALESCE(NULLIF(a.category, ''), 'other')
JOIN academy_modules m
  ON m.course_id = c.id
WHERE a.attachable_type = 'TRAINING_MATERIAL'
ON CONFLICT (module_id, slug) DO NOTHING;

-- ───────────────── 4. Đếm lại lesson_count cho từng khoá ─────────────────
UPDATE academy_courses c
SET lesson_count = sub.cnt
FROM (
    SELECT m.course_id, COUNT(l.id) AS cnt
    FROM academy_modules m
    LEFT JOIN academy_lessons l ON l.module_id = m.id
    GROUP BY m.course_id
) sub
WHERE c.id = sub.course_id;

-- ───────────────── 5. Tick "đã đọc" cũ → ghi danh + tiến độ ─────────────────
-- WHY qua partners.user_id: bảng cũ ghi theo PARTNER (trung tâm), bảng mới ghi
-- theo USER (người học). Chủ trung tâm chính là user đã tick ngày đó.
INSERT INTO academy_enrollments (user_id, partner_id, course_id, status,
                                 progress_pct, started_at, created_at, updated_at)
SELECT DISTINCT
    p.user_id, p.id, m.course_id, 'IN_PROGRESS', 0, r.created_at, NOW(), NOW()
FROM training_material_reads r
JOIN partners p           ON p.id = r.partner_id AND p.user_id IS NOT NULL
JOIN academy_lessons l    ON l.attachment_id = r.attachment_id
JOIN academy_modules m    ON m.id = l.module_id
ON CONFLICT (user_id, course_id) DO NOTHING;

INSERT INTO academy_lesson_progress (enrollment_id, lesson_id, watched_sec,
                                     completed_at, created_at, updated_at)
SELECT e.id, l.id, 0, r.created_at, NOW(), NOW()
FROM training_material_reads r
JOIN partners p            ON p.id = r.partner_id AND p.user_id IS NOT NULL
JOIN academy_lessons l     ON l.attachment_id = r.attachment_id
JOIN academy_modules m     ON m.id = l.module_id
JOIN academy_enrollments e ON e.user_id = p.user_id AND e.course_id = m.course_id
ON CONFLICT (enrollment_id, lesson_id) DO NOTHING;

-- ───────────────── 6. Tính lại % + đóng khoá đã hoàn thành ─────────────────
UPDATE academy_enrollments e
SET progress_pct = LEAST(100, sub.done * 100 / GREATEST(sub.total, 1)),
    status       = CASE WHEN sub.done >= sub.total AND sub.total > 0
                        THEN 'COMPLETED' ELSE 'IN_PROGRESS' END,
    completed_at = CASE WHEN sub.done >= sub.total AND sub.total > 0
                        THEN NOW() ELSE NULL END
FROM (
    SELECT e2.id AS enrollment_id,
           (SELECT COUNT(*) FROM academy_lesson_progress lp
             WHERE lp.enrollment_id = e2.id AND lp.completed_at IS NOT NULL) AS done,
           (SELECT COUNT(*) FROM academy_lessons l3
              JOIN academy_modules m3 ON m3.id = l3.module_id
             WHERE m3.course_id = e2.course_id)                              AS total
    FROM academy_enrollments e2
) sub
WHERE e.id = sub.enrollment_id;

-- ---------------------------------------------------------------------------
-- ROLLBACK (chỉ xoá dữ liệu migrate, không đụng bảng gốc)
-- ---------------------------------------------------------------------------
-- DELETE FROM academy_courses WHERE slug LIKE 'tai-lieu-%';  -- CASCADE xuống module/lesson/enrollment
