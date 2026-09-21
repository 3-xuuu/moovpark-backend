-- =============================================================================
-- MoovPark — Migration: Event pricing -> doanh thu tu Event Registrations
-- Target DB: PostgreSQL
--
-- BUSINESS CONTEXT
-- ----------------
-- Truoc day Event la lead funnel (free). Bay gio mo rong: Event co the co gia
-- (price/person). Khi admin approve registration, snapshot amount = price *
-- numberOfPeople vao registration. Revenue page aggregate sum(amount) cua
-- registrations CONFIRMED trong window de tinh doanh thu zone.
--
-- WHY snapshot amount tai EventRegistration (khong query lai event.price)?
--   → Admin co the doi gia event SAU khi co registration confirmed → doanh thu
--     historical phai immutable. Snapshot tai approve-time la chuan accounting.
--
-- WHY them confirmed_at?
--   → Revenue filter theo confirm-window (giong Invoice). Khong dung created_at
--     vi reg co the PENDING tu thang truoc, confirm thang nay → revenue thuoc
--     thang confirm.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. events.price (NULL = free event)
-- ---------------------------------------------------------------------------
-- WHY NULL khong default 0?
--   → Distinguish "khong cau hinh gia" (NULL → admin chua dat) vs "free event"
--     (0). FE render khac: NULL hien "Lien he", 0 hien "Mien phi".
ALTER TABLE events
    ADD COLUMN IF NOT EXISTS price DECIMAL(18,2) NULL;

-- ---------------------------------------------------------------------------
-- 2. event_registrations.amount (snapshot tai approve-time)
-- ---------------------------------------------------------------------------
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS amount DECIMAL(18,2) NULL;

-- ---------------------------------------------------------------------------
-- 3. event_registrations.confirmed_at
-- ---------------------------------------------------------------------------
-- WHY tach voi checked_in_at?
--   → confirmed_at = thoi diem chuyen PENDING→CONFIRMED (revenue recognition).
--     checked_in_at = thoi diem staff scan QR tai cua (operations metric).
--     2 khai niem khac han nhau, khong reuse field.
ALTER TABLE event_registrations
    ADD COLUMN IF NOT EXISTS confirmed_at TIMESTAMP NULL;

-- ---------------------------------------------------------------------------
-- 4. Index (partner_id, status, confirmed_at) cho revenue aggregation query
-- ---------------------------------------------------------------------------
-- WHY composite index theo thu tu (partner_id, status, confirmed_at)?
--   → Revenue query filter: WHERE partner_id IN :ids AND status='CONFIRMED'
--     AND confirmed_at BETWEEN :from AND :to. Leftmost = partner_id (high
--     cardinality), tiep theo status (low card, fix value), cuoi cung
--     confirmed_at (range). Khop leftmost-prefix rule.
CREATE INDEX IF NOT EXISTS ix_event_reg_partner_status_confirmed
    ON event_registrations(partner_id, status, confirmed_at);

-- ---------------------------------------------------------------------------
-- 5. Backfill confirmed_at cho registrations CONFIRMED legacy (best-effort)
-- ---------------------------------------------------------------------------
-- WHY backfill = updated_at fallback?
--   → Legacy CONFIRMED registrations khong co confirmed_at → revenue cu se
--     mat. Backfill bang updated_at (xap xi thoi diem state change cuoi).
--     Mat 1 chut accuracy, doi lai data continuity.
UPDATE event_registrations
   SET confirmed_at = COALESCE(updated_at, created_at)
 WHERE status = 'CONFIRMED'
   AND confirmed_at IS NULL;

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- DROP INDEX IF EXISTS ix_event_reg_partner_status_confirmed;
-- ALTER TABLE event_registrations DROP COLUMN confirmed_at;
-- ALTER TABLE event_registrations DROP COLUMN amount;
-- ALTER TABLE events DROP COLUMN price;
