package com.moovpark.moovparkbackend.services.promo;

import com.moovpark.moovparkbackend.models.PromoCode;

/**
 * PromoService — validate & áp promo/voucher code vào 1 đơn.
 *
 * WHY tách khỏi SubscriptionService?
 * -> SubscriptionService lo tính giá GỐC của gói/top-up. PromoService chỉ nhận
 *    "đơn giá đã tính" + ngữ cảnh rồi quyết định giảm bao nhiêu. Tách giúp:
 *      - Test promo độc lập (không cần plan catalog).
 *      - Tái dùng cho cả UPGRADE lẫn TOP_UP cùng 1 logic.
 */
public interface PromoService {

    /**
     * Validate mã cho 1 đơn cụ thể. THROW {@link com.moovpark.moovparkbackend.exceptions.BusinessException}
     * nếu mã không hợp lệ / không đủ điều kiện (caller checkout sẽ để lỗi nổi lên
     * cho user thấy — KHÔNG âm thầm charge full price).
     *
     * @param code        mã user nhập (chưa normalize)
     * @param baseAmount  đơn giá đã tính, đơn vị nhỏ nhất theo currency
     * @param isVnd       true = VND, false = SGD cents
     * @param planCode    PlanType.name() (chỉ ý nghĩa với UPGRADE; null cho top-up)
     * @param period      "MONTHLY"|"YEARLY" (chỉ ý nghĩa với UPGRADE)
     * @param isTopup     true nếu là luồng top-up Partner slot
     * @param partnerId   khách đang mua — cần cho trần lượt/khách
     *                    ({@code maxRedemptionsPerPartner}). NULL = bỏ qua trần
     *                    này (không có ngữ cảnh khách, vd gọi từ luồng ẩn danh).
     */
    PromoApplication validateForCheckout(String code, long baseAmount, boolean isVnd,
                                         String planCode, String period, boolean isTopup,
                                         Integer partnerId);

    /**
     * Tăng lượt dùng khi đơn PAID — ATOMIC, idempotency do caller đảm bảo (chỉ gọi
     * 1 lần/đơn ở applyPaidInvoice). Không throw nếu hết lượt: tại thời điểm PAID
     * đơn đã chốt, ta KHÔNG huỷ giao dịch chỉ vì counter — chỉ log cảnh báo.
     */
    void confirmRedemption(Long promoCodeId);

    /** Kết quả áp mã thành công. */
    record PromoApplication(PromoCode promo, long discountAmount, long baseAmount, long finalAmount) {}
}
