-- =============================================================================
-- MoovPark Academy — core LMS schema
-- Target DB: PostgreSQL
--
-- Mục tiêu: nâng train.moovpark.com (kho file phẳng) thành academy.moovpark.com
-- (LMS thật): khoá học → chương → bài, ghi danh, tiến độ, chứng chỉ.
--
-- WHY bảng riêng thay vì mở rộng `attachments`?
--   attachments là STORAGE layer (1 row = 1 file). Nó không mô tả được quan hệ
--   khoá→chương→bài, thứ tự hiển thị, hay tiến độ của từng người học. Giữ
--   attachments làm nơi chứa file; academy_* mô tả cấu trúc học tập và trỏ tới
--   attachment qua FK khi bài học là PDF/ảnh.
--
-- WHY KHÔNG dùng CHECK constraint cho level/lesson_type?
--   Gotcha hệ thống: ddl-auto=update KHÔNG tự sửa CHECK cũ. Mỗi lần thêm giá trị
--   enum lại phải viết migration DROP/ADD constraint, rất dễ quên → vỡ runtime.
--   Ràng buộc tập giá trị đặt ở tầng Java enum (@Enumerated(STRING)).
-- =============================================================================

-- ─────────────────────────────── 1. Khoá học ───────────────────────────────
CREATE TABLE IF NOT EXISTS academy_courses (
    id               SERIAL PRIMARY KEY,
    -- Slug toàn cục (không per-tenant) vì khoá của MoovPark dùng chung 1 site.
    slug             VARCHAR(160) NOT NULL UNIQUE,

    title            VARCHAR(255) NOT NULL,
    title_i18n       TEXT,
    summary          TEXT,
    summary_i18n     TEXT,
    description      TEXT,           -- HTML mô tả dài ở trang landing khoá
    description_i18n TEXT,

    cover_image_url  VARCHAR(500),

    -- CSV role: 'CENTER,PARTNER,TEACHER,PARENT,SALES,ACCOUNTANT,RECEPTION'.
    -- WHY CSV thay vì bảng nối: chỉ dùng để LỌC hiển thị, không join nghiệp vụ.
    -- Bảng nối cho quan hệ đọc-nhiều-ghi-hiếm này là over-engineering.
    audience_roles   VARCHAR(255),

    level            VARCHAR(20)  NOT NULL DEFAULT 'BEGINNER',
    source_lang      VARCHAR(8)   NOT NULL DEFAULT 'vi',

    -- NULL = khoá do MoovPark phát hành (global, mọi tenant thấy).
    -- NOT NULL = khoá riêng của 1 tenant (Phase 7 — center tự tạo cho GV của mình).
    partner_id       INTEGER      REFERENCES partners(id) ON DELETE CASCADE,

    is_published     BOOLEAN      NOT NULL DEFAULT false,
    -- Thay thế attachments.mandatory ở Phase 5 (cổng onboarding).
    is_mandatory     BOOLEAN      NOT NULL DEFAULT false,

    -- Denormalize từ SUM(lessons.duration_sec) — tránh N+1 khi render catalog.
    estimated_min    INTEGER      NOT NULL DEFAULT 0,
    lesson_count     INTEGER      NOT NULL DEFAULT 0,

    certificate_template_id INTEGER REFERENCES certificate_templates(id) ON DELETE SET NULL,

    sort_order       INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMP,
    updated_at       TIMESTAMP
);

-- Catalog public luôn lọc theo (is_published, partner_id) → index tổ hợp.
CREATE INDEX IF NOT EXISTS idx_academy_courses_published
    ON academy_courses(is_published, partner_id);

-- ─────────────────────────────── 2. Chương ───────────────────────────────
CREATE TABLE IF NOT EXISTS academy_modules (
    id         SERIAL PRIMARY KEY,
    course_id  INTEGER NOT NULL REFERENCES academy_courses(id) ON DELETE CASCADE,
    title      VARCHAR(255) NOT NULL,
    title_i18n TEXT,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_academy_modules_course
    ON academy_modules(course_id, sort_order);

-- ─────────────────────────────── 3. Bài học ───────────────────────────────
CREATE TABLE IF NOT EXISTS academy_lessons (
    id                SERIAL PRIMARY KEY,
    module_id         INTEGER NOT NULL REFERENCES academy_modules(id) ON DELETE CASCADE,

    -- Unique trong phạm vi chương → route /course/{slug}/lesson/{lessonSlug}.
    slug              VARCHAR(160) NOT NULL,
    title             VARCHAR(255) NOT NULL,
    title_i18n        TEXT,

    -- VIDEO | ARTICLE | PDF | IMAGE | EMBED | QUIZ
    lesson_type       VARCHAR(20)  NOT NULL DEFAULT 'ARTICLE',

    content_html      TEXT,         -- ARTICLE
    content_html_i18n TEXT,
    video_url         VARCHAR(500), -- YouTube unlisted / Vimeo (KHÔNG tự host giai đoạn đầu)
    attachment_id     INTEGER REFERENCES attachments(id) ON DELETE SET NULL, -- PDF/IMAGE

    -- Deep-link "Thực hành ngay" vào chính dashboard MoovPark (vd '/admin/classes').
    -- Đây là thứ phân biệt Academy với 1 thư viện video.
    practice_path     VARCHAR(255),
    practice_label    VARCHAR(160),
    practice_label_i18n TEXT,

    duration_sec      INTEGER NOT NULL DEFAULT 0,
    -- Bài xem thử: mặt public trả full nội dung. Bài khác PHẢI chặn ở server.
    is_free_preview   BOOLEAN NOT NULL DEFAULT false,

    sort_order        INTEGER NOT NULL DEFAULT 0,
    created_at        TIMESTAMP,
    updated_at        TIMESTAMP,

    CONSTRAINT uq_academy_lesson_module_slug UNIQUE (module_id, slug)
);

CREATE INDEX IF NOT EXISTS idx_academy_lessons_module
    ON academy_lessons(module_id, sort_order);

-- ─────────────────────────────── 4. Ghi danh ───────────────────────────────
-- WHY gắn CẢ user_id lẫn partner_id?
--   user_id  = ai đang học (chủ TT / staff / GV / PH cụ thể).
--   partner_id = thuộc trung tâm nào — denorm để báo cáo "trung tâm X đã đào tạo
--   bao nhiêu nhân sự" bằng 1 query, không phải join ngược qua users→staffs.
CREATE TABLE IF NOT EXISTS academy_enrollments (
    id             SERIAL PRIMARY KEY,
    user_id        INTEGER NOT NULL REFERENCES users(id)     ON DELETE CASCADE,
    partner_id     INTEGER          REFERENCES partners(id)  ON DELETE SET NULL,
    course_id      INTEGER NOT NULL REFERENCES academy_courses(id) ON DELETE CASCADE,

    status         VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS', -- IN_PROGRESS | COMPLETED
    progress_pct   INTEGER NOT NULL DEFAULT 0,
    -- Bài đang học dở → nút "Tiếp tục học" trên màn /my.
    last_lesson_id INTEGER REFERENCES academy_lessons(id) ON DELETE SET NULL,

    started_at     TIMESTAMP,
    completed_at   TIMESTAMP,
    created_at     TIMESTAMP,
    updated_at     TIMESTAMP,

    CONSTRAINT uq_academy_enroll_user_course UNIQUE (user_id, course_id)
);

CREATE INDEX IF NOT EXISTS idx_academy_enroll_user
    ON academy_enrollments(user_id);
CREATE INDEX IF NOT EXISTS idx_academy_enroll_partner
    ON academy_enrollments(partner_id, course_id);

-- ─────────────────────────── 5. Tiến độ từng bài ───────────────────────────
CREATE TABLE IF NOT EXISTS academy_lesson_progress (
    id            SERIAL PRIMARY KEY,
    enrollment_id INTEGER NOT NULL REFERENCES academy_enrollments(id) ON DELETE CASCADE,
    lesson_id     INTEGER NOT NULL REFERENCES academy_lessons(id)     ON DELETE CASCADE,
    watched_sec   INTEGER NOT NULL DEFAULT 0,
    completed_at  TIMESTAMP,
    created_at    TIMESTAMP,
    updated_at    TIMESTAMP,

    CONSTRAINT uq_academy_progress UNIQUE (enrollment_id, lesson_id)
);

CREATE INDEX IF NOT EXISTS idx_academy_progress_enroll
    ON academy_lesson_progress(enrollment_id);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS academy_lesson_progress;
-- DROP TABLE IF EXISTS academy_enrollments;
-- DROP TABLE IF EXISTS academy_lessons;
-- DROP TABLE IF EXISTS academy_modules;
-- DROP TABLE IF EXISTS academy_courses;
