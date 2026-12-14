-- Slug URL landing chuyển sang tiếng Anh (/jobs-{field}-...). Enum (loại hình, hình thức, cấp bậc, kinh nghiệm, học vấn) đã đổi trong code;
-- ở đây đổi slug ngành trong talent_fields. Web 308 các URL tiếng Việt cũ sang slug mới.
UPDATE talent_fields SET slug = CASE code
    WHEN 'MATH' THEN 'math'
    WHEN 'LITERATURE' THEN 'literature'
    WHEN 'PHYSICS' THEN 'physics'
    WHEN 'CHEMISTRY' THEN 'chemistry'
    WHEN 'BIOLOGY' THEN 'biology'
    WHEN 'HISTORY' THEN 'history'
    WHEN 'GEOGRAPHY' THEN 'geography'
    WHEN 'ENGLISH' THEN 'english'
    WHEN 'CHINESE' THEN 'chinese'
    WHEN 'JAPANESE' THEN 'japanese'
    WHEN 'KOREAN' THEN 'korean'
    WHEN 'FRENCH' THEN 'french'
    WHEN 'INFORMATICS' THEN 'informatics'
    WHEN 'MUSIC' THEN 'music'
    WHEN 'ART' THEN 'art'
    WHEN 'TALENT_ARTS' THEN 'talent-arts'
    WHEN 'SOFT_SKILLS' THEN 'soft-skills'
    WHEN 'LIFE_SKILLS' THEN 'life-skills'
    WHEN 'PRESCHOOL' THEN 'preschool'
    WHEN 'ADMISSIONS' THEN 'admissions'
    WHEN 'CENTER_OPERATIONS' THEN 'center-operations'
    ELSE slug
END;

-- Đường dẫn landing admin đã ghi đè: đổi tiền tố và dấu phân cách tỉnh. Token trong đường dẫn nếu là slug cũ thì admin lưu lại.
UPDATE talent_seo_landings
SET path = replace(regexp_replace(path, '^/viec-lam', '/jobs'), '-tai-', '-in-')
WHERE path LIKE '/viec-lam%';
