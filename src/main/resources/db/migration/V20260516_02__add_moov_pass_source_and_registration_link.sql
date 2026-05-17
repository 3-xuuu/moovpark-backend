-- ============================================================================
-- V20260516_02: MoovPass revenue attribution + bundled-with-registration link.
--
-- WHY: Auto-issue session pass khi RegistrationRequest CONFIRMED.
--      Cần phân biệt pass "bundled" (miễn phí, đã gộp trong học phí) với
--      pass "standalone" (khách mua rời — doanh thu Complex). Đồng thời
--      truy ngược pass về registration gốc cho:
--        - Revoke pass khi registration bị CANCEL.
--        - Audit: pass nào thuộc registration nào.
--
-- Idempotent: dùng IF NOT EXISTS pattern thông qua sys.columns / sys.indexes
-- để rerun an toàn trên môi trường dev/staging.
-- ============================================================================

-- 1) source NVARCHAR(32) — enum string (BUNDLED_REGISTRATION | STANDALONE_PURCHASE).
--    Default STANDALONE_PURCHASE để mọi pass cũ vẫn được phân loại đúng
--    (toàn bộ data lịch sử đều phát sinh từ màn Generate Keys = standalone).
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = N'source'
      AND Object_ID = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    ALTER TABLE dbo.moov_pass_keys
    ADD [source] NVARCHAR(32) NOT NULL
        CONSTRAINT DF_moov_pass_keys_source DEFAULT 'STANDALONE_PURCHASE';
END
GO

-- 2) issue_price DECIMAL(18,2) — snapshot giá tại thời điểm issue.
--    NULL = legacy data (không biết giá), 0 = bundled (miễn phí có chủ đích),
--    > 0 = standalone (đã thu tiền). KHÔNG join CenterKeyConfig khi report
--    revenue để tránh phụ thuộc version đã đóng (effectiveTo IS NOT NULL).
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = N'issue_price'
      AND Object_ID = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    ALTER TABLE dbo.moov_pass_keys
    ADD issue_price DECIMAL(18, 2) NULL;
END
GO

-- 3) registration_request_id INT NULL — FK soft-link tới registration_requests.
--    KHÔNG dùng FOREIGN KEY CONSTRAINT cứng vì:
--      a) Registration có thể bị xoá (PENDING/CANCELLED), nhưng pass đã issue
--         (rất hiếm — registration phải CONFIRMED mới issue — nhưng giữ
--         compatibility với soft-delete policy của project).
--      b) Mọi quan hệ khác trong codebase đều dùng @JoinColumn không CONSTRAINT,
--         giữ convention nhất quán.
IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = N'registration_request_id'
      AND Object_ID = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    ALTER TABLE dbo.moov_pass_keys
    ADD registration_request_id INT NULL;
END
GO

-- 4) Index trên registration_request_id — query "tất cả pass của registration X"
--    chạy thường xuyên (revoke flow, detail view). Filtered index để bỏ qua
--    standalone pass (luôn NULL ở cột này), giảm size + tăng selectivity.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_moov_pass_keys_registration_request_id'
      AND object_id = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_moov_pass_keys_registration_request_id
        ON dbo.moov_pass_keys(registration_request_id)
        WHERE registration_request_id IS NOT NULL;
END
GO

-- 5) Index trên source — revenue report filter WHERE source = 'STANDALONE_PURCHASE'
--    là query chính của Complex dashboard. Composite với generated_at để
--    cover time-range scan luôn.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_moov_pass_keys_source_generated_at'
      AND object_id = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_moov_pass_keys_source_generated_at
        ON dbo.moov_pass_keys([source], generated_at)
        INCLUDE (partner_id, issue_price);
END
GO
