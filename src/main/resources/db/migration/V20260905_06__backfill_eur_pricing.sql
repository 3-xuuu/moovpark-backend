-- Backfill EUR cho các pricing row ĐANG HIỆU LỰC (valid_to IS NULL) đã có giá
-- USD nhưng EUR vẫn = 0 (default khi thêm cột ở V20260905_05).
--
-- WHY BẮT BUỘC làm ngay, không để admin tự set dần?
-- -> Không backfill = khách Eurozone thấy "€0.00" (đọc như MIỄN PHÍ) ngay khi
--    migration EUR chạy — gãy doanh thu thật ở thị trường Pháp/Đức/... cho tới
--    lúc SYSTEM_ADMIN nhớ ra phải vào /admin/system/pricing set tay. Tỷ giá
--    dùng đây phải LÀ SỐ THẬT chứ không phải để trống chờ.
--
-- WHY quy đổi qua tỷ giá EUR/USD = eur-to-vnd-rate ÷ usd-to-vnd-rate = 30000/26000
-- ≈ 1,154, KHÔNG giữ nguyên số USD (kiểu "€99 = $99")?
-- -> USD và EUR không cùng giá trị — 1 EUR worth hơn 1 USD (xem
--    application.yml: usd-to-vnd-rate=26000, eur-to-vnd-rate=30000 — 30000 là
--    mức tròn admin chọn dựa trên tỷ giá Vietcombank 2026-09-05, mua 29.495 /
--    bán 31.050₫/EUR). Giữ nguyên số sẽ khiến khách Eurozone trả ÍT hơn ~13,3%
--    giá trị thực so với khách USD cho CÙNG 1 gói — không khớp tỷ giá thị
--    trường đã khai báo. Quy đổi đúng theo tỷ giá cho khách Eurozone trả ĐÚNG
--    giá trị tương đương VND, không hơn không kém so với khách USD.
--
-- WHY hardcode 30000/26000 trong SQL thay vì đọc application.yml?
-- -> Migration chạy 1 LẦN DUY NHẤT lúc deploy — snapshot tỷ giá TẠI THỜI ĐIỂM
--    NÀY, không phải công thức sống. Admin đổi eur-to-vnd-rate sau này KHÔNG
--    tự động sửa lại giá đã backfill (đúng behavior — giá niêm yết là quyết
--    định kinh doanh có chủ đích, xem javadoc PlanPricing "APPEND-ONLY").
--    Muốn set giá EUR khác (marketing anchor riêng, không phải quy đổi thuần
--    tuý) thì sửa qua /admin/system/pricing sau khi backfill này chạy.
update plan_pricing
   set base_price_eur_cents          = round(base_price_sgd_cents          * 30000.0 / 26000),
       extra_partner_price_eur_cents = round(extra_partner_price_sgd_cents * 30000.0 / 26000),
       student_block_price_eur_cents = round(student_block_price_sgd_cents * 30000.0 / 26000),
       yearly_price_eur_cents        = case
           when yearly_price_sgd_cents is not null and yearly_price_sgd_cents > 0
               then round(yearly_price_sgd_cents * 30000.0 / 26000)
           else yearly_price_sgd_cents  -- giữ NULL/0 nguyên trạng (fallback tính theo % structural)
       end
 where valid_to is null
   and base_price_eur_cents = 0
   and base_price_sgd_cents > 0;
