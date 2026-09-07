package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * ManualPaymentApplyDispatcher — mirror {@link TuitionPaymentApplyDispatcher}
 * nhưng route theo {@code ManualPaymentProof.sourceType} thay vì đọc từ
 * {@code TuitionPaymentIntent} (luồng tay không có intent nào). Caller
 * (ManualPaymentProofServiceImpl.confirm) đã tự khoá proof trước khi gọi vào
 * đây, nên dispatcher này không cần lo transaction/lock.
 */
@Component
@Slf4j
public class ManualPaymentApplyDispatcher {

    private final Map<TuitionPaymentSourceType, ManualPaymentApplier> appliers;

    public ManualPaymentApplyDispatcher(List<ManualPaymentApplier> implementations) {
        this.appliers = implementations.stream()
                .collect(Collectors.toMap(ManualPaymentApplier::sourceType, Function.identity()));
        log.info("Registered manual payment appliers: {}", appliers.keySet());
    }

    public boolean apply(ManualPaymentProof proof) {
        ManualPaymentApplier applier = appliers.get(proof.getSourceType());
        if (applier == null) {
            log.error("ManualPaymentApplyDispatcher: no applier registered for sourceType={}", proof.getSourceType());
            return false;
        }
        return applier.applyManualPayment(proof.getSourceRefId(), proof);
    }
}
