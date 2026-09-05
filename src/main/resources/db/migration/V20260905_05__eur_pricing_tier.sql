-- Thêm EUR làm tầng giá THỨ 3 cho gói SaaS (bên cạnh VND/USD hiện có), phục vụ
-- khách châu Âu — PRD "Nâng cấp Global" (trang 2) yêu cầu hiển thị EUR cho
-- Eurozone thay vì gộp chung vào USD như trước 2026-09-05.
--
-- WHY thêm CỘT MỚI thay vì đổi nghĩa cột "sgd_cents" hiện có?
-- -> Cột *_sgd_cents đang là giá USD niêm yết cho MỌI nước ngoài VN (tên cột
--    giữ "sgd" từ thời đổi hiển thị SGD→USD 2026-09-03, xem CurrencyResolver).
--    Nếu tái dùng cột đó cho EUR sẽ xoá mất giá USD hiện có — 2 currency cần
--    2 cột riêng để admin set giá ĐỘC LẬP (EUR không đơn thuần = quy đổi từ USD).
--
-- WHY cùng pattern "*_eur_cents" (không phải "*_eur" nguyên đơn vị)?
-- -> Đồng nhất với basePriceSgdCents — EUR có 2 chữ số thập phân giống USD,
--    lưu cents cho khớp định dạng Stripe API nếu sau này cần tích hợp lại.
alter table plan_pricing
    add column if not exists base_price_eur_cents          bigint not null default 0,
    add column if not exists extra_partner_price_eur_cents bigint not null default 0,
    add column if not exists yearly_price_eur_cents         bigint,
    add column if not exists student_block_price_eur_cents  bigint not null default 0;

comment on column plan_pricing.base_price_eur_cents is
    'Giá tháng niêm yết EUR (cents) cho user Eurozone — song song base_price_sgd_cents (USD).';
comment on column plan_pricing.yearly_price_eur_cents is
    'Giá năm LIST EUR (cents), NULL/0 = fallback tính theo % structural — mirror yearly_price_sgd_cents.';

-- Snapshot tại lúc mua (mirror unit_price_sgd_cents/extra_partner_price_sgd_cents
-- trên invoice_subscriptions) — cần để audit/đối soát khi khách EUR checkout.
alter table invoice_subscriptions
    add column if not exists unit_price_eur_cents          bigint,
    add column if not exists extra_partner_price_eur_cents bigint;
