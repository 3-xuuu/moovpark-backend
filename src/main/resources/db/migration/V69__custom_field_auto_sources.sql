-- H3: trường học bạ có thể lấy giá trị hệ thống thay vì bắt giáo viên nhập tay.
ALTER TABLE custom_field_defs ADD COLUMN source VARCHAR(40);
ALTER TABLE custom_field_defs ADD CONSTRAINT ck_custom_field_defs_source CHECK (source IS NULL OR source IN (
    'student.full_name', 'student.date_of_birth',
    'attendance.present_pct', 'attendance.present_count', 'attendance.absent_count',
    'attendance.excused_count', 'attendance.sessions_count'
));
