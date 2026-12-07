-- Legacy rows có email_confirmed = NULL làm Hibernate không set được vào field primitive
-- (public tenant API 500). Chuẩn hoá dữ liệu + default cho insert về sau.
UPDATE users SET email_confirmed = false WHERE email_confirmed IS NULL;
ALTER TABLE users ALTER COLUMN email_confirmed SET DEFAULT false;
ALTER TABLE users ALTER COLUMN email_confirmed SET NOT NULL;
