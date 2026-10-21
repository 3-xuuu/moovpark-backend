-- V8 — P3 (docs/ROLE_FUNCTION_MAP.md §10): hoa hồng root ↔ chi nhánh.
--
-- Trước V8 tỷ lệ hoa hồng là hằng số 0 trong RevenueLedgerServiceImpl.COMMISSION_RATE,
-- nên không có cách nào bật cho một chi nhánh nhượng quyền mà không đổi code. Cột này
-- đưa quyết định về đúng chỗ: hợp đồng của từng chi nhánh.
--
-- Đơn vị PHẦN TRĂM (7.50 = 7,5%), cùng quy ước với partners.renewal_commission_percent.
-- revenue_ledger.commission_rate là PHÂN SỐ (0.0750) — service chia 100 khi ghi sổ và
-- snapshot vào từng dòng, nên đổi tỷ lệ KHÔNG làm thay đổi số liệu quá khứ.
--
-- Chỉ có nghĩa ở node chi nhánh (parent_id IS NOT NULL). Ở root thì bỏ qua: root không
-- trả hoa hồng cho ai — phần root tự bán vào complex_net trọn vẹn.
-- Mặc định 0 = như trước V8 (chưa có hợp đồng nhượng quyền nào — §10).

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS commission_percent numeric(5,2) DEFAULT 0 NOT NULL;

COMMENT ON COLUMN partners.commission_percent IS
    '% doanh thu chi nhánh trả cho root (0-100). Chỉ có nghĩa khi parent_id IS NOT NULL. Snapshot vào revenue_ledger.commission_rate dạng phân số lúc ghi sổ.';

-- Postgres không có ADD CONSTRAINT IF NOT EXISTS. DROP IF EXISTS rồi ADD để migration
-- chạy lại được, giống tinh thần IF NOT EXISTS ở phần ADD COLUMN.
-- KHÔNG dùng khối DO $$ ... $$: ScriptUtils của Spring (test chạy lại migration) cắt câu
-- lệnh theo dấu ';' nên cắt cả vào giữa khối, làm script vỡ ở test dù Flyway chạy được.
ALTER TABLE partners DROP CONSTRAINT IF EXISTS partners_commission_percent_check;

ALTER TABLE partners
    ADD CONSTRAINT partners_commission_percent_check
        CHECK (commission_percent >= 0 AND commission_percent <= 100);
