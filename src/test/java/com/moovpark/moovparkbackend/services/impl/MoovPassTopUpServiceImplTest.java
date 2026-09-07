package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: nhánh ÁP TIỀN của top-up tự phục vụ — cộng đúng số buổi, idempotent
 * với webhook retry, và không cộng gì khi số tiền không khớp.
 *
 * <p>Phần báo giá (quote) chỉ là tra bảng giá nên để test tay; phần này là chỗ
 * sai một lần thì thẻ được cộng buổi mà tiền chưa về, hoặc ngược lại.</p>
 */
class MoovPassTopUpServiceImplTest {

    private static final int KEY_ID = 77;
    private static final long INTENT_ID = 501L;

    private MoovPassKeyRepository keyRepository;
    private PartnerRepository partnerRepository;
    private CenterKeyConfigRepository keyConfigRepository;
    private TuitionPaymentIntentRepository intentRepository;
    private TuitionPaymentGatewayResolver gatewayResolver;
    private RevenueLedgerService revenueLedgerService;
    private InvoiceRepository invoiceRepository;

    private MoovPassTopUpServiceImpl service;

    @BeforeEach
    void setUp() {
        keyRepository = mock(MoovPassKeyRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        keyConfigRepository = mock(CenterKeyConfigRepository.class);
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        gatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        revenueLedgerService = mock(RevenueLedgerService.class);
        invoiceRepository = mock(InvoiceRepository.class);

        // Gateway thật (luật mặc định: VND, quy đổi nguyên đồng) — stub cứng
        // toVendorAmount thì test chỉ còn kiểm tra chính cái stub.
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gateway.toVendorAmount(any(), any())).thenCallRealMethod();
        when(gatewayResolver.gatewayFor(any())).thenReturn(gateway);

        service = new MoovPassTopUpServiceImpl(
                keyRepository, partnerRepository, keyConfigRepository, intentRepository,
                gatewayResolver, revenueLedgerService, invoiceRepository);

        when(keyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(intentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void sourceType_isMoovPassTopUp() {
        assertThat(service.sourceType()).isEqualTo(TuitionPaymentSourceType.MOOVPASS_TOPUP);
    }

    @Test
    void applyOnlinePayment_success_addsSessionsAndRecordsLedgerAndInvoice() {
        MoovPassKey key = sessionPassKey(4);
        when(intentRepository.findByIdForUpdate(INTENT_ID))
                .thenReturn(Optional.of(pendingIntent(5, new BigDecimal("500000"))));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 500_000L, "FT123", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(key.getRemainingSessions()).isEqualTo(9); // 4 + 5
        verify(revenueLedgerService).recordMoovPassTopUp(eq(key), eq(new BigDecimal("500000")), anyString());

        var invoiceCaptor = org.mockito.ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());
        // Bằng chứng thanh toán là cặp provider + mã giao dịch, KHÔNG phải ảnh chứng từ.
        assertThat(invoiceCaptor.getValue().getPaymentProvider()).isEqualTo("PAYOS");
        assertThat(invoiceCaptor.getValue().getPaymentReference()).isEqualTo("FT123");
        assertThat(invoiceCaptor.getValue().getMoovPassKeyId()).isEqualTo(KEY_ID);
    }

    @Test
    void applyOnlinePayment_alreadyPaid_isIdempotent_doesNotAddSessionsTwice() {
        // Webhook retry là chuyện bình thường — cộng buổi lần hai là tặng không.
        var intent = pendingIntent(5, new BigDecimal("500000"));
        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 500_000L, "FT123", "PAYOS");

        assertThat(applied).isTrue();
        verify(keyRepository, never()).save(any());
        verify(revenueLedgerService, never()).recordMoovPassTopUp(any(), any(), anyString());
    }

    @Test
    void applyOnlinePayment_amountMismatch_addsNothing() {
        MoovPassKey key = sessionPassKey(4);
        when(intentRepository.findByIdForUpdate(INTENT_ID))
                .thenReturn(Optional.of(pendingIntent(5, new BigDecimal("500000"))));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 400_000L, "FT123", "PAYOS");

        assertThat(applied).isFalse();
        assertThat(key.getRemainingSessions()).isEqualTo(4);
        verify(keyRepository, never()).save(any());
    }

    @Test
    void applyOnlinePayment_cancelledIntent_isRejected() {
        var intent = pendingIntent(5, new BigDecimal("500000"));
        intent.setStatus(TuitionPaymentIntentStatus.CANCELLED);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(intent));

        assertThat(service.applyOnlinePayment(INTENT_ID, 500_000L, "FT123", "PAYOS")).isFalse();
        verify(keyRepository, never()).save(any());
    }

    /**
     * Số buổi PHẢI đọc từ intent, không suy ngược từ số tiền. Intent thiếu số buổi là
     * dữ liệu hỏng — thà không cộng gì còn hơn đoán, vì đoán sai là cộng nhầm buổi.
     */
    @Test
    void applyOnlinePayment_intentMissingSessions_addsNothing() {
        MoovPassKey key = sessionPassKey(4);
        var intent = pendingIntent(5, new BigDecimal("500000"));
        intent.setSessions(null);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(intent));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));

        assertThat(service.applyOnlinePayment(INTENT_ID, 500_000L, "FT123", "PAYOS")).isFalse();
        assertThat(key.getRemainingSessions()).isEqualTo(4);
    }

    @Test
    void applyOnlinePayment_keyDeletedMeanwhile_returnsFalse() {
        when(intentRepository.findByIdForUpdate(INTENT_ID))
                .thenReturn(Optional.of(pendingIntent(5, new BigDecimal("500000"))));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.empty());

        assertThat(service.applyOnlinePayment(INTENT_ID, 500_000L, "FT123", "PAYOS")).isFalse();
    }

    // ── quote ─────────────────────────────────────────────────────────

    @Test
    void quote_nonSessionPass_isUnavailableWithReason() {
        MoovPassKey key = sessionPassKey(0);
        key.setPassType(1); // Entry pass
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));

        var q = service.quote(KEY_ID, 900);

        assertThat(q.available()).isFalse();
        assertThat(q.reason()).isNotBlank();
    }

    @Test
    void quote_centerHasNoPricePerSession_isUnavailable() {
        MoovPassKey key = sessionPassKey(2);
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));
        when(partnerRepository.findById(11))
                .thenReturn(Optional.of(Partner.builder().id(11).build()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(CenterKeyConfig.builder().pricePerSession(null).build()));

        var q = service.quote(KEY_ID, 900);

        assertThat(q.available()).isFalse();
        assertThat(q.remainingSessions()).isEqualTo(2);
    }

    // ── helpers ───────────────────────────────────────────────────────

    private MoovPassKey sessionPassKey(int remaining) {
        MoovPassKey key = new MoovPassKey();
        key.setId(KEY_ID);
        key.setParentId(900);
        key.setPartnerId(11);
        key.setPassType(3);
        key.setTotalSessions(remaining);
        key.setRemainingSessions(remaining);
        return key;
    }

    private TuitionPaymentIntent pendingIntent(int sessions, BigDecimal amount) {
        return TuitionPaymentIntent.builder()
                .id(INTENT_ID)
                .sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP)
                .sourceRefId(KEY_ID)
                .partnerId(11)
                .provider(TuitionPaymentProvider.PAYOS)
                .amount(amount)
                .currencyCode("VND")
                .sessions(sessions)
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
    }
}
