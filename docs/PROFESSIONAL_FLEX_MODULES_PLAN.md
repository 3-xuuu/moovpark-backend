# Kế hoạch Professional Flex Modules

Cập nhật: **19/09/2026**

Phạm vi: `moovpark-backend`, `moovpark-web`, PostgreSQL/Flyway, VNPAY

Trạng thái: **MVP đã triển khai trong source, chờ staging/SIT**

## 1. Chính sách sản phẩm đã chốt

| Module | Giá niêm yết | Giá sau giảm 50% | Professional | Hyper License / SCALE-UP |
|---|---:|---:|---|---|
| Website + tên miền riêng | 1.500.000đ / $58 mỗi tháng | **750.000đ / $29 mỗi tháng** | Mua thêm | Gồm sẵn |
| MoovPark Talent | 1.500.000đ / $58 mỗi tháng | **750.000đ / $29 mỗi tháng** | Miễn phí 12 tháng đầu, sau đó gia hạn | Miễn phí 12 tháng đầu hoặc theo hợp đồng |

Quy tắc nghiệp vụ:

1. Module mặc định tắt và khách hàng chủ động chọn.
2. Website tính phí ngay; Talent có trial 12 tháng đúng một lần cho mỗi root tenant.
3. Chi nhánh kế thừa entitlement từ root Center/Complex nhưng không được mua, kích hoạt trial hoặc hủy module.
4. Promo của gói nền không giảm thêm giá module vì module đã có mức giảm 50% riêng.
5. Gói Professional hết hiệu lực thì entitlement module cũng không mở tính năng.
6. Dữ liệu Website/Talent được giữ lại khi module hết hạn; thao tác ghi bị khóa để khách vẫn xem được lịch sử.
7. Website của Hyper License được mở theo quyền gồm sẵn, không cần tạo entitlement trả phí riêng.

## 2. Kết luận quan trọng sau khi audit payment

Checkout hiện tại là giao dịch một lần. VNPAY không cung cấp mandate/token để hệ thống tự động trừ tiền hàng tháng; Stripe hiện có trong source cũng dùng `Mode.PAYMENT`, không phải subscription.

Vì vậy wording đúng cho MVP là:

> Talent miễn phí 12 tháng đầu. Sau đó 750.000đ/$29 mỗi tháng (đã giảm 50%); khách hàng xác nhận thanh toán khi gia hạn.

Không quảng bá “tự động trừ tiền” cho đến khi có recurring mandate, webhook, retry/dunning và luồng hủy/refund đầy đủ.

## 3. Kiến trúc đã triển khai

### Catalog giá

Hai mã ổn định:

- `WEBSITE_CUSTOM_DOMAIN`
- `TALENT_NETWORK`

Public API `GET /api/public/subscription/addons` là nguồn giá chung cho pricing page và dashboard. Response gồm giá VND/USD cents, giá niêm yết, mức giảm, trial, benefits, phiên bản điều khoản hiện hành và `renewalMode=PAYMENT_CONFIRMATION_REQUIRED`.

### Entitlement theo root tenant

Migration `V20260918_03__professional_flexible_addons.sql` tạo bảng `flexible_addon_subscriptions`, unique theo `(root_partner_id, addon_code)` và lưu:

- trạng thái `TRIALING`, `ACTIVE`, `EXPIRED`, `CANCELLED`;
- nguồn `SELF_SERVE`, `BUNDLED`, `GRANDFATHERED`, `CONTRACT`;
- ngày hết trial/kỳ trả phí;
- trạng thái hủy cuối kỳ;
- bằng chứng đồng ý giá gia hạn và version của disclosure.

Entitlement được kiểm tra theo thời gian ngay tại request, nên không phụ thuộc scheduler chạy đúng thời điểm hết hạn.

### Checkout

Checkout nâng gói hỗ trợ `flexibleAddonCodes`, consent và terms version. Website được tính theo số tháng của kỳ Professional; Talent là 0đ trong hóa đơn đầu do trial 12 tháng.

Checkout module riêng:

```text
POST /api/payments/checkout/flexible-addon?addonCode=WEBSITE_CUSTOM_DOMAIN
POST /api/payments/checkout/flexible-addon?addonCode=TALENT_NETWORK
```

Purchase type là `FLEX_ADDON`; callback PAID cấp thêm một tháng. Row invoice được khóa và trạng thái PAID bảo đảm callback IPN/browser lặp không cộng kỳ hai lần.

### Quản lý module

```text
GET  /api/subscription/addons
POST /api/subscription/addons/talent/trial
POST /api/subscription/addons/{addonCode}/cancel
```

Các thao tác thay đổi billing chỉ dành cho root `CENTER`/`COMPLEX`. Chi nhánh vẫn đọc và sử dụng entitlement được kế thừa.

## 4. Backend gates

Website:

- `CustomDomainServiceImpl` yêu cầu entitlement Website;
- Hyper License được tính là included;
- Professional chưa mua hoặc đã hết kỳ bị backend chặn, không chỉ ẩn nút frontend.

Talent:

- tạo/sửa/publish Job Post;
- ứng viên nộp hồ sơ;
- chuyển stage, bulk stage, viewed và hire;
- tạo/cập nhật phỏng vấn;
- luồng tuyển giáo viên hiện có.

Các màn đọc/lịch sử được giữ để khách không mất khả năng xem dữ liệu cũ. `PlanUsageResponse.allowRecruitment` và `allowCustomDomain` phản ánh entitlement thực tế.

## 5. Migration khách hàng hiện tại

Migration backfill Talent `GRANDFATHERED + TRIALING` trong 12 tháng cho root tenant Professional/Hyper đang hoạt động. Không tự ghi consent thay khách hàng cũ. Khi hết kỳ miễn phí, khách phải tạo checkout và xác nhận thanh toán.

## 6. Frontend đã triển khai

- Pricing builder có toggle Website, Talent và đọc giá từ backend.
- Website cộng đúng vào estimate tháng/năm; Talent hiện 0đ cho 12 tháng đầu.
- Badge giảm giá tổng dùng tỷ lệ hiệu dụng khi gói nền và Website có mức giảm khác nhau.
- Deep link giữ lựa chọn module sang dashboard.
- Checkout hiển thị từng module, yêu cầu tick disclosure Talent và lưu consent ở invoice.
- Dashboard hiển thị giá niêm yết/net, trạng thái, ngày hết hạn, mua/gia hạn và hủy cuối kỳ.
- Callback frontend nhận thêm order prefix `ADD`.

## 7. Lỗi phát hiện trong vòng review cuối

Đã sửa trước khi commit:

1. Chi nhánh có thể gọi service để kích hoạt/hủy entitlement trên root: đã chặn ở controller và service; chỉ root Center/Complex quản lý billing.
2. Badge giảm giá trên pricing có thể hiển thị sai khi gói nền và Website cùng được giảm với tỷ lệ khác nhau: đã đổi sang tỷ lệ giảm hiệu dụng của tổng estimate.
3. Bổ sung test chống regression cho kế thừa entitlement, cấm chi nhánh quản lý billing và cấm loại tài khoản ngoài Center/Complex mua module.
4. Consent Talent có thể thiếu/sai `termsVersion`: backend giờ từ chối trước checkout; frontend đọc version hiện hành từ catalog thay vì hardcode.

## 8. Việc chưa có trong MVP

- Auto-charge hàng tháng và lưu payment method.
- Retry/dunning khi thanh toán thất bại.
- Job tự sinh renewal invoice/link và email nhắc hạn 30/7/1 ngày.
- Grace period, proration và refund tự động.
- Tự tháo domain mapping khỏi edge khi entitlement hết hạn; hiện tại backend khóa thao tác quản lý, phần deprovision chủ động nên làm cùng phase renewal để có grace period rõ ràng.

## 9. Checklist phát hành

- [x] Catalog giá server-side.
- [x] Entitlement theo root tenant.
- [x] Trial Talent một lần 12 tháng.
- [x] Consent/version snapshot.
- [x] Checkout riêng và bundle với checkout Professional.
- [x] Backend gates Website/Talent.
- [x] Backfill khách Talent hiện tại.
- [x] UI pricing, checkout và dashboard.
- [x] Kiểm tra typecheck/build frontend và test backend tại local.
- [x] Review phân quyền root/branch ở service và unit test.
- [ ] Chạy migration trên staging snapshot.
- [ ] Test VNPAY SIT cho prefix `ADD`.
- [ ] QA IPN và browser return chạy đồng thời.
- [ ] QA role Center/Complex/Partner/Accountant trên staging.
- [ ] Thiết kế job renewal và email nhắc hạn trước khi cohort trial đầu tiên hết hạn.

## 10. Tiêu chí nghiệm thu MVP

1. Visitor thấy đúng giá 750.000đ/$29 và giá gốc 1.500.000đ/$58.
2. Professional mua Website thì custom-domain API mở; chưa mua thì backend chặn.
3. Hyper License dùng Website không cần mua module.
4. Talent trial bắt đầu một lần và hết đúng sau 12 tháng.
5. Chi nhánh dùng quyền từ root nhưng không quản lý billing.
6. Không bypass Talent/Website bằng API trực tiếp.
7. Checkout Professional thu Website nhưng không thu Talent trong trial.
8. Callback lặp không cấp quyền/cộng kỳ hai lần.
9. Khách Talent cũ không bị khóa ngay sau migration.
10. Website không dùng wording auto-charge khi payment stack chưa hỗ trợ recurring.
