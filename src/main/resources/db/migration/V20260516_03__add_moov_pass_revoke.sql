-- ============================================================================
-- V20260516_03: MoovPass revoke lifecycle.
--
-- WHY: Khi student nghỉ học giữa chừng (registration CANCEL sau CONFIRMED),
--      bundled pass chưa dùng (firstScanAt IS NULL) phải bị vô hiệu hoá để
--      không thể quét cổng nữa. Giữ làm timestamp (không xoá row) để audit
--      trail bất biến — kế toán/legal yêu cầu.
--
-- revoked_at NULL = pass còn hiệu lực (theo logic time/usage hiện hành).
-- revoked_at NOT NULL = pass bị huỷ chủ động bởi admin.
-- ============================================================================

IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = N'revoked_at'
      AND Object_ID = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    ALTER TABLE dbo.moov_pass_keys
    ADD revoked_at DATETIME2 NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.columns
    WHERE Name = N'revoked_reason'
      AND Object_ID = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    ALTER TABLE dbo.moov_pass_keys
    ADD revoked_reason NVARCHAR(500) NULL;
END
GO

-- Filtered index: chỉ index các pass đã revoke — phục vụ report
-- "có bao nhiêu pass bị revoke trong tháng" + lookup theo time range.
-- Bỏ qua majority (active pass) → index nhỏ, scan nhanh.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = N'IX_moov_pass_keys_revoked_at'
      AND object_id = Object_ID(N'dbo.moov_pass_keys')
)
BEGIN
    CREATE NONCLUSTERED INDEX IX_moov_pass_keys_revoked_at
        ON dbo.moov_pass_keys(revoked_at)
        WHERE revoked_at IS NOT NULL;
END
GO
