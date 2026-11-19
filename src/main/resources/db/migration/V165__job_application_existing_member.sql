-- TALENT_PLAN B2: chụp "ứng viên đã là người của trung tâm" lúc ứng tuyển. Trước đây Hire tính lại tại thời điểm Hire, nên
-- trung tâm thấy email ứng viên trên Kanban rồi tạo trước một giáo viên trùng email là được miễn phí Talent.
-- NULL = hồ sơ nộp trước migration này; Hire khi đó tính lại như cũ.
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS existing_member BOOLEAN;
