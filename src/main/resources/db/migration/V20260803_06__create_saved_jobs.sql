-- ============================================================================
-- Ung vien luu tin tuyen dung de xem lai (nut "Luu viec" o talent.moovpark.com).
--
-- WHY bang rieng thay vi cot tren job_applications: luu KHAC ung tuyen — ung
--   vien danh dau tin de can nhac, chua nop ho so. Nhet chung se lam ban
--   kanban cua center bang nhung dong khong phai ho so that.
--
-- UNIQUE(talent_profile_id, job_post_id): bam luu 2 lan khong tao 2 dong.
-- ============================================================================

CREATE TABLE saved_jobs (
    id SERIAL PRIMARY KEY,
    talent_profile_id INT NOT NULL REFERENCES talent_profiles(id),
    job_post_id INT NOT NULL REFERENCES job_posts(id),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP,
    CONSTRAINT UC_SavedJob_Profile_JobPost UNIQUE (talent_profile_id, job_post_id)
);
CREATE INDEX IX_saved_jobs_profile ON saved_jobs(talent_profile_id, created_at DESC);
