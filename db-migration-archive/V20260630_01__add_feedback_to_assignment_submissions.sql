-- Nhận xét của giáo viên khi chấm bài (kèm grade). Free-text, nullable.
ALTER TABLE assignment_submissions ADD COLUMN IF NOT EXISTS feedback TEXT;
