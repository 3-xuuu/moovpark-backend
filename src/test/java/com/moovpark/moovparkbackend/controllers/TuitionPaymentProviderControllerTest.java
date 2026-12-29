package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplyDispatcher;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentProviderService;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Trong tam: webhook PHAI luon tra 200 (khong bao gio de PayOS retry vo ich —
 * xem javadoc payosWebhook), CA KHI resolve/verify that bai — va PHAI ghi
 * audit log trong ca 2 nhanh (thanh cong lan loi), khong am tham nuot loi.
 */
class TuitionPaymentProviderControllerTest {

    private TuitionPaymentProviderService providerService;
    private TuitionPaymentGatewayResolver gatewayResolver;
    private PartnerService partnerService;
    private PaymentAuditLogger auditLogger;
    private TuitionPaymentApplyDispatcher applyDispatcher;
    private DelegationGuard delegationGuard;
    private TuitionPaymentProviderController controller;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        providerService = mock(TuitionPaymentProviderService.class);
        gatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        partnerService = mock(PartnerService.class);
        auditLogger = mock(PaymentAuditLogger.class);
        applyDispatcher = mock(TuitionPaymentApplyDispatcher.class);
        delegationGuard = mock(DelegationGuard.class);
        controller = new TuitionPaymentProviderController(
                providerService, gatewayResolver, partnerService, auditLogger, applyDispatcher, delegationGuard);

        request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("203.0.113.1");
    }

    @Test
    void payosWebhook_verifiedSuccess_returns200_andAuditsOutcome() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of("clientId", "c", "apiKey", "a", "checksumKey", "s");
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.verifyWebhook(any(), eq(creds)))
                .thenReturn(PaymentVerification.success("123", "FT001", 500_000L, "00"));

        var response = controller.payosWebhook(42, Map.of("orderCode", 123), request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).containsEntry("received", true);
        verify(auditLogger).logIpnInbound(eq("PAYOS"), eq("123"), eq("203.0.113.1"), eq(true),
                anyMap(), eq("SUCCESS"), anyString());
        verify(applyDispatcher).apply(123L, 500_000L, "FT001", "PAYOS");
    }

    @Test
    void payosWebhook_success_intentIdNotNumeric_stillReturns200_doesNotApply() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of();
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.verifyWebhook(any(), eq(creds)))
                .thenReturn(PaymentVerification.success("not-a-number", "FT001", 500_000L, "00"));

        var response = controller.payosWebhook(42, Map.of(), request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(applyDispatcher, never()).apply(any(), anyLong(), any(), any());
        verify(auditLogger).logIpnInbound(eq("PAYOS"), eq("not-a-number"), anyString(), eq(true),
                anyMap(), eq("SUCCESS"), anyString());
    }

    @Test
    void payosWebhook_partnerNotConfigured_stillReturns200_butAuditsError() {
        when(gatewayResolver.resolveForWebhook(99)).thenThrow(new RuntimeException("chua ket noi vendor"));

        var response = controller.payosWebhook(99, Map.of(), request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(auditLogger).logIpnInbound(eq("PAYOS"), isNull(), eq("203.0.113.1"), eq(true),
                anyMap(), eq("ERROR"), contains("chua ket noi vendor"));
    }

    @Test
    void payosWebhook_invalidSignature_returns200_auditsInvalidOutcome() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of();
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.verifyWebhook(any(), eq(creds)))
                .thenReturn(PaymentVerification.invalid("chu ky sai"));

        var response = controller.payosWebhook(42, Map.of(), request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        verify(auditLogger).logIpnInbound(eq("PAYOS"), isNull(), anyString(), eq(true),
                anyMap(), eq("INVALID"), eq("chu ky sai"));
    }

    /**
     * WHY audit log nhan CA chuoi X-Forwarded-For (khong cat con IP dau)?
     * -> Mirror dung PaymentController.extractClientIp: cat-ve-1-IP la trach
     *    nhiem cua noi CAN 1 gia tri strict (vd VnPayGateway.normalizeIp luc
     *    goi API that), khong phai luc trich xuat. Audit log giu nguyen ca
     *    chuoi proxy chain co ich hon — cat som la mat thong tin khong can.
     */
    @Test
    void payosWebhook_usesXForwardedFor_overRemoteAddr_whenPresent() {
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.5, 10.0.0.1");
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gatewayResolver.resolveForWebhook(1)).thenReturn(new Resolved(gateway, Map.of()));
        when(gateway.verifyWebhook(any(), any())).thenReturn(PaymentVerification.invalid("x"));

        controller.payosWebhook(1, Map.of(), request);

        verify(auditLogger).logIpnInbound(
                eq("PAYOS"), any(), eq("198.51.100.5, 10.0.0.1"), eq(true), anyMap(), any(), any());
    }

    /** TC-J-304: a signed SUCCESS IPN that is not applied must not answer 02 "Payment successful". */
    @Test
    void vnpayWebhook_unappliedSuccess_usesSpecCodes01_04_02() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of();
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.verifyWebhook(any(), eq(creds)))
                .thenReturn(PaymentVerification.success("123", "T1", 500_000L, "Payment successful"));
        when(applyDispatcher.apply(123L, 500_000L, "T1", "VNPAY")).thenReturn(false);

        when(applyDispatcher.classifyUnapplied(123L, 500_000L))
                .thenReturn(TuitionPaymentApplyDispatcher.UnappliedReason.ORDER_NOT_FOUND);
        var notFound = controller.vnpayWebhook(42, Map.of(), request).getBody();
        assertThat(notFound).containsEntry("RspCode", "01").containsEntry("Message", "Order not found");

        when(applyDispatcher.classifyUnapplied(123L, 500_000L))
                .thenReturn(TuitionPaymentApplyDispatcher.UnappliedReason.AMOUNT_MISMATCH);
        var badAmount = controller.vnpayWebhook(42, Map.of(), request).getBody();
        assertThat(badAmount).containsEntry("RspCode", "04").containsEntry("Message", "Invalid amount");

        when(applyDispatcher.classifyUnapplied(123L, 500_000L))
                .thenReturn(TuitionPaymentApplyDispatcher.UnappliedReason.ALREADY_PROCESSED);
        var already = controller.vnpayWebhook(42, Map.of(), request).getBody();
        assertThat(already).containsEntry("RspCode", "02").containsEntry("Message", "Order already confirmed");
    }

    /** TC-C-09 / TC-E-05: VNPAY code 24 (customer cancelled) must close the intent so a retry gets a new TxnRef. */
    @Test
    void vnpayWebhook_cancelled_closesTheIntent() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        Map<String, String> creds = Map.of();
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.verifyWebhook(any(), eq(creds))).thenReturn(PaymentVerification.cancelled("123", "24"));

        var response = controller.vnpayWebhook(42, Map.of(), request);

        assertThat(response.getBody()).containsEntry("RspCode", "00");
        verify(applyDispatcher).markFailed(123L);
    }

    @Test
    void vnpayWebhook_invalidSignature_leavesTheIntentAlone() {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gatewayResolver.resolveForWebhook(42)).thenReturn(new Resolved(gateway, Map.of()));
        when(gateway.verifyWebhook(any(), any())).thenReturn(PaymentVerification.invalid("bad signature"));

        controller.vnpayWebhook(42, Map.of(), request);

        verify(applyDispatcher, never()).markFailed(any());
    }
}
