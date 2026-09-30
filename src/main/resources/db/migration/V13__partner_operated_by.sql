-- V13 — P4.2 (docs/ROLE_FUNCTION_MAP.md §11.2, §11.5): người vận hành của node con.
--
-- Node con (chi nhánh của CENTER, khu của COMPLEX) có thêm trục "ai vận hành":
--   ROOT        = đơn vị của chính root (chi nhánh trực thuộc / khu tự vận hành).
--   THIRD_PARTY = công ty khác vận hành (chi nhánh nhượng quyền / khu cho thuê). Nhân sự,
--                 giáo viên, lương là của họ nên root không tắt được các công tắc đó (§11.12).
--
-- Mặc định ROOT = đúng như mọi node trước V13, nên không phải chuyển dữ liệu.
-- Root luôn là ROOT: root không có "người vận hành" nào khác chính nó.

ALTER TABLE partners
    ADD COLUMN IF NOT EXISTS operated_by varchar(16) DEFAULT 'ROOT' NOT NULL;

COMMENT ON COLUMN partners.operated_by IS
    'ROOT | THIRD_PARTY. Chỉ có nghĩa khi parent_id IS NOT NULL (chi nhánh/khu). THIRD_PARTY = chi nhánh nhượng quyền hoặc khu cho thuê.';

-- Không dùng khối DO $$ ... $$ (xem V8): ScriptUtils của Spring cắt câu lệnh theo dấu chấm phẩy.
ALTER TABLE partners DROP CONSTRAINT IF EXISTS partners_operated_by_check;

ALTER TABLE partners
    ADD CONSTRAINT partners_operated_by_check
        CHECK (operated_by IN ('ROOT', 'THIRD_PARTY')
               AND (parent_id IS NOT NULL OR operated_by = 'ROOT'));
