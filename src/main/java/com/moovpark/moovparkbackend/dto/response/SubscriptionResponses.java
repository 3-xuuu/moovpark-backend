package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Response DTOs cho Subscription module.
 */
public class SubscriptionResponses {

    /**
     * Thông tin 1 gói dịch vụ (hiển thị bảng so sánh pricing).
     *
     * WHY có cả monthly lẫn yearly price?
     * -> Frontend cần cả 2 để hiển thị toggle Monthly/Yearly mà không cần
     *    gọi API lại. yearlyPriceVnd/yearlyPriceSgdCents là tổng cho 12 tháng
     *    (đã áp discount), yearlySavingsPercent giúp UI hiển thị badge "Save X%".
     */
    public record PlanInfo(
            String name,
            String displayName,
            long priceVnd,
            long priceSgdCents,
            long yearlyPriceVnd,
            long yearlyPriceSgdCents,
            int yearlySavingsPercent,
            /** Phí cộng thêm cho mỗi trung tâm vượt minCenters (0 cho plan không multi-center). */
            long extraCenterPriceVnd,
            long extraCenterPriceSgdCents,
            /** Giá 1 block học viên mua thêm (đã áp promo). 0 = không bán block HS. */
            long studentBlockPriceVnd,
            long studentBlockPriceSgdCents,
            /** Số HS mỗi block + mỗi partner gồm sẵn (=500). */
            int studentsPerBlock,
            /** Số trung tâm tối thiểu đã bao gồm trong base price. */
            int minCenters,
            List<String> features,
            Map<String, List<String>> featuresI18n,
            boolean current,
            boolean canUpgrade,
            BigDecimal promoDiscountPercent
    ) {}

    /**
     * Danh sách tất cả gói + thông tin subscription hiện tại.
     *
     * WHY có inheritedFromCenterId + canPurchase?
     * -> Model hyper-licensing: chỉ CENTER được mua gói, các sub-partner
     *    kế thừa gói từ CENTER cha. Frontend dùng flag này để:
     *    - canPurchase=false → ẩn toàn bộ nút Upgrade
     *    - inheritedFromCenterName → hiển thị "Quản lý bởi [tên Center]"
     */
    public record SubscriptionOverview(
            String currentPlan,
            boolean isTrial,
            LocalDateTime trialEndDate,
            LocalDateTime subscriptionExpiry,
            /**
             * true = Trial đã hết hạn 1 năm, bị khoá read-only (chỉ xem/xuất, chặn
             * tạo/sửa/xoá — enforce ở {@link com.moovpark.moovparkbackend.security.TrialReadOnlyFilter}).
             * FE dùng để hiện banner + disable nút tạo mới thay vì để user bấm rồi
             * ăn lỗi 423 mới biết.
             */
            boolean trialLocked,
            List<PlanInfo> plans,
            /** true = user có quyền mua gói (CENTER); false = sub-partner kế thừa */
            boolean canPurchase,
            /** Non-null khi sub-partner đang kế thừa gói từ 1 Center */
            Integer inheritedFromCenterId,
            String inheritedFromCenterName,
            /** ISO 3166-1 alpha-2 code from center's account (e.g. "VN", "SG") */
            String country,
            /**
             * Tiền tệ THỰC THU qua cổng thanh toán — "VND" (VNPAY, khách VN) hoặc "USD"
             * (PayPal, khách quốc tế, từ 2026-10-07). Chỉ khi PayPal tắt thì khách quốc tế
             * mới bị thu VND qua VNPAY kèm {@code settlementRate}.
             *
             * <p><b>WHY FE cần biết?</b> Khách quốc tế thấy giá niêm yết $99 nhưng bị trừ
             * tiền bằng VND. Không nói trước là khiếu nại/chargeback. FE dùng cặp
             * {@code settlementCurrency} + {@code settlementRate} để hiện dòng
             * "Bạn sẽ được tính phí ₫2.574.000 (≈ $99, tỷ giá 26.000)" ngay ở màn xác nhận.</p>
             */
            String settlementCurrency,
            /**
             * Tỷ giá 1 đơn vị tiền NIÊM YẾT = ? {@code settlementCurrency}.
             * NULL khi không cần quy đổi (VN trả VND qua VNPAY, quốc tế trả USD qua PayPal).
             */
            BigDecimal settlementRate,
            /** Cổng sẽ thu tiền: "vnpay" | "paypal" — FE hiện nhãn/nút đúng cổng. */
            String paymentProvider
    ) {}

    /** URL checkout trả về cho client redirect. */
    public record CheckoutResult(
            String checkoutUrl,
            String orderId,
            String provider   // "vnpay" | "paypal" | "stripe"
    ) {}

    /**
     * Preview giá top-up — read-only, show user trước khi confirm.
     *
     * WHY vẫn embed cả VND lẫn USD thay vì chỉ trả đúng một cột theo country?
     * -> Country đã biết từ Partner entity, nhưng trả cả hai giúp FE hiển thị
     *    breakdown mà không phải đoán. Field `currency` + `totalAmount` mới là số
     *    THỰC SỰ user trả, resolve qua CurrencyResolver.resolveSubscriptionCurrency
     *    (VN → VND, còn lại → USD) — các field proratedTotal* và extraPartnerPrice*
     *    chỉ để hiển thị, không phải nguồn chân lý số tiền thu.
     *
     * <p>Tầng giá EUR đã bỏ 2026-09-07: cột DB còn nhưng không luồng nào đọc.</p>
     */
    public record TopUpPreview(
            int additionalPartners,
            int currentQuota,
            int newQuota,
            long daysRemaining,
            long totalDaysInPeriod,
            /** Đơn vị giá / partner / period (đã áp discount nếu có). */
            long extraPartnerPriceVndPerPeriod,
            long extraPartnerPriceSgdCentsPerPeriod,
            /** Prorated total — số tiền user thực sự trả. */
            long proratedTotalVnd,
            long proratedTotalSgdCents,
            String currency,          // "VND" | "USD" (legacy "SGD"/"EUR" cho invoice cũ)
            long totalAmount,         // = amount đúng theo currency ở trên
            String currentPlanName
    ) {}

    /**
     * Preview top-up block học viên — mỗi block 500 HS, prorate theo ngày còn lại.
     * Mirror {@link TopUpPreview} nhưng đơn vị là BLOCK HS thay vì partner slot.
     */
    public record StudentTopUpPreview(
            int additionalBlocks,
            int studentsPerBlock,
            int currentBlocks,
            int newBlocks,
            /** Trần HS hiện tại / sau khi mua thêm (gồm cả phần theo partner). */
            int currentStudentLimit,
            int newStudentLimit,
            long daysRemaining,
            long totalDaysInPeriod,
            /** Đơn giá 1 block / period (đã áp promo). */
            long blockPriceVndPerPeriod,
            long blockPriceSgdCentsPerPeriod,
            long proratedTotalVnd,
            long proratedTotalSgdCents,
            String currency,
            long totalAmount,
            String currentPlanName
    ) {}

    /**
     * Kết quả xử lý callback từ payment gateway.
     *
     * WHY dùng status enum-like string thay vì throw exception?
     * -> Callback endpoint cần trả về 200 OK cho gateway (để gateway không retry vô hạn).
     *    Status string giúp frontend biết chính xác case gì: success / cancelled /
     *    failed / already_processed / invalid — và hiển thị UI phù hợp.
     */
    public record CallbackResult(
            boolean success,
            // WHY status tách rạch ròi case business vs case giao thức?
            // -> Controller IPN (PaymentController.ipnVnPay) map status này 1-1 sang
            //    RspCode chuẩn VNPAY 2.1.0. Mỗi case phải DISTINCT để map đúng mã,
            //    nếu gộp (vd not-found chung với invalid-signature) thì SIT VNPAY rớt.
            //
            //    "UPGRADED"          → đã ghi nhận & nâng cấp        → RspCode 00
            //    "ALREADY_PROCESSED" → đơn đã confirm trước (idempotent) → 02
            //    "NOT_FOUND"         → orderId không tồn tại         → 01
            //    "AMOUNT_INVALID"    → chữ ký đúng nhưng sai số tiền → 04
            //    "INVALID"           → sai chữ ký HMAC (VNPAY)       → 97
            //                          hoặc "chưa xác định được kết cục, giữ
            //                          nguyên invoice" (Stripe: session còn
            //                          "open") — mapping RspCode 97 chỉ áp dụng
            //                          nhánh VNPAY, Stripe không đi qua ipnVnPay.
            //    "CANCELLED"/"FAILED"→ GD fail thật, đã ghi nhận IPN → 00
            String status,
            String message,
            String orderId,
            String planName      // null nếu không thành công
    ) {
        public static CallbackResult upgraded(String orderId, String planName) {
            return new CallbackResult(true, "UPGRADED", "Plan upgraded successfully", orderId, planName);
        }
        public static CallbackResult alreadyProcessed(String orderId, String planName) {
            return new CallbackResult(true, "ALREADY_PROCESSED", "Invoice already processed", orderId, planName);
        }
        public static CallbackResult cancelled(String orderId) {
            return new CallbackResult(false, "CANCELLED", "Payment cancelled by user", orderId, null);
        }
        public static CallbackResult failed(String orderId, String reason) {
            return new CallbackResult(false, "FAILED", reason, orderId, null);
        }
        /**
         * Đơn không tồn tại trong DB. VNPAY spec: RspCode 01 ("Order not Found").
         * WHY tách khỏi invalid()? -> invalid() = sai chữ ký (97). Gộp 2 cái thì
         * không thể trả đúng 01 cho VNPAY → fail kịch bản "order not found" của SIT.
         */
        public static CallbackResult notFound(String orderId) {
            return new CallbackResult(false, "NOT_FOUND", "Order not found: " + orderId, orderId, null);
        }
        /**
         * Chữ ký hợp lệ nhưng số tiền không khớp invoice. VNPAY spec: RspCode 04.
         * Đây là class attack riêng (amount tampering) — phải từ chối confirm.
         */
        public static CallbackResult amountInvalid(String orderId, long expected, long paid) {
            return new CallbackResult(false, "AMOUNT_INVALID",
                    "Invalid amount: expected=" + expected + ", paid=" + paid, orderId, null);
        }
        public static CallbackResult invalid(String reason) {
            return new CallbackResult(false, "INVALID", reason, null, null);
        }
    }

    /** Result of scheduling a downgrade; takes effect at {@code effectiveAt}, not immediately. */
    public record DowngradeScheduled(String targetPlan, java.time.Instant effectiveAt, String warning) {}
}
