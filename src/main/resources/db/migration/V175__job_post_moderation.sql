-- Duyệt tin Talent (docs/TALENT_PLAN.md Phase 1b). job_posts.status là VARCHAR(20) không có CHECK, nên thêm
-- PENDING_REVIEW / REJECTED vào enum Java là đủ; ở đây chỉ thêm cột phục vụ hàng duyệt.

ALTER TABLE job_posts
    -- JSON [{"code":"CONTACT_IN_TEXT","reason":"..."}] do bộ lọc rủi ro ghi lúc gửi duyệt / đăng tin.
    ADD COLUMN risk_flags       TEXT,
    ADD COLUMN rejection_reason TEXT,
    ADD COLUMN reviewed_at      TIMESTAMP,
    -- users.id của admin hệ thống đã duyệt / từ chối.
    ADD COLUMN reviewed_by      INTEGER,
    -- SHA-256 của mô tả đã chuẩn hoá — dò tin đăng lặp nội dung (DUPLICATE_CONTENT).
    ADD COLUMN content_hash     VARCHAR(64);

CREATE INDEX ix_job_posts_content_hash ON job_posts (content_hash) WHERE content_hash IS NOT NULL;
CREATE INDEX ix_job_posts_pending_review ON job_posts (status, updated_at) WHERE status = 'PENDING_REVIEW';
