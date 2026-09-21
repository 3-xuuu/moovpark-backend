-- =============================================================================
-- MoovPark — Migration: Add delegated_capabilities to partners
-- Target DB: PostgreSQL
--
-- Branch delegation (Phase 2): ROOT (Center/Complex) uỷ quyền cho chi nhánh con
-- (zone/sub-partner) tự quản một số tính năng (staff/moovpass/cert/report).
--
-- WHY TEXT (không jsonb) + nullable:
--   - Mirror cột bank_accounts / pass_configs đang dùng @JdbcTypeCode(SqlTypes.JSON)
--     trên cột TEXT — Hibernate ghi/đọc JSON string. Giữ nhất quán toàn entity.
--   - Nullable: chỉ chi nhánh con mới có khái niệm này; root + data cũ để null
--     (service resolve null -> tập rỗng). Không backfill.
-- =============================================================================

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS delegated_capabilities TEXT NULL;

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- ALTER TABLE partners DROP COLUMN delegated_capabilities;
