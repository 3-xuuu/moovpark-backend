package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * L5: đơn ghi sẵn merchant đã tạo link → đối soát phải tra ĐÚNG merchant đó, kể cả khi
 * root đã đổi uỷ quyền của chi nhánh sau lúc tạo link (luật định tuyến hiện tại sẽ trỏ
 * sang merchant khác, vendor trả "không tìm thấy" và đơn đã trả tiền bị treo).
 */
class TuitionReconciliationJobTest {

    private TuitionPaymentIntentRepository intentRepository;
    private TuitionPaymentGatewayResolver gatewayResolver;
    private TuitionPaymentApplyDispatcher applyDispatcher;
    private TuitionPaymentGateway gateway;
    private TuitionReconciliationJob job;

    @BeforeEach
    void setUp() {
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        gatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        applyDispatcher = mock(TuitionPaymentApplyDispatcher.class);
        gateway = mock(TuitionPaymentGateway.class);
        when(gateway.provider()).thenReturn(TuitionPaymentProvider.PAYOS);
        when(gateway.queryPaymentLink(any(), any(), any(), any()))
                .thenReturn(PaymentVerification.success("1", "tx1", 500_000L, "00"));
        job = new TuitionReconciliationJob(intentRepository, gatewayResolver, applyDispatcher,
                mock(PaymentAuditLogger.class));
        ReflectionTestUtils.setField(job, "enabled", true);
        ReflectionTestUtils.setField(job, "minAgeMinutes", 20);
        ReflectionTestUtils.setField(job, "maxAgeHours", 24);
    }

    @Test
    void intentWithRecordedMerchant_isQueriedAgainstThatMerchant() {
        when(intentRepository.findStalePending(any(), any())).thenReturn(List.of(intent(7)));
        when(gatewayResolver.resolveForWebhook(7)).thenReturn(new Resolved(gateway, Map.of(), 7));

        job.reconcileStalePending();

        verify(gatewayResolver).resolveForWebhook(7);
        verify(gatewayResolver, never()).resolveFor(anyInt());
        verify(applyDispatcher).apply(1L, 500_000L, "tx1", "PAYOS");
    }

    @Test
    void legacyIntentWithoutMerchant_fallsBackToCurrentRouting() {
        when(intentRepository.findStalePending(any(), any())).thenReturn(List.of(intent(null)));
        // TC-E-12: reconcile always uses the verification path (keeps credentials of a
        // disconnected gateway), also for legacy intents without a recorded merchant.
        when(gatewayResolver.resolveForWebhook(100)).thenReturn(new Resolved(gateway, Map.of()));

        job.reconcileStalePending();

        verify(gatewayResolver).resolveForWebhook(100);
        verify(gatewayResolver, never()).resolveFor(anyInt());
    }

    private static TuitionPaymentIntent intent(Integer gatewayPartnerId) {
        return TuitionPaymentIntent.builder()
                .id(1L)
                .partnerId(100)
                .gatewayPartnerId(gatewayPartnerId)
                .provider(TuitionPaymentProvider.PAYOS)
                .amount(new BigDecimal("500000"))
                .status(TuitionPaymentIntentStatus.PENDING)
                .createdAt(LocalDateTime.now().minusHours(1))
                .build();
    }
}
