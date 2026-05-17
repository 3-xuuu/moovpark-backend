-- ============================================================================
-- V20260516_05: Backfill parent_id cho bundled MoovPass tu Student.
-- Target DB: PostgreSQL
--
-- WHY: Truoc fix 2026-05-16, issueBundledForRegistration copy thang
-- registration.parentId sang pass. Khi admin tao registration tu form web
-- thuong khong set parentId -> pass co parent_id NULL -> parent app
-- (GET /api/app/moovpass/cards?parentId=...) khong nhin thay the.
--
-- Fix: lookup parent_id qua Student.parent_id cho cac pass bundled da issue
-- ma con NULL.
-- ============================================================================

-- WHY KHONG filter source: pass STANDALONE cap qua man admin Generate Keys
-- cung dinh bug nay. Backfill phai cover ca 2 nguon.
-- Guard quan trong:
--   - guest_order_id IS NULL: bo qua walk-in guest pass.
--   - student_id IS NOT NULL: chi backfill pass co student.
--   - s.parent_id IS NOT NULL: tranh ghi de NULL bang NULL.
UPDATE moov_pass_keys mpk
SET parent_id = s.parent_id
FROM students s
WHERE s.id = mpk.student_id
  AND mpk.parent_id IS NULL
  AND mpk.guest_order_id IS NULL
  AND mpk.student_id IS NOT NULL
  AND s.parent_id IS NOT NULL;
