-- ============================================================================
-- V20260516_02: MoovPass revenue attribution + bundled-with-registration link.
-- Target DB: PostgreSQL
--
-- WHY: Auto-issue session pass khi RegistrationRequest CONFIRMED.
--      Cần phân biệt pass "bundled" (miễn phí, đã gộp trong học phí) với
--      pass "standalone" (khách mua rời — doanh thu Complex). Đồng thời
--      truy ngược pass về registration gốc cho:
--        - Revoke pass khi registration bị CANCEL.
--        - Audit: pass nào thuộc registration nào.
--
-- Idempotent: dùng ADD COLUMN IF NOT EXISTS, CREATE INDEX IF NOT EXISTS.
-- ============================================================================

-- 1) source VARCHAR(32) — enum string (BUNDLED_REGISTRATION | STANDALONE_PURCHASE).
--    Default STANDALONE_PURCHASE để mọi pass cũ vẫn được phân loại đúng
--    (toàn bộ data lịch sử đều phát sinh từ màn Generate Keys = standalone).
-- WHY quote "source": dù không phải reserved word trong PG, double-quote
--    bảo vệ trước trường hợp nâng version PG có thể reserve sau này (vd MERGE).
ALTER TABLE moov_pass_keys
    ADD COLUMN IF NOT EXISTS "source" VARCHAR(32) NOT NULL DEFAULT 'STANDALONE_PURCHASE';

-- 2) issue_price DECIMAL(18,2) — snapshot giá tại thời điểm issue.
--    NULL = legacy data (không biết giá), 0 = bundled (miễn phí có chủ đích),
--    > 0 = standalone (đã thu tiền). KHÔNG join CenterKeyConfig khi report
--    revenue để tránh phụ thuộc version đã đóng (effectiveTo IS NOT NULL).
ALTER TABLE moov_pass_keys
    ADD COLUMN IF NOT EXISTS issue_price DECIMAL(18, 2) NULL;

-- 3) registration_request_id INT NULL — soft-link tới registration_requests.
--    KHÔNG dùng FOREIGN KEY CONSTRAINT cứng vì:
--      a) Registration có thể bị xoá (PENDING/CANCELLED), nhưng pass đã issue.
--      b) Mọi quan hệ khác trong codebase đều dùng @JoinColumn không CONSTRAINT,
--         giữ convention nhất quán.
ALTER TABLE moov_pass_keys
    ADD COLUMN IF NOT EXISTS registration_request_id INT NULL;

-- 4) Index partial trên registration_request_id — query "tất cả pass của
--    registration X" chạy thường xuyên (revoke flow, detail view).
--    Partial index để bỏ qua standalone pass (luôn NULL ở cột này), giảm
--    size + tăng selectivity.
CREATE INDEX IF NOT EXISTS ix_moov_pass_keys_registration_request_id
    ON moov_pass_keys(registration_request_id)
    WHERE registration_request_id IS NOT NULL;

-- 5) Index trên source — revenue report filter WHERE source = 'STANDALONE_PURCHASE'
--    là query chính của Complex dashboard. Composite với generated_at để
--    cover time-range scan luôn. INCLUDE (covering index) hỗ trợ từ PG 11+.
CREATE INDEX IF NOT EXISTS ix_moov_pass_keys_source_generated_at
    ON moov_pass_keys("source", generated_at)
    INCLUDE (partner_id, issue_price);
