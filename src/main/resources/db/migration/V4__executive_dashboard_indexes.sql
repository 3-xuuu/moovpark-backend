-- V4 — Executive Dashboard dot A (24/09/2026, docs/EXECUTIVE_DASHBOARD_PLAN.md §3.3).
--
-- WHY V4 chu khong phai V3 (so ke tiep): nhanh song song trong worktree
-- moovpark-backend-security DA giu V3__audit_log_query_string.sql. Hai file cung
-- version se lam Flyway bao loi "found more than one migration with version 3"
-- ngay khi 2 nhanh gap nhau. Nhuong so, khong tranh.
--
-- Hai trong ba query moi cua Branch Matrix khong co index nao phuc vu duoc:
--
--   1. TuitionChargeRepository.aggregateOverdueSnapshotByBranch
--        WHERE partner_id IN (...) AND status = 'DUE'   (FILTER theo due_date)
--      tuition_charges truoc V4 chi co PK(id) + ux_tuition_charge_active_per_registration
--      (unique tren registration_request_id) -> khong dung duoc cho loc theo chi nhanh.
--
--   2. RegistrationRequestRepository.countNewConfirmedByBranch
--        WHERE partner_id IN (...) AND status = 'CONFIRMED' AND confirmed_at BETWEEN ...
--      registration_requests truoc V4 khong co index nao ngoai PK(id).
--
-- Query thu ba (RevenueLedgerRepository.aggregateGrossByBranch / aggregateReversalCountByBranch,
-- WHERE complex_id = :rootId AND occurred_at BETWEEN ...) DA duoc phuc vu boi
-- ix_revenue_ledger_complex_time (complex_id, occurred_at) co san tu V0 — khong them gi.
--
-- WHY them ngay thay vi "do EXPLAIN ANALYZE truoc roi moi them" nhu §3.3 viet: nguyen tac
-- "do truoc" o day de chan index DOAN MO HO. Truong hop nay khong mo ho — hai bang tren
-- KHONG co index nao chua partner_id, nen seq scan toan bang la chac chan chu khong phai
-- gia thuyet, va do tren dataset dev hien tai (vai chuc dong) se khong chung minh duoc gi.
-- Muc DoD §6 "EXPLAIN ANALYZE tren dataset prod-like >= 20 chi nhanh x 12 thang, khong
-- query nao > 500ms" VAN CON MO — phai chay tren DB that sau khi deploy V4.
--
-- WHY cot thu 3 (due_date / confirmed_at) chu khong chi (partner_id, status) nhu §3.3 phac:
-- ca hai query deu FILTER/BETWEEN tren cot thoi gian ngay sau khi loc partner+status. Dua
-- no vao index cho phep Postgres cat bot range ngay trong index scan thay vi doc heap roi
-- moi loai. Prefix (partner_id, status) van dung duoc cho cac query khac
-- (findByPartnerIdInAndStatus*) — them cot khong lam mat cong dung do.
--
-- WHY KHONG dung partial index (WHERE status = 'DUE'): nho hon that, nhung chi phuc vu
-- dung mot gia tri status. tuition_charges con duoc truy van theo PAID/CANCELLED o cho
-- khac — index day du dung lai duoc, partial thi khong.

CREATE INDEX IF NOT EXISTS idx_tuition_charges_partner_status_due
    ON tuition_charges (partner_id, status, due_date);

CREATE INDEX IF NOT EXISTS idx_registration_requests_partner_status_confirmed
    ON registration_requests (partner_id, status, confirmed_at);
