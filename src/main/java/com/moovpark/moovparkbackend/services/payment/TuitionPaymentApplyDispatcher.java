package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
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

    public TuitionPaymentApplyDispatcher(List<TuitionPaymentApplier> implementations,
                                          TuitionPaymentIntentRepository intentRepository) {
        this.appliers = implementations.stream()
                .collect(Collectors.toMap(TuitionPaymentApplier::sourceType, Function.identity()));
        this.intentRepository = intentRepository;
        log.info("Registered tuition payment appliers: {}", appliers.keySet());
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
        return applier.applyOnlinePayment(intentId, paidAmount, transactionId, provider);
    }
}
