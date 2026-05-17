-- Them cot luu i18n map cho CourseData.introduction.
-- WHY: Introduction la marketing copy hien thi tren landing premium (CoursesWithMoovPark).
--   Truoc kia chi luu source raw → visitor doi lang nhung text van giu nguyen tieng VN.
-- Target DB: PostgreSQL
ALTER TABLE course_datas
    ADD COLUMN IF NOT EXISTS introduction_i18n TEXT NULL;
