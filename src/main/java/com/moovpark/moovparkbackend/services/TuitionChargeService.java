package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.TuitionChargeForParentResponse;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * TuitionChargeService — khoản học phí thật phụ huynh phải trả, sinh từ 1
 * {@code TuitionPlan} lúc staff duyệt đăng ký (Pha 2, docs/TUITION_PLAN.md).
 * Khác {@code RegistrationService.createPaymentIntent} (staff gõ tay số
 * tiền): amount ở đây LUÔN tính từ plan, phụ huynh tự khởi tạo thanh toán.
 */
public interface TuitionChargeService {

    /**
     * Staff duyệt xong (registration đã PAID) → chọn gói → sinh charge DUE.
     * Idempotent theo registration: đã có charge active (khác CANCELLED) →
     * throw, không tạo dòng 2.
     *
     * @param caller ROLE-AUDIT P0-11 (Đợt D): nhân viên giảm giá tối đa
     *               {@link com.moovpark.moovparkbackend.models.FinanceSettings
     *               #effectiveMaxDiscountPercentForStaff()}% so với giá gói, bắt buộc lý
     *               do; vượt trần chỉ chủ trường làm được (không giới hạn).
     */
    TuitionCharge generateForRegistration(Integer registrationRequestId, Integer partnerId,
                                          Integer tuitionPlanId, BigDecimal discountAmount, String discountReason,
                                          User caller);

    /** Khoản DUE của các con thuộc 1 phụ huynh — màn "Học phí" trên app. */
    List<TuitionChargeForParentResponse> listDueForParent(Integer parentId);

    /** Các khoản đã trả của phụ huynh (mới nhất trước) — để app tải biên lai. */
    List<TuitionChargeForParentResponse> listPaidForParent(Integer parentId);

    /**
     * Id hoá đơn của khoản ĐÃ TRẢ thuộc phụ huynh này (TC-C-09).
     *
     * @throws com.moovpark.moovparkbackend.exceptions.BusinessException khoản chưa trả
     * @throws com.moovpark.moovparkbackend.exceptions.ForbiddenException khoản ngoài phạm vi người gọi
     */
    Integer paidInvoiceIdForParent(Integer chargeId, Integer parentId);

    /** 1 khoản bất kỳ (mọi trạng thái) — app poll sau khi mở checkoutUrl. */
    TuitionChargeForParentResponse getForParent(Integer chargeId, Integer parentId);

    /**
     * PH tự khởi tạo link thanh toán — amount LUÔN lấy từ
     * {@code charge.totalAmount}, KHÔNG BAO GIỜ nhận từ request. Dedupe: đã
     * có intent PENDING chưa hết hạn cùng amount → trả lại checkoutUrl cũ.
     */
    PaymentIntentResponse createPaymentIntentForParent(Integer chargeId, Integer parentId);

    record OnlineMixedRequest(@NotNull @DecimalMin(value="0",inclusive=false)
                              @Digits(integer=16,fraction=2) BigDecimal creditAmount) {}

    /** Reserve credit and create an online checkout for the positive remainder. */
    PaymentIntentResponse createMixedPaymentIntentForParent(Integer chargeId,Integer parentId,
                                                             Integer actorUserId,OnlineMixedRequest request);
}
