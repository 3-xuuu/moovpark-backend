package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Online payment (PayOS) cho GuestOrder — mirror
 * RegistrationServiceImplPaymentIntentTest. Trọng tâm: guard PENDING-only +
 * VND-only, idempotency + amount-mismatch trong applyOnlinePayment, thứ tự
 * lock (intent trước, order sau).
 */
class GuestOrderServiceImplPaymentIntentTest {

    private GuestOrderRepository orderRepository;
    private MoovPassKeyRepository keyRepository;
    private QRCodeService qrCodeService;
    private EmailService emailService;
    private TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private TuitionPaymentGatewayResolver tuitionGatewayResolver;

    private GuestOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        orderRepository = mock(GuestOrderRepository.class);
        keyRepository = mock(MoovPassKeyRepository.class);
        qrCodeService = mock(QRCodeService.class);
        emailService = mock(EmailService.class);
        tuitionPaymentIntentRepository = mock(TuitionPaymentIntentRepository.class);
        tuitionGatewayResolver = mock(TuitionPaymentGatewayResolver.class);

        service = new GuestOrderServiceImpl(
                orderRepository,
                mock(PartnerRepository.class),
                mock(CenterKeyConfigRepository.class),
                keyRepository,
                qrCodeService,
                emailService,
                tuitionPaymentIntentRepository,
                tuitionGatewayResolver);

        when(qrCodeService.generateQrCode(anyString())).thenReturn("qr-data");
    }

    private GuestOrder pendingOrder(Integer id, String currency) {
        return GuestOrder.builder()
                .id(id).orderCode("MOOV-1-00001").partnerId(1)
                .guestName("Guest").guestPhone("0900000000").guestEmail("guest@example.com")
                .passType(1).quantity(1)
                .unitPrice(BigDecimal.valueOf(200_000)).totalAmount(BigDecimal.valueOf(200_000))
                .currencyCode(currency)
                .status(GuestOrderStatus.PENDING)
                .build();
    }

    // ── createPaymentIntent ─────────────────────────────────────────────

    @Test
    void createPaymentIntent_rejectsWhenOrderNotPending() {
        var order = pendingOrder(1, "VND");
        order.setStatus(GuestOrderStatus.CONFIRMED);
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.createPaymentIntent(1)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionGatewayResolver);
    }

    @Test
    void createPaymentIntent_rejectsNonVndCurrency() {
        var order = pendingOrder(1, "SGD");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.createPaymentIntent(1)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionGatewayResolver);
    }

    @Test
    void createPaymentIntent_savesIntentThenUsesItsIdAsOrderCode() {
        var order = pendingOrder(1, "VND");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(555L);
                    return i;
                });

        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of("clientId", "c");
        when(tuitionGatewayResolver.resolveFor(1)).thenReturn(new Resolved(gateway, creds));
        when(gateway.createCheckout(any(), eq(creds)))
                .thenReturn(new TuitionCheckoutResult("https://payos/checkout/555", "qr-data", 555L, "link-1"));

        var result = service.createPaymentIntent(1);

        assertThat(result.intentId()).isEqualTo(555L);
        assertThat(result.checkoutUrl()).isEqualTo("https://payos/checkout/555");

        var captor = org.mockito.ArgumentCaptor.forClass(
                com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest.class);
        verify(gateway).createCheckout(captor.capture(), eq(creds));
        assertThat(captor.getValue().orderCode()).isEqualTo(555L);
        assertThat(captor.getValue().amount()).isEqualTo(200_000L);
    }

    // ── applyOnlinePayment ──────────────────────────────────────────────

    @Test
    void applyOnlinePayment_alreadyPaid_isIdempotent_returnsTrue_noDoubleApply() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PAID)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "txn1", "PAYOS");

        assertThat(applied).isTrue();
        verifyNoInteractions(orderRepository);
    }

    @Test
    void applyOnlinePayment_amountMismatch_returnsFalse() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(555L, 199_999L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(orderRepository);
    }

    @Test
    void applyOnlinePayment_orderAlreadyConfirmed_returnsFalse_skipsDoubleIssue() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        var order = pendingOrder(1, "VND");
        order.setStatus(GuestOrderStatus.CONFIRMED); // admin đã confirm tay trước
        when(orderRepository.findByIdForUpdate(1)).thenReturn(Optional.of(order));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(keyRepository);
    }

    @Test
    void applyOnlinePayment_success_locksIntentBeforeOrder_thenConfirmsAndIssuesKeys() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        var order = pendingOrder(1, "VND");
        when(orderRepository.findByIdForUpdate(1)).thenReturn(Optional.of(order));
        when(keyRepository.existsByKeyCode(anyString())).thenReturn(false);
        when(keyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "FT001", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(order.getStatus()).isEqualTo(GuestOrderStatus.CONFIRMED);
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
        assertThat(intent.getPaidTransactionId()).isEqualTo("FT001");

        InOrder inOrder = inOrder(tuitionPaymentIntentRepository, orderRepository);
        inOrder.verify(tuitionPaymentIntentRepository).findByIdForUpdate(555L);
        inOrder.verify(orderRepository).findByIdForUpdate(1);

        verify(keyRepository, times(1)).save(any());
        verify(emailService).sendEmail(eq("guest@example.com"), anyString(), anyString());
        verify(tuitionPaymentIntentRepository).save(intent);
    }
}
