-- ============================================================================
-- V20260516_05: Backfill parent_id cho bundled MoovPass tu Student.
--
-- WHY: Truoc fix 2026-05-16, issueBundledForRegistration copy thang
-- registration.parentId sang pass. Khi admin tao registration tu form web
-- thuong khong set parentId -> pass co parent_id NULL -> parent app
-- (GET /api/app/moovpass/cards?parentId=...) khong nhin thay the.
--
-- Fix: lookup parent_id qua Student.parent_id cho cac pass bundled da issue
-- ma con NULL. Chi cham bundled pass — standalone pass duoc tao thu cong
-- co the co parent_id NULL hop le (vd: pass cap cho khach walk-in chua co
-- account parent).
-- ============================================================================

-- WHY KHONG filter source: pass STANDALONE cap qua man admin Generate Keys
-- cung dinh bug nay (admin chi chon student trong dropdown, parent_id khong
-- duoc resolve). Backfill phai cover ca 2 nguon.
-- Guard quan trong:
--   - guest_order_id IS NULL: bo qua walk-in guest pass (khach mua le khong
--     co account parent, parent_id NULL la hop le).
--   - student_id IS NOT NULL: chi backfill pass co student de lookup chinh xac.
--   - s.parent_id IS NOT NULL: tranh ghi de NULL bang NULL.
UPDATE mpk
SET mpk.parent_id = s.parent_id
FROM dbo.moov_pass_keys mpk
INNER JOIN dbo.students s ON s.id = mpk.student_id
WHERE mpk.parent_id IS NULL
  AND mpk.guest_order_id IS NULL
  AND mpk.student_id IS NOT NULL
  AND s.parent_id IS NOT NULL;
GO
