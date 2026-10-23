-- Talent giai đoạn 3: dữ liệu lớp học trên tin tuyển và hồ sơ gia sư, để lọc
-- theo môn/khối/khoảng cách và chấm điểm khớp.
--
-- Môn, khối, khung giờ lưu dạng mã ngăn cách bằng dấu phẩy (giống talent_profiles.skills).
-- Mã do enum TutorSubject / GradeLevel / TalentScheduleSlots kiểm, FE tự dịch.

ALTER TABLE job_posts
    ADD COLUMN subjects       text,
    ADD COLUMN grade_levels   text,
    ADD COLUMN salary_unit    varchar(10),
    ADD COLUMN latitude       double precision,
    ADD COLUMN longitude      double precision,
    ADD COLUMN is_online      boolean NOT NULL DEFAULT false,
    ADD COLUMN schedule_slots text,
    ADD CONSTRAINT job_posts_salary_unit_check CHECK (salary_unit IN ('SESSION', 'HOUR', 'MONTH')),
    ADD CONSTRAINT job_posts_coordinates_check CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180));

-- Tin cũ: lấy toạ độ trung tâm để lọc khoảng cách không làm biến mất tin cũ.
UPDATE job_posts jp
SET latitude = p.latitude, longitude = p.longitude
FROM partners p
WHERE p.id = jp.partner_id
  AND p.latitude IS NOT NULL AND p.longitude IS NOT NULL;

-- Toạ độ gia sư là dữ liệu cá nhân: server làm tròn còn 2 chữ số thập phân (~1 km)
-- trước khi lưu, và không trả ra API công khai.
ALTER TABLE talent_profiles
    ADD COLUMN subjects         text,
    ADD COLUMN grade_levels     text,
    ADD COLUMN certificates     text,
    ADD COLUMN teach_latitude   double precision,
    ADD COLUMN teach_longitude  double precision,
    ADD COLUMN teach_radius_km  integer,
    ADD COLUMN teach_online     boolean NOT NULL DEFAULT false,
    ADD COLUMN availability     text,
    ADD CONSTRAINT talent_profiles_teach_radius_check CHECK (teach_radius_km BETWEEN 1 AND 100),
    ADD CONSTRAINT talent_profiles_teach_coordinates_check CHECK (
        (teach_latitude IS NULL AND teach_longitude IS NULL)
        OR (teach_latitude BETWEEN -90 AND 90 AND teach_longitude BETWEEN -180 AND 180));
