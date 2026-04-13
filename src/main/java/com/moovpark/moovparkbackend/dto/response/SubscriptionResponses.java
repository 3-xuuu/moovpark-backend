package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Subscription module.
 */
public class SubscriptionResponses {

    /** Thông tin 1 gói dịch vụ (hiển thị bảng so sánh pricing). */
    public record PlanInfo(
            String name,
            String displayName,
            long priceVnd,
            long priceUsdCents,
            List<String> features,
            boolean current,
            boolean canUpgrade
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
            String inheritedFromCenterName
    ) {}

    /** URL checkout trả về cho client redirect. */
    public record CheckoutResult(
            String checkoutUrl,
            String orderId,
            String provider   // "vnpay" | "stripe"
    ) {}
}
