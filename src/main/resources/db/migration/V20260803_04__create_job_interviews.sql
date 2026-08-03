-- ============================================================================
-- Lich phong van cho 1 ho so ung tuyen — talent.moovpark.com.
--
-- WHY bang rieng (khong nhet cot vao job_applications): 1 ho so co the phong
--   van NHIEU vong (so tuyen -> chuyen mon -> chot). Nhet cot thi vong 2 de len
--   vong 1, mat lich su. Mirror meeting_bookings (lich hen investor) — cung mo
--   hinh "dat lich truoc, mo phong sau".
--
-- WHY luu code HybeLive thay vi tao phong ngay luc dat lich: phong HybeLive chi
--   song khi host dang o trong do. Dat lich tu 3 ngay truoc ma tao phong luon
--   thi den gio phong da chet. Code duoc ghi vao luc nguoi phong van bam "Vao
--   phong" (status -> LIVE), giong AdminBookingController#setRoom.
-- ============================================================================

CREATE TABLE job_interviews (
    id SERIAL PRIMARY KEY,
    job_application_id INT NOT NULL REFERENCES job_applications(id),
    scheduled_at TIMESTAMP NOT NULL,
    duration_minutes INT NOT NULL DEFAULT 30,
    note TEXT,
    hybelive_code VARCHAR(64),
    hybelive_deep_link VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED', -- SCHEDULED | LIVE | COMPLETED | CANCELLED
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP
);
CREATE INDEX IX_job_interviews_application ON job_interviews(job_application_id, scheduled_at DESC);
