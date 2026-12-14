-- Talent: bộ lọc việc làm kiểu JobsGo (TALENT_PLAN Phase 4, P0-6).
-- Cột lọc mới cho job_posts + danh mục ngành/môn (admin sửa được) + phường/xã + nội dung landing SEO.

ALTER TABLE job_posts
    ADD COLUMN job_level         VARCHAR(30),
    ADD COLUMN experience_req    VARCHAR(20),
    ADD COLUMN education_req     VARCHAR(20),
    ADD COLUMN certificate_codes TEXT[]       NOT NULL DEFAULT '{}',
    ADD COLUMN work_mode         VARCHAR(10)  NOT NULL DEFAULT 'ONSITE',
    ADD COLUMN salary_negotiable BOOLEAN      NOT NULL DEFAULT FALSE,
    ADD COLUMN province_code     VARCHAR(40),
    ADD COLUMN ward_code         VARCHAR(40),
    ADD COLUMN field_codes       TEXT[]       NOT NULL DEFAULT '{}',
    ADD COLUMN search_text       TEXT;

-- Backfill phần suy ra được bằng SQL. province_code, job_level, search_text do TalentJobBackfillRunner (cần bỏ dấu + alias tỉnh).
UPDATE job_posts SET work_mode = 'ONLINE' WHERE is_online;
UPDATE job_posts SET salary_negotiable = TRUE WHERE salary_min IS NULL AND salary_max IS NULL;
UPDATE job_posts SET experience_req = CASE
        WHEN min_years_exp IS NULL OR min_years_exp <= 0 THEN 'NONE'
        WHEN min_years_exp < 3 THEN 'Y1_3'
        WHEN min_years_exp < 5 THEN 'Y3_5'
        ELSE 'OVER_5' END;
UPDATE job_posts SET field_codes = ARRAY(
        SELECT s FROM unnest(string_to_array(subjects, ',')) AS s WHERE s <> '' AND s NOT LIKE 'OTHER:%')
    WHERE subjects IS NOT NULL AND subjects <> '';

CREATE INDEX ix_job_posts_field_codes ON job_posts USING GIN (field_codes);
CREATE INDEX ix_job_posts_cert_codes  ON job_posts USING GIN (certificate_codes);
CREATE INDEX ix_job_posts_geo         ON job_posts (province_code, ward_code);
CREATE INDEX ix_job_posts_emp_type    ON job_posts (employment_type);
CREATE INDEX ix_job_posts_level       ON job_posts (job_level);
CREATE INDEX ix_job_posts_exp         ON job_posts (experience_req);
CREATE INDEX ix_job_posts_edu         ON job_posts (education_req);
CREATE INDEX ix_job_posts_work_mode   ON job_posts (work_mode);
CREATE INDEX ix_job_posts_salary      ON job_posts (salary_unit, salary_min, salary_max);
CREATE INDEX ix_job_posts_published   ON job_posts (published_at DESC) WHERE status = 'PUBLISHED';

-- Danh mục ngành/môn. code giữ trùng mã TutorSubject (gia sư, lớp phụ huynh dùng chung) + mã mới.
CREATE TABLE talent_fields (
    code       VARCHAR(40)  PRIMARY KEY,
    slug       VARCHAR(60)  NOT NULL UNIQUE,
    group_code VARCHAR(30)  NOT NULL,
    name_i18n  TEXT         NOT NULL,
    sort_order INTEGER      NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE
);
INSERT INTO talent_fields (code, slug, group_code, name_i18n, sort_order) VALUES
('MATH','toan','ACADEMIC','{"vi":"Toán","en":"Math"}',0),
('LITERATURE','ngu-van','ACADEMIC','{"vi":"Ngữ văn","en":"Literature"}',10),
('PHYSICS','vat-ly','ACADEMIC','{"vi":"Vật lý","en":"Physics"}',20),
('CHEMISTRY','hoa-hoc','ACADEMIC','{"vi":"Hóa học","en":"Chemistry"}',30),
('BIOLOGY','sinh-hoc','ACADEMIC','{"vi":"Sinh học","en":"Biology"}',40),
('HISTORY','lich-su','ACADEMIC','{"vi":"Lịch sử","en":"History"}',50),
('GEOGRAPHY','dia-ly','ACADEMIC','{"vi":"Địa lý","en":"Geography"}',60),
('ENGLISH','tieng-anh','LANGUAGE','{"vi":"Tiếng Anh","en":"English"}',70),
('IELTS','ielts','LANGUAGE','{"vi":"IELTS","en":"IELTS"}',80),
('TOEIC','toeic','LANGUAGE','{"vi":"TOEIC","en":"TOEIC"}',90),
('SAT','sat','LANGUAGE','{"vi":"SAT","en":"SAT"}',100),
('CHINESE','tieng-trung','LANGUAGE','{"vi":"Tiếng Trung","en":"Chinese"}',110),
('JAPANESE','tieng-nhat','LANGUAGE','{"vi":"Tiếng Nhật","en":"Japanese"}',120),
('KOREAN','tieng-han','LANGUAGE','{"vi":"Tiếng Hàn","en":"Korean"}',130),
('FRENCH','tieng-phap','LANGUAGE','{"vi":"Tiếng Pháp","en":"French"}',140),
('INFORMATICS','tin-hoc','STEM','{"vi":"Tin học","en":"Informatics"}',150),
('CODING','coding-stem','STEM','{"vi":"Coding / STEM","en":"Coding / STEM"}',160),
('MUSIC','am-nhac','ARTS','{"vi":"Âm nhạc","en":"Music"}',170),
('ART','mi-thuat','ARTS','{"vi":"Mỹ thuật","en":"Art"}',180),
('TALENT_ARTS','nang-khieu','ARTS','{"vi":"Năng khiếu (vẽ, nhạc, múa)","en":"Performing and visual arts"}',190),
('SOFT_SKILLS','ky-nang-mem','SKILLS','{"vi":"Kỹ năng mềm","en":"Soft skills"}',200),
('LIFE_SKILLS','ky-nang-song','SKILLS','{"vi":"Kỹ năng sống","en":"Life skills"}',210),
('PRESCHOOL','mam-non','EARLY_YEARS','{"vi":"Mầm non","en":"Preschool"}',220),
('ADMISSIONS','tu-van-tuyen-sinh','OPERATIONS','{"vi":"Tư vấn tuyển sinh","en":"Admissions advising"}',230),
('CENTER_OPERATIONS','van-hanh-trung-tam','OPERATIONS','{"vi":"Vận hành trung tâm","en":"Center operations"}',240);

-- Slug tỉnh cho URL landing: /viec-lam-tai-{slug}. Mã ổn định đã là dạng không dấu nối gạch nên slug = lower(code).
ALTER TABLE crm_subdivisions ADD COLUMN slug VARCHAR(60);
UPDATE crm_subdivisions SET slug = lower(code);
CREATE UNIQUE INDEX uq_crm_subdivisions_slug ON crm_subdivisions (country, slug);

-- Phường/xã theo 34 tỉnh mới. Dữ liệu nạp từ db/data/geo_wards.csv (GeoWardLoader) khi có file.
CREATE TABLE geo_wards (
    code          VARCHAR(40)  PRIMARY KEY,
    province_code VARCHAR(40)  NOT NULL,
    name          VARCHAR(120) NOT NULL,
    slug          VARCHAR(80)  NOT NULL,
    aliases       TEXT[]       NOT NULL DEFAULT '{}',
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (province_code, slug)
);

-- Nội dung landing SEO ghi đè template mặc định (title/H1/meta/intro theo ngôn ngữ, JSON {"vi":"..","en":".."}).
CREATE TABLE talent_seo_landings (
    path       VARCHAR(200) PRIMARY KEY,
    title_i18n TEXT,
    h1_i18n    TEXT,
    meta_i18n  TEXT,
    intro_i18n TEXT,
    noindex    BOOLEAN   NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
