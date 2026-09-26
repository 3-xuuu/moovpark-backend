-- V7 — L5 (docs/ROLE_FUNCTION_MAP.md §2.1, §7): tách NGƯỜI BÁN và NGƯỜI GIỮ TIỀN.
--
-- Trước V7 ledger chỉ biết người bán (zone_id/complex_id). Tiền của một khoản do chi
-- nhánh bán có thể nằm ở STK/cổng/két của root (chi nhánh chưa có STK riêng, hoặc bị gỡ
-- uỷ quyền — L2) mà không nơi nào ghi lại → không biết root đang giữ hộ bao nhiêu.
--
-- 1. invoices.custodian_node_id — node đang giữ tiền của khoản thu (chứng từ gốc).
-- 2. revenue_ledger.custodian_node_id — chép từ invoice lúc ghi sổ, để báo cáo "tiền đang
--    giữ" không phải join ngược về 4 bảng nguồn (nạp buổi còn nhiều invoice / 1 dòng ref).
-- 3. tuition_payment_intents.gateway_partner_id — node sở hữu cấu hình cổng đã tạo link
--    (= merchant nhận tiền). Cần cho (1) khi áp thanh toán online, và để job đối soát tra
--    đúng merchant kể cả khi uỷ quyền đổi giữa chừng (giới hạn đã ghi ở L2).
--
-- Không FK: revenue_ledger vốn không FK (bảng audit append-only), giữ cùng quy ước.
-- NULL = chưa xác định (dữ liệu trước V7).

ALTER TABLE invoices ADD COLUMN IF NOT EXISTS custodian_node_id INTEGER;
ALTER TABLE revenue_ledger ADD COLUMN IF NOT EXISTS custodian_node_id INTEGER;
ALTER TABLE tuition_payment_intents ADD COLUMN IF NOT EXISTS gateway_partner_id INTEGER;

-- Bổ sung phần suy ra CHẮC CHẮN từ dữ liệu cũ; phần còn lại để NULL, không đoán.
-- Vé website: đơn thuộc root (tìm tenant theo slug), STK trên đơn là STK của root, cổng
-- của root luôn được dùng (root không cần uỷ quyền) → người giữ = người bán.
UPDATE invoices SET custodian_node_id = partner_id
WHERE guest_order_id IS NOT NULL AND custodian_node_id IS NULL;

UPDATE revenue_ledger SET custodian_node_id = complex_id
WHERE source_type = 'GUEST_ORDER' AND custodian_node_id IS NULL;

-- MoovPass bán lẻ tại quầy (không qua invoice): node phát hành là node thu tiền.
UPDATE revenue_ledger SET custodian_node_id = COALESCE(zone_id, complex_id)
WHERE source_type = 'MOOVPASS_STANDALONE' AND custodian_node_id IS NULL;
