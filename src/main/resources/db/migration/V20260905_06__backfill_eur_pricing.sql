-- Backfill EUR cho các pricing row ĐANG HIỆU LỰC (valid_to IS NULL) đã có giá
-- USD nhưng EUR vẫn = 0 (default khi thêm cột ở V20260905_05).
--
-- WHY BẮT BUỘC làm ngay, không để admin tự set dần?
-- -> Không backfill = khách Eurozone thấy "€0.00" (đọc như MIỄN PHÍ) ngay khi
--    migration EUR chạy — gãy doanh thu thật ở thị trường Pháp/Đức/... cho tới
--    lúc SYSTEM_ADMIN nhớ ra phải vào /admin/system/pricing set tay. Tỷ giá
--    dùng đây phải LÀ SỐ THẬT chứ không phải để trống chờ.
--
-- WHY nhân theo usd-to-vnd-rate ÷ eur-to-vnd-rate = 26000/30000 ≈ 0,8667
-- (KHÔNG phải chiều ngược lại 30000/26000)?
-- -> Điều kiện bắt buộc: EUR_giá × eur-to-vnd-rate = USD_giá × usd-to-vnd-rate
--    (2 khách phải trả CÙNG 1 số VND thực cho cùng 1 gói). Giải ra
--    EUR_giá = USD_giá × usd-to-vnd-rate ÷ eur-to-vnd-rate. Vì 1 EUR (30.000₫)
--    ĐÁNG GIÁ HƠN 1 USD (26.000₫), cần ÍT đơn vị EUR hơn để bằng cùng 1 số
--    VND → $99 tương đương ≈ €85,80 (KHÔNG PHẢI €114 — bản nháp đầu tiên của
--    migration này từng nhân ngược 30000/26000 = 1,154 thay vì 26000/30000 =
--    0,867, khiến khách Eurozone SẼ TRẢ NHIỀU HƠN gần 33% so với khách USD
--    cho cùng 1 gói — lỗi được phát hiện và sửa TRƯỚC khi migration này chạy
--    ở bất kỳ môi trường nào, chưa từng lên prod).
--
-- WHY hardcode 26000/30000 trong SQL thay vì đọc application.yml?
-- -> Migration chạy 1 LẦN DUY NHẤT lúc deploy — snapshot tỷ giá TẠI THỜI ĐIỂM
--    NÀY, không phải công thức sống. Admin đổi usd/eur-to-vnd-rate sau này
--    KHÔNG tự động sửa lại giá đã backfill (đúng behavior — giá niêm yết là
--    quyết định kinh doanh có chủ đích, xem javadoc PlanPricing "APPEND-ONLY").
--    Muốn set giá EUR khác (marketing anchor riêng, không phải quy đổi thuần
--    tuý) thì sửa qua /admin/system/pricing sau khi backfill này chạy.
update plan_pricing
   set base_price_eur_cents          = round(base_price_sgd_cents          * 26000.0 / 30000),
       extra_partner_price_eur_cents = round(extra_partner_price_sgd_cents * 26000.0 / 30000),
       student_block_price_eur_cents = round(student_block_price_sgd_cents * 26000.0 / 30000),
       yearly_price_eur_cents        = case
           when yearly_price_sgd_cents is not null and yearly_price_sgd_cents > 0
               then round(yearly_price_sgd_cents * 26000.0 / 30000)
           else yearly_price_sgd_cents  -- giữ NULL/0 nguyên trạng (fallback tính theo % structural)
       end
 where valid_to is null
   and base_price_eur_cents = 0
   and base_price_sgd_cents > 0;
