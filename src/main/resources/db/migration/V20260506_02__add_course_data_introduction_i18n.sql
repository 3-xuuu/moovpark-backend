-- Them cot luu i18n map cho CourseData.introduction.
-- WHY: Introduction la marketing copy hien thi tren landing premium (CoursesWithMoovPark).
--   Truoc kia chi luu source raw → visitor doi lang nhung text van giu nguyen tieng VN.
ALTER TABLE course_datas
    ADD introduction_i18n NVARCHAR(MAX) NULL;
