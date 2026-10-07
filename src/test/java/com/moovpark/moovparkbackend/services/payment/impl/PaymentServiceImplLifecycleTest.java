package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.*;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Vòng đời đơn PayPal ngoài luồng trả tiền chính: chặn token rác trước khi gọi PayPal,
 * không capture đơn đã đóng, đóng đơn bỏ dở, hoàn tiền, cổng đổi giữa chừng.
 */
class PaymentServiceImplLifecycleTest {

    private static final String ORDER = "SUB000042abcd1234";

    private SubscriptionService subscriptionService;
    private PaymentGatewayResolver gatewayResolver;
    private InvoiceSubscriptionRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private PaymentGateway paypal;
    private PaymentServiceImpl service;

    @BeforeEach
    void setUp() {
        subscriptionService = mock(SubscriptionService.class);
        gatewayResolver = mock(PaymentGatewayResolver.class);
        invoiceRepository = mock(InvoiceSubscriptionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        service = new PaymentServiceImpl(subscriptionService, gatewayResolver, invoiceRepository,
                partnerRepository, mock(PaymentAuditLogger.class), mock(SettlementConverter.class));
        paypal = mock(PaymentGateway.class, withSettings().extraInterfaces(TransactionQueryable.class));
        when(paypal.provider()).thenReturn(PaymentProvider.PAYPAL);
        when(gatewayResolver.resolve(PaymentProvider.PAYPAL)).thenReturn(paypal);
    }

    private InvoiceSubscription invoice(String status, String paypalOrderId) {
        InvoiceSubscription inv = InvoiceSubscription.builder().orderId(ORDER).partnerId(42)
                .paymentProvider("PAYPAL").paymentStatus(status).stripeSessionId(paypalOrderId)
                .totalAmount(BigDecimal.valueOf(9900)).currency("USD").planName("Professional")
                .createdAt(LocalDateTime.now().minusDays(2)).build();
        when(invoiceRepository.findByOrderId(ORDER)).thenReturn(Optional.of(inv));
        when(invoiceRepository.findByOrderIdForUpdate(ORDER)).thenReturn(Optional.of(inv));
        if (paypalOrderId != null) {
            when(invoiceRepository.findFirstByStripeSessionId(paypalOrderId)).thenReturn(Optional.of(inv));
        }
        return inv;
    }

    private void payPalQueryReturns(PaymentVerification v) {
        when(((TransactionQueryable) paypal).queryTransaction(eq(ORDER), any(), any(), any())).thenReturn(v);
    }

    // ─────────────── chặn sớm callback PayPal ───────────────

    @Test
    void unknownTokenNeverCallsPayPal() {
        var result = service.handleCallback(PaymentProvider.PAYPAL, Map.of("token", "FAKE123"));

        assertThat(result.status()).isEqualTo("NOT_FOUND");
        verifyNoInteractions(paypal);
    }

    @Test
    void paidOrderShortCircuitsWithoutCallingPayPal() {
        invoice("PAID", "PP1");

        var result = service.handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1"));

        assertThat(result.status()).isEqualTo("ALREADY_PROCESSED");
        verify(paypal, never()).verifyCallback(any());
    }

    @Test
    void expiredOrderIsNeverCaptured() {
        // Khách approve link cũ sau khi job đóng đơn → KHÔNG được capture (không trừ tiền).
        invoice("EXPIRED", "PP1");

        var result = service.handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1"));

        assertThat(result.status()).isEqualTo("FAILED");
        verify(paypal, never()).verifyCallback(any());
        verifyNoInteractions(subscriptionService);
    }

    @Test
    void pendingOrderGoesToPayPal() {
        invoice("PENDING", "PP1");
        when(paypal.verifyCallback(any())).thenReturn(PaymentVerification.success(ORDER, "CAP1", 9900L, "COMPLETED"));
        when(subscriptionService.applyPaidInvoice(ORDER, "CAP1")).thenReturn(CallbackResult.upgraded(ORDER, "Professional"));

        assertThat(service.handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1")).status())
                .isEqualTo("UPGRADED");
    }

    // ─────────────── cổng đổi giữa chừng ───────────────

    @Test
    void checkoutBlockedWhenProviderChangedSinceConfirmation() {
        Partner partner = Partner.builder().id(42).country("US").build();
        when(partnerRepository.findById(42)).thenReturn(Optional.of(partner));
        PaymentGateway vnpay = mock(PaymentGateway.class);
        when(vnpay.provider()).thenReturn(PaymentProvider.VNPAY);
        when(gatewayResolver.resolveFor(partner)).thenReturn(vnpay); // PayPal vừa tắt

        assertThatThrownBy(() -> service.ensureProviderUnchanged(42, "paypal"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("VNPay");
        assertThatCode(() -> service.ensureProviderUnchanged(42, "vnpay")).doesNotThrowAnyException();
        assertThatCode(() -> service.ensureProviderUnchanged(42, null)).doesNotThrowAnyException();
    }

    // ─────────────── đóng đơn bỏ dở ───────────────

    @Test
    void neverApprovedOrderIsExpired() {
        invoice("PENDING", "PP1");
        payPalQueryReturns(PaymentVerification.unresolved(ORDER, "PAYER_ACTION_REQUIRED", "not completed"));

        assertThat(service.expireIfAbandoned(ORDER, "24h")).isTrue();
        verify(subscriptionService).markInvoiceTerminal(ORDER, "EXPIRED", null, "24h");
    }

    @Test
    void approvedOrderIsCapturedInsteadOfExpired() {
        invoice("PENDING", "PP1");
        payPalQueryReturns(PaymentVerification.success(ORDER, "CAP1", 9900L, "COMPLETED"));
        when(subscriptionService.applyPaidInvoice(ORDER, "CAP1")).thenReturn(CallbackResult.upgraded(ORDER, "Professional"));

        assertThat(service.expireIfAbandoned(ORDER, "24h")).isFalse();
        verify(subscriptionService).applyPaidInvoice(ORDER, "CAP1");
        verify(subscriptionService, never()).markInvoiceTerminal(any(), eq("EXPIRED"), any(), any());
    }

    @Test
    void apiErrorOrHeldCaptureIsNotExpired() {
        invoice("PENDING", "PP1");
        payPalQueryReturns(PaymentVerification.invalid("PayPal API error: 503"));
        assertThat(service.expireIfAbandoned(ORDER, "24h")).isFalse();

        // APPROVED (capture từng bị từ chối) — khách đã đồng ý, còn có thể capture lại.
        payPalQueryReturns(PaymentVerification.unresolved(ORDER, "APPROVED", "approved"));
        assertThat(service.expireIfAbandoned(ORDER, "24h")).isFalse();
        verify(subscriptionService, never()).markInvoiceTerminal(any(), any(), any(), any());
    }

    @Test
    void invoiceWithoutPayPalOrderIsExpiredWithoutCallingPayPal() {
        invoice("PENDING", null);

        assertThat(service.expireIfAbandoned(ORDER, "24h")).isTrue();
        verify((TransactionQueryable) paypal, never()).queryTransaction(any(), any(), any(), any());
    }

    @Test
    void nonPendingInvoiceIsLeftAlone() {
        invoice("PAID", "PP1");

        assertThat(service.expireIfAbandoned(ORDER, "24h")).isFalse();
        verifyNoInteractions(paypal);
    }

    // ─────────────── hoàn tiền ───────────────

    @Test
    void fullRefundMarksInvoiceRefunded() {
        invoice("PAID", "PP1");
        when(subscriptionService.applyRefund(eq(ORDER), anyString())).thenReturn(true);

        var result = service.applyRefund(PaymentProvider.PAYPAL, ORDER, true, "REFUNDED");

        assertThat(result.outcome()).isEqualTo(PaymentService.RefundOutcome.REFUNDED);
        assertThat(result.partnerId()).isEqualTo(42);
    }

    @Test
    void partialRefundOnlyReports() {
        invoice("PAID", "PP1");

        var result = service.applyRefund(PaymentProvider.PAYPAL, ORDER, false, "PARTIALLY_REFUNDED");

        assertThat(result.outcome()).isEqualTo(PaymentService.RefundOutcome.PARTIAL);
        verify(subscriptionService, never()).applyRefund(any(), any());
    }

    @Test
    void repeatedRefundEventIsIdempotent() {
        invoice("REFUNDED", "PP1");

        assertThat(service.applyRefund(PaymentProvider.PAYPAL, ORDER, true, "x").outcome())
                .isEqualTo(PaymentService.RefundOutcome.ALREADY_REFUNDED);
        verify(subscriptionService, never()).applyRefund(any(), any());
    }

    @Test
    void refundForOtherProvidersInvoiceIsIgnored() {
        InvoiceSubscription inv = invoice("PAID", "PP1");
        inv.setPaymentProvider("VNPAY");

        assertThat(service.applyRefund(PaymentProvider.PAYPAL, ORDER, true, "x").outcome())
                .isEqualTo(PaymentService.RefundOutcome.IGNORED);
        verify(subscriptionService, never()).applyRefund(any(), any());
    }
}
