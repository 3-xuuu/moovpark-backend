-- Talent: vòng đời hạn tin (docs/TALENT_HOT_JOBS_REVIEW.md D3). Tin hết hạn tự đóng, nhắc trước 3 ngày.
-- Tin đang PUBLISHED mà để trống hạn thì đặt published_at + 60 ngày (tin cũ hơn 60 ngày sẽ bị job đóng ở lần chạy đầu).

ALTER TABLE job_posts ADD COLUMN expiry_reminded_at TIMESTAMP;

UPDATE job_posts
   SET expires_at = date_trunc('day', published_at + INTERVAL '60 days') + INTERVAL '23 hours 59 minutes 59 seconds'
 WHERE status = 'PUBLISHED' AND expires_at IS NULL AND published_at IS NOT NULL;

CREATE INDEX idx_job_posts_published_expires ON job_posts (expires_at) WHERE status = 'PUBLISHED';
