-- Người tạo kỳ lương, để chặn tự duyệt kỳ do chính mình tạo khi còn người duyệt khác (TC-E-16).
-- Nullable: kỳ cũ không biết ai tạo thì không áp quy tắc này.
ALTER TABLE payroll_periods ADD COLUMN created_by integer;
