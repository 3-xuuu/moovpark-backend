package com.moovpark.moovparkbackend.controllers;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import java.util.Optional;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.PaymentAdminAlertService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentCallbackRateLimiter;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.MoovAppIpnForwarder;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.impl.PayPalGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Định tuyến event webhook PayPal: chữ ký sai không chạm business, mỗi loại event lấy
 * đúng PayPal order id, dispute chỉ báo admin.
 */
class PaymentControllerPayPalWebhookTest {

    private PaymentService paymentService;
    private PaymentAdminAlertService alertService;
    private PayPalGateway payPalGateway;
    private PaymentCallbackRateLimiter rateLimiter;
    private PaymentController controller;
    private final MockHttpServletRequest request = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        paymentService = mock(PaymentService.class);
        alertService = mock(PaymentAdminAlertService.class);
        payPalGateway = mock(PayPalGateway.class);
        rateLimiter = mock(PaymentCallbackRateLimiter.class);
        when(rateLimiter.tryAcquire(anyString(), any())).thenReturn(true);
        controller = new PaymentController(paymentService, mock(PartnerService.class),
                mock(PaymentAuditLogger.class), alertService, payPalGateway, new ObjectMapper(), rateLimiter,
                new MoovAppIpnForwarder("", 1000));
        when(paymentService.handleCallback(eq(PaymentProvider.PAYPAL), anyMap()))
                .thenReturn(CallbackResult.upgraded("SUB1", "Professional"));
    }

    private void signatureValid(boolean valid) {
        when(payPalGateway.verifyWebhookSignature(any(HttpHeaders.class), anyString())).thenReturn(valid);
    }

    @Test
    void invalidSignatureIsRejectedWithoutTouchingInvoices() {
        signatureValid(false);

        var res = controller.payPalWebhook(
                "{\"event_type\":\"CHECKOUT.ORDER.APPROVED\",\"resource\":{\"id\":\"PP1\"}}",
                new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(paymentService, alertService);
    }

    @Test
    void orderApprovedUsesResourceId() {
        signatureValid(true);

        var res = controller.payPalWebhook(
                "{\"event_type\":\"CHECKOUT.ORDER.APPROVED\",\"resource\":{\"id\":\"PP1\"}}",
                new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        verify(paymentService).handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1"));
    }

    @Test
    void captureEventUsesRelatedOrderIdNotCaptureId() {
        signatureValid(true);

        controller.payPalWebhook("""
                {"event_type":"PAYMENT.CAPTURE.COMPLETED","resource":{"id":"CAP1",
                 "supplementary_data":{"related_ids":{"order_id":"PP1"}}}}
                """, new HttpHeaders(), request);

        verify(paymentService).handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1"));
    }

    @Test
    void captureEventWithoutOrderIdIsIgnored() {
        signatureValid(true);

        var res = controller.payPalWebhook(
                "{\"event_type\":\"PAYMENT.CAPTURE.COMPLETED\",\"resource\":{\"id\":\"CAP1\"}}",
                new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        verifyNoInteractions(paymentService);
    }

    @Test
    void disputeOnlyAlertsAdmin() {
        signatureValid(true);

        controller.payPalWebhook("""
                {"event_type":"CUSTOMER.DISPUTE.CREATED","resource":{"dispute_id":"PP-D-1",
                 "reason":"MERCHANDISE_OR_SERVICE_NOT_RECEIVED",
                 "dispute_amount":{"currency_code":"USD","value":"99.00"},
                 "disputed_transactions":[{"seller_transaction_id":"CAP1","invoice_number":"SUB1"}]}}
                """, new HttpHeaders(), request);

        verify(alertService).notifyDisputeCreated("PayPal", "SUB1", "CAP1", 9900L, "USD",
                "MERCHANDISE_OR_SERVICE_NOT_RECEIVED");
        verifyNoInteractions(paymentService);
    }

    @Test
    void unknownEventIsAcknowledged() {
        signatureValid(true);

        var res = controller.payPalWebhook("{\"event_type\":\"BILLING.PLAN.CREATED\",\"resource\":{}}",
                new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        verifyNoInteractions(paymentService);
    }

    @Test
    void processingErrorReturns500SoPayPalRetries() {
        signatureValid(true);
        when(paymentService.handleCallback(eq(PaymentProvider.PAYPAL), anyMap()))
                .thenThrow(new RuntimeException("db down"));

        var res = controller.payPalWebhook(
                "{\"event_type\":\"CHECKOUT.ORDER.APPROVED\",\"resource\":{\"id\":\"PP1\"}}",
                new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(500);
    }

    @Test
    void returnCallbackPassesTokenToPayPalGateway() {
        controller.callbackPayPal("PP1", request);
        verify(paymentService).handleCallback(PaymentProvider.PAYPAL, Map.of("token", "PP1"));
    }

    private static final String REFUND_EVENT = """
            {"event_type":"PAYMENT.CAPTURE.REFUNDED","resource":{"id":"RF1","status":"COMPLETED",
             "links":[{"rel":"self","href":"https://api.paypal.com/v2/payments/refunds/RF1"},
                      {"rel":"up","href":"https://api.paypal.com/v2/payments/captures/CAP1"}]}}
            """;

    @Test
    void fullRefundIsVerifiedWithPayPalThenAppliedAndReported() {
        signatureValid(true);
        when(payPalGateway.inspectCapture("CAP1")).thenReturn(Optional.of(
                new PayPalGateway.CaptureInfo("SUB1", "CAP1", "REFUNDED")));
        when(paymentService.applyRefund(eq(PaymentProvider.PAYPAL), eq("SUB1"), eq(true), anyString()))
                .thenReturn(new PaymentService.RefundResult(PaymentService.RefundOutcome.REFUNDED, "SUB1", 42, "Professional"));

        var res = controller.payPalWebhook(REFUND_EVENT, new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(200);
        verify(alertService).notifyRefund("PayPal", "SUB1", 42, "Professional", "REFUNDED", true);
    }

    @Test
    void partialRefundIsReportedButNotApplied() {
        signatureValid(true);
        when(payPalGateway.inspectCapture("CAP1")).thenReturn(Optional.of(
                new PayPalGateway.CaptureInfo("SUB1", "CAP1", "PARTIALLY_REFUNDED")));
        when(paymentService.applyRefund(eq(PaymentProvider.PAYPAL), eq("SUB1"), eq(false), anyString()))
                .thenReturn(new PaymentService.RefundResult(PaymentService.RefundOutcome.PARTIAL, "SUB1", 42, "Professional"));

        controller.payPalWebhook(REFUND_EVENT, new HttpHeaders(), request);

        verify(alertService).notifyRefund("PayPal", "SUB1", 42, "Professional", "PARTIALLY_REFUNDED", false);
    }

    @Test
    void repeatedRefundEventDoesNotReAlert() {
        signatureValid(true);
        when(payPalGateway.inspectCapture("CAP1")).thenReturn(Optional.of(
                new PayPalGateway.CaptureInfo("SUB1", "CAP1", "REFUNDED")));
        when(paymentService.applyRefund(any(), any(), anyBoolean(), any()))
                .thenReturn(new PaymentService.RefundResult(PaymentService.RefundOutcome.ALREADY_REFUNDED, "SUB1", 42, "Professional"));

        controller.payPalWebhook(REFUND_EVENT, new HttpHeaders(), request);

        verify(alertService, never()).notifyRefund(any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void reversalUsesCaptureIdFromResource() {
        signatureValid(true);
        when(payPalGateway.inspectCapture("CAP9")).thenReturn(Optional.of(
                new PayPalGateway.CaptureInfo("SUB1", "CAP9", "REVERSED")));
        when(paymentService.applyRefund(any(), any(), anyBoolean(), any()))
                .thenReturn(new PaymentService.RefundResult(PaymentService.RefundOutcome.REFUNDED, "SUB1", 42, "Professional"));

        controller.payPalWebhook("{\"event_type\":\"PAYMENT.CAPTURE.REVERSED\",\"resource\":{\"id\":\"CAP9\"}}",
                new HttpHeaders(), request);

        verify(paymentService).applyRefund(eq(PaymentProvider.PAYPAL), eq("SUB1"), eq(true), anyString());
    }

    @Test
    void refundLookupFailureReturns500SoPayPalRetries() {
        signatureValid(true);
        when(payPalGateway.inspectCapture("CAP1")).thenReturn(Optional.empty());

        var res = controller.payPalWebhook(REFUND_EVENT, new HttpHeaders(), request);

        assertThat(res.getStatusCode().value()).isEqualTo(500);
        verify(paymentService, never()).applyRefund(any(), any(), anyBoolean(), any());
    }

    @Test
    void callbackOverQuotaIsRejectedBeforeCallingPayPal() {
        when(rateLimiter.tryAcquire(eq("PAYPAL"), any())).thenReturn(false);

        assertThatThrownBy(() -> controller.callbackPayPal("PP1", request))
                .isInstanceOf(RateLimitedException.class);
        verifyNoInteractions(paymentService);
    }
}
