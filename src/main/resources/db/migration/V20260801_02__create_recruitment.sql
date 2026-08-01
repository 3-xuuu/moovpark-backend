-- ============================================================================
-- Recruitment module — talent.moovpark.com.
--
-- WHY 3 bang moi (khong tai dung teacher_requests): teacher_requests.teacher_id
--   la int NOT NULL, chi mang duoc ung vien DA la Teacher trong he thong. Luong
--   moi can:
--     1. Ung vien co the la STAFF (le tan/hoc vu/sale/ke toan/quet cong), khong
--        chi Teacher.
--     2. Ung vien ung tuyen vao 1 TIN CU THE (job_posts), khong phai "gui ho so
--        chung cho 1 partner" nhu teacher_requests.
--   -> Tach rieng, KHONG dung teacher_requests cho luong nay. Luong cu (center
--      moi GV co san trong pool) van giu nguyen, khong doi.
--
-- WHY talent_profiles KHONG gan User/Auth: ung vien chua can tai khoan de
--   apply — identity nhe, khoa boi email UNIQUE (mirror dedupe phu huynh theo
--   email o Student Excel Import). Login that cho ung vien la subsystem rieng,
--   CHUA lam o lan nay. converted_user_id duoc set luc Hire (xem
--   JobApplicationServiceImpl.hire) de lan hire sau tai dung cung 1 User.
--
-- WHY requirements/benefits la TEXT (khong bang con): moi dong = 1 y, service
--   parse split("\n"). Don gian hoa, du dung cho hien thi bullet list.
-- ============================================================================

CREATE TABLE job_posts (
    id SERIAL PRIMARY KEY,
    partner_id INT NOT NULL,
    role_kind VARCHAR(20) NOT NULL,      -- TEACHER | RECEPTION | ACADEMIC | SALES | ACCOUNTANT | GATE_SCANNER
    title VARCHAR(200) NOT NULL,
    slug VARCHAR(220) NOT NULL UNIQUE,
    employment_type VARCHAR(20) NOT NULL, -- FULL_TIME | PART_TIME
    salary_min INT,
    salary_max INT,
    salary_currency VARCHAR(10),
    country VARCHAR(2) NOT NULL,
    province VARCHAR(120),
    description TEXT,
    requirements TEXT,
    benefits TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT', -- DRAFT | PUBLISHED | CLOSED
    published_at TIMESTAMP,
    expires_at TIMESTAMP,
    view_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);
CREATE INDEX IX_job_posts_partner ON job_posts(partner_id);
CREATE INDEX IX_job_posts_public_search ON job_posts(status, country, published_at);

CREATE TABLE talent_profiles (
    id SERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(30),
    headline VARCHAR(150),
    years_exp INT,
    bio TEXT,
    skills TEXT,
    cv_url VARCHAR(500),
    video_url VARCHAR(500),
    country VARCHAR(2),
    province VARCHAR(120),
    open_to_work BOOLEAN NOT NULL DEFAULT true,
    converted_user_id INT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);

CREATE TABLE job_applications (
    id SERIAL PRIMARY KEY,
    job_post_id INT NOT NULL REFERENCES job_posts(id),
    talent_profile_id INT NOT NULL REFERENCES talent_profiles(id),
    stage VARCHAR(20) NOT NULL DEFAULT 'NEW', -- NEW | SCREENING | INTERVIEW | OFFER | HIRED | REJECTED
    note TEXT,
    rating INT,
    responded_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP,
    CONSTRAINT UC_JobApplication_JobPost_TalentProfile UNIQUE (job_post_id, talent_profile_id)
);
CREATE INDEX IX_job_applications_job_post ON job_applications(job_post_id, stage);
CREATE INDEX IX_job_applications_talent_profile ON job_applications(talent_profile_id);

-- Quota "so tin tuyen dung toi da" theo goi — mirror max_programs/max_teachers.
-- Default -1 (unlimited) cho moi goi hien co; SYSTEM_ADMIN tinh chinh sau qua
-- /admin/system/plan-limits (allow_recruitment da gate feature nay tu Trial,
-- max_job_posts chi la them 1 lop gioi han so luong cho goi tra phi).
ALTER TABLE plan_limits ADD COLUMN max_job_posts INT NOT NULL DEFAULT -1;
