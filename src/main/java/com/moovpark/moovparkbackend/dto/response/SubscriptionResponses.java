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
            List<PlanInfo> plans,
            /** true = user có quyền mua gói (CENTER); false = sub-partner kế thừa */
            boolean canPurchase,
            /** Non-null khi sub-partner đang kế thừa gói từ 1 Center */
            Integer inheritedFromCenterId,
            String inheritedFromCenterName,
            /** ISO 3166-1 alpha-2 code from center's account (e.g. "VN", "SG") */
            String country
    ) {}

    /** URL checkout trả về cho client redirect. */
    public record CheckoutResult(
            String checkoutUrl,
            String orderId,
            String provider   // "vnpay" | "stripe"
    ) {}

    /**
     * Preview giá top-up — read-only, show user trước khi confirm.
     *
     * WHY embed cả 2 currency thay vì derive từ country?
     * -> Country đã biết từ Partner entity. Trả cả 2 giúp FE display "VND chính
     *    + SGD reference" hoặc ngược lại tùy locale. Total tính theo currency
     *    của Center country (VN → VND, khác → SGD).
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
            String currency,          // "VND" | "SGD"
            long totalAmount,         // = proratedTotalVnd nếu VND, ngược lại = proratedTotalSgdCents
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
            String status,       // "UPGRADED" | "ALREADY_PROCESSED" | "CANCELLED" | "FAILED" | "INVALID"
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
        public static CallbackResult invalid(String reason) {
            return new CallbackResult(false, "INVALID", reason, null, null);
        }
    }
}
