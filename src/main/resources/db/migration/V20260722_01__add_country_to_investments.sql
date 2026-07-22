-- Quốc gia nhà đầu tư — thu lúc đăng ký, nuôi (1) auto-gán sales theo lãnh thổ,
-- (2) i18n mail đầu tư sau này. Nullable: hồ sơ cũ trước migration không có giá trị.
ALTER TABLE investments ADD COLUMN country VARCHAR(2);
