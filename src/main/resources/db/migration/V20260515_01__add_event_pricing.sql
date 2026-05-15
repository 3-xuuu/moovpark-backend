-- =============================================================================
-- MoovPark — Migration: Event pricing -> doanh thu tu Event Registrations
-- Target DB: SQL Server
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
--
-- IDEMPOTENT: IF NOT EXISTS guard cho moi ALTER.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. events.price (NULL = free event)
-- ---------------------------------------------------------------------------
-- WHY NULL khong default 0?
--   → Distinguish "khong cau hinh gia" (NULL → admin chua dat) vs "free event"
--     (0). FE render khac: NULL hien "Lien he", 0 hien "Mien phi".
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('events') AND name = 'price')
    ALTER TABLE events ADD price DECIMAL(18,2) NULL;
GO

-- ---------------------------------------------------------------------------
-- 2. event_registrations.amount (snapshot tai approve-time)
-- ---------------------------------------------------------------------------
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('event_registrations') AND name = 'amount')
    ALTER TABLE event_registrations ADD amount DECIMAL(18,2) NULL;
GO

-- ---------------------------------------------------------------------------
-- 3. event_registrations.confirmed_at
-- ---------------------------------------------------------------------------
-- WHY tach voi checked_in_at?
--   → confirmed_at = thoi diem chuyen PENDING→CONFIRMED (revenue recognition).
--     checked_in_at = thoi diem staff scan QR tai cua (operations metric).
--     2 khai niem khac han nhau, khong reuse field.
IF NOT EXISTS (SELECT 1 FROM sys.columns WHERE object_id = OBJECT_ID('event_registrations') AND name = 'confirmed_at')
    ALTER TABLE event_registrations ADD confirmed_at DATETIME2 NULL;
GO

-- ---------------------------------------------------------------------------
-- 4. Index (partner_id, status, confirmed_at) cho revenue aggregation query
-- ---------------------------------------------------------------------------
-- WHY composite index theo thu tu (partner_id, status, confirmed_at)?
--   → Revenue query filter: WHERE partner_id IN :ids AND status='CONFIRMED'
--     AND confirmed_at BETWEEN :from AND :to. Leftmost = partner_id (high
--     cardinality), tiep theo status (low card, fix value), cuoi cung
--     confirmed_at (range). Khop leftmost-prefix rule.
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE name = 'IX_event_reg_partner_status_confirmed'
                 AND object_id = OBJECT_ID('event_registrations'))
    CREATE INDEX IX_event_reg_partner_status_confirmed
        ON event_registrations(partner_id, status, confirmed_at);
GO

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
GO

-- ---------------------------------------------------------------------------
-- ROLLBACK (manual)
-- ---------------------------------------------------------------------------
-- DROP INDEX IX_event_reg_partner_status_confirmed ON event_registrations;
-- ALTER TABLE event_registrations DROP COLUMN confirmed_at;
-- ALTER TABLE event_registrations DROP COLUMN amount;
-- ALTER TABLE events DROP COLUMN price;
