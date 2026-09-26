-- V6 — L3 (docs/ROLE_FUNCTION_MAP.md §7): sổ doanh thu thiếu vé website + sự kiện.
--
-- Trước V6, xác nhận guest order và duyệt đăng ký sự kiện có phí đều tạo invoice
-- CONFIRMED nhưng KHÔNG ghi revenue_ledger → trang Doanh thu của tenant (đọc ledger)
-- thấp hơn con số MoovPark dùng tính phí nền tảng (đọc invoice). Từ nay code ghi
-- GUEST_ORDER / EVENT_TICKET cùng transaction với invoice; huỷ đăng ký sự kiện ghi
-- EVENT_TICKET_REVERSAL.
--
-- 1. Mở CHECK constraint (Hibernate sinh từ enum RevenueSourceType) cho 3 loại mới.
-- 2. Bổ sung dữ liệu cũ. Quy ước giống code (RevenueLedgerServiceImpl.recordSellerRevenue):
--    - complex_id = chính node nếu là CENTER/COMPLEX, ngược lại là parent_id
--      (Partner.resolveCenterId); zone_id = node nếu node có parent.
--    - Người bán nhận trọn (commission 0): chi nhánh → zone_net, root → complex_net.
--    - Chỉ lấy bản ghi CONFIRMED còn hiệu lực và có tiền. Đăng ký sự kiện đã huỷ thì
--      bỏ qua cả dòng gốc lẫn dòng đảo (tổng bằng 0 như nhau).
--    - NOT EXISTS để chạy lại không sinh trùng.

ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger ADD CONSTRAINT revenue_ledger_source_type_check CHECK (source_type IN (
    'REGISTRATION_FEE', 'MOOVPASS_STANDALONE', 'MOOVPASS_TOPUP', 'REGISTRATION_REVERSAL',
    'GUEST_ORDER', 'EVENT_TICKET', 'EVENT_TICKET_REVERSAL'));

INSERT INTO revenue_ledger (created_at, updated_at, occurred_at, complex_id, zone_id, source_type,
                            source_ref_id, gross_amount, commission_rate, zone_net, complex_net, note)
SELECT now(), now(),
       COALESCE(i.confirmed_at, go.updated_at, go.created_at, now()),
       CASE WHEN p.partner_type IN ('CENTER', 'COMPLEX') THEN p.id ELSE p.parent_id END,
       CASE WHEN p.parent_id IS NOT NULL THEN p.id END,
       'GUEST_ORDER',
       go.id,
       COALESCE(i.amount, go.total_amount),
       0,
       CASE WHEN p.parent_id IS NOT NULL THEN COALESCE(i.amount, go.total_amount) ELSE 0 END,
       CASE WHEN p.parent_id IS NOT NULL THEN 0 ELSE COALESCE(i.amount, go.total_amount) END,
       'Backfill V6: guest order ' || go.id
FROM guest_orders go
JOIN partners p ON p.id = go.partner_id
LEFT JOIN invoices i ON i.guest_order_id = go.id
WHERE go.status = 'CONFIRMED'
  AND COALESCE(i.amount, go.total_amount) > 0
  AND (p.partner_type IN ('CENTER', 'COMPLEX') OR p.parent_id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM revenue_ledger r
                  WHERE r.source_type = 'GUEST_ORDER' AND r.source_ref_id = go.id);

INSERT INTO revenue_ledger (created_at, updated_at, occurred_at, complex_id, zone_id, source_type,
                            source_ref_id, gross_amount, commission_rate, zone_net, complex_net, note)
SELECT now(), now(),
       COALESCE(er.confirmed_at, er.updated_at, er.created_at, now()),
       CASE WHEN p.partner_type IN ('CENTER', 'COMPLEX') THEN p.id ELSE p.parent_id END,
       CASE WHEN p.parent_id IS NOT NULL THEN p.id END,
       'EVENT_TICKET',
       er.id,
       er.amount,
       0,
       CASE WHEN p.parent_id IS NOT NULL THEN er.amount ELSE 0 END,
       CASE WHEN p.parent_id IS NOT NULL THEN 0 ELSE er.amount END,
       'Backfill V6: event registration ' || er.id
FROM event_registrations er
JOIN partners p ON p.id = er.partner_id
WHERE er.status = 'CONFIRMED'
  AND er.amount > 0
  AND (p.partner_type IN ('CENTER', 'COMPLEX') OR p.parent_id IS NOT NULL)
  AND NOT EXISTS (SELECT 1 FROM revenue_ledger r
                  WHERE r.source_type = 'EVENT_TICKET' AND r.source_ref_id = er.id);
