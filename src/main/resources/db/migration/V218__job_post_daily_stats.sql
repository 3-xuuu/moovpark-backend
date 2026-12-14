-- Talent: lượt hiển thị / lượt bấm theo ngày cho từng tin (docs/TALENT_HOT_JOBS_REVIEW.md P1-6, B7).
-- Client gửi beacon ẩn danh, server chỉ cộng dồn theo ngày, không lưu IP hay định danh người xem.
CREATE TABLE job_post_daily_stats (
    job_post_id INTEGER NOT NULL REFERENCES job_posts (id) ON DELETE CASCADE,
    day         DATE    NOT NULL,
    impressions INTEGER NOT NULL DEFAULT 0,
    clicks      INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (job_post_id, day)
);
CREATE INDEX ix_job_post_daily_stats_day ON job_post_daily_stats (day);
