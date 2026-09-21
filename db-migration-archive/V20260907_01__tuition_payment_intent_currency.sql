-- V20260907_01: tuition_payment_intents.currency_code
--
-- WHY can cot nay?
--   Truoc day moi don thu hoc phi online deu la VND (PayOS va VNPAY chi thu VND),
--   nen so tien tren intent khong can biet dong tien. Tu khi center quoc te ket noi
--   Stripe (provider = STRIPE), mot intent co the la SGD/USD/JPY...
--
--   Doc so tien nguoc lai tu charge/registration/guest_order KHONG an toan: center
--   co the doi bang gia sau khi phu huynh da tao link, luc doi soat se so khop bang
--   dong tien MOI trong khi vendor bao ve theo dong tien CU. Snapshot ngay tren intent
--   la nguon chan ly duy nhat cho mot lan thanh toan cu the.
--
-- WHY DEFAULT 'VND' va NOT NULL?
--   Toan bo du lieu cu deu la VND (khong co ngoai le — hai vendor cu khong thu duoc
--   dong khac). Backfill bang DEFAULT la dung tuyet doi, khong can doan.

ALTER TABLE tuition_payment_intents
    ADD COLUMN IF NOT EXISTS currency_code VARCHAR(3) NOT NULL DEFAULT 'VND';

COMMENT ON COLUMN tuition_payment_intents.currency_code IS
    'ISO 4217 cua so tien tren intent nay. Snapshot luc tao link — KHONG doc lai tu nguon.';
