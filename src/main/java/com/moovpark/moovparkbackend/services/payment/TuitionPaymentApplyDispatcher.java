package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import com.moovpark.moovparkbackend.services.UnappliedPaymentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * TuitionPaymentApplyDispatcher — webhook (PayOsGateway đã verify chữ ký)
 * chỉ biết {@code orderCode} (= TuitionPaymentIntent.id), KHÔNG biết đơn đó
 * thuộc Registration hay GuestOrder. Dispatcher đọc {@code sourceType} của
 * intent rồi route tới đúng {@link TuitionPaymentApplier} — controller không
 * cần biết/inject nhiều service cụ thể.
 *
 * WHY 1 read KHÔNG lock ở đây rồi applier tự lock lại (2 lần đọc DB)?
 * -> Lock (SELECT ... FOR UPDATE) phải là lần chạm DB ĐẦU TIÊN tới row trong
 *    transaction đó (xem RegistrationRequestRepository.findByIdForUpdate
 *    javadoc — L1 cache trả bản cũ nếu có 1 read không-lock chạy trước CÙNG
 *    transaction). Dispatcher và applier chạy trong 2 transaction/method
 *    riêng (@Transactional trên applyOnlinePayment của applier, không phải
 *    ở đây) nên đọc trước ở đây KHÔNG vi phạm quy tắc đó — chỉ để biết route
 *    đi đâu, applier tự mở transaction + lock lại từ đầu.
 */
@Component
@Slf4j
public class TuitionPaymentApplyDispatcher {

    private final Map<TuitionPaymentSourceType, TuitionPaymentApplier> appliers;
    private final TuitionPaymentIntentRepository intentRepository;
    private final UnappliedPaymentService unappliedPaymentService;
    private final TuitionCreditHoldService creditHolds;

    public TuitionPaymentApplyDispatcher(List<TuitionPaymentApplier> implementations,
                                          TuitionPaymentIntentRepository intentRepository,
                                          UnappliedPaymentService unappliedPaymentService,
                                          TuitionCreditHoldService creditHolds) {
        this.appliers = implementations.stream()
                .collect(Collectors.toMap(TuitionPaymentApplier::sourceType, Function.identity()));
        this.intentRepository = intentRepository;
        this.unappliedPaymentService = unappliedPaymentService;
        this.creditHolds = creditHolds;
        log.info("Registered tuition payment appliers: {}", appliers.keySet());
    }

    /**
     * Cổng báo giao dịch LỖI hoặc khách HUỶ (IPN FAILED/CANCELLED): trả lại credit đang giữ và đóng intent PENDING thành FAILED để app hiện "thanh toán thất bại" và cho
     * thử lại (TC-C-09). Chỉ đụng intent còn PENDING — PAID/CANCELLED giữ nguyên, nên IPN lỗi đến muộn không ghi đè
     * giao dịch đã thành công. Nuốt mọi lỗi: webhook phải luôn trả 200.
     */
    @org.springframework.transaction.annotation.Transactional
    public void markFailed(Long intentId) {
        try {
            intentRepository.findById(intentId)
                    .filter(i -> i.getStatus() == com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus.PENDING)
                    .ifPresent(i -> {
                        i.setStatus(com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus.FAILED);
                        intentRepository.save(i);
                        creditHolds.release(intentId);
                    });
        } catch (RuntimeException ex) {
            log.error("TuitionPaymentApplyDispatcher: không đánh dấu FAILED được intent={}: {}", intentId, ex.getMessage(), ex);
        }
    }

    /** Why a verified SUCCESS IPN could not be applied; maps to VNPAY IPN codes 01 / 04 / 02. */
    public enum UnappliedReason { ORDER_NOT_FOUND, AMOUNT_MISMATCH, ALREADY_PROCESSED }

    /**
     * Classifies a SUCCESS notification that {@link #apply} returned false for, so the VNPAY IPN answers
     * 01 (order not found) / 04 (invalid amount) / 02 (already confirmed or no longer payable) per spec 2.1.0
     * instead of 02 for everything (TC-J-304).
     */
    public UnappliedReason classifyUnapplied(Long intentId, long paidAmount) {
        TuitionPaymentIntent intent = intentRepository.findById(intentId).orElse(null);
        if (intent == null) {
            return UnappliedReason.ORDER_NOT_FOUND;
        }
        if (intent.getAmount() != null
                && intent.getAmount().compareTo(java.math.BigDecimal.valueOf(paidAmount)) != 0) {
            return UnappliedReason.AMOUNT_MISMATCH;
        }
        return UnappliedReason.ALREADY_PROCESSED;
    }

    public boolean apply(Long intentId, long paidAmount, String transactionId, String provider) {
        TuitionPaymentSourceType sourceType = intentRepository.findById(intentId)
                .map(TuitionPaymentIntent::getSourceType)
                .orElse(null);
        if (sourceType == null) {
            log.warn("TuitionPaymentApplyDispatcher: intent not found id={}", intentId);
            return false;
        }
        TuitionPaymentApplier applier = appliers.get(sourceType);
        if (applier == null) {
            log.error("TuitionPaymentApplyDispatcher: no applier registered for sourceType={}", sourceType);
            return false;
        }
        boolean applied;
        try {
            applied = applier.applyOnlinePayment(intentId, paidAmount, transactionId, provider);
        } catch (RuntimeException failure) {
            // The applier transaction has rolled back. The gateway has already captured the money, so it
            // must reach accounting instead of only the error log; the webhook still returns 200 (P1-3).
            log.error("TuitionPaymentApplyDispatcher: applier failed for intent={}, txn={}", intentId, transactionId, failure);
            recordUnapplied(intentId, paidAmount, transactionId, provider);
            return false;
        }
        if (!applied) {
            recordUnapplied(intentId, paidAmount, transactionId, provider);
        }
        return applied;
    }

    /**
     * Vendor đã báo "trả thành công" mà applier không áp được (đơn đã xác nhận tay / đã huỷ / sai số tiền) →
     * tiền đang nằm ở cổng mà không có hoá đơn. Trước đây chỉ có một dòng log; giờ ghi sổ + báo kế toán.
     *
     * <p>Nuốt mọi lỗi: webhook phải luôn trả 200 (tránh retry storm) nên ghi sổ hỏng không được làm hỏng đường này.</p>
     */
    private void recordUnapplied(Long intentId, long paidAmount, String transactionId, String provider) {
        try {
            unappliedPaymentService.record(intentId, paidAmount, transactionId, provider);
        } catch (Exception ex) {
            log.error("TuitionPaymentApplyDispatcher: không ghi được khoản tiền chưa áp, intent={}, txn={}: {}",
                    intentId, transactionId, ex.getMessage(), ex);
        }
    }
}
