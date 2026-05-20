-- ============================================================================
-- V20260516_03: MoovPass revoke lifecycle.
-- Target DB: PostgreSQL
--
-- WHY: Khi student nghỉ học giữa chừng (registration CANCEL sau CONFIRMED),
--      bundled pass chưa dùng (firstScanAt IS NULL) phải bị vô hiệu hoá để
--      không thể quét cổng nữa. Giữ làm timestamp (không xoá row) để audit
--      trail bất biến — kế toán/legal yêu cầu.
--
-- revoked_at NULL = pass còn hiệu lực (theo logic time/usage hiện hành).
-- revoked_at NOT NULL = pass bị huỷ chủ động bởi admin.
-- ============================================================================

ALTER TABLE moov_pass_keys
    ADD COLUMN IF NOT EXISTS revoked_at TIMESTAMP NULL;

ALTER TABLE moov_pass_keys
    ADD COLUMN IF NOT EXISTS revoked_reason VARCHAR(500) NULL;

-- Partial index: chỉ index các pass đã revoke — phục vụ report
-- "có bao nhiêu pass bị revoke trong tháng" + lookup theo time range.
-- Bỏ qua majority (active pass) → index nhỏ, scan nhanh.
CREATE INDEX IF NOT EXISTS ix_moov_pass_keys_revoked_at
    ON moov_pass_keys(revoked_at)
    WHERE revoked_at IS NOT NULL;
