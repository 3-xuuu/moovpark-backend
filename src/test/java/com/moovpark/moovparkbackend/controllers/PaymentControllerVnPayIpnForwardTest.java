package com.moovpark.moovparkbackend.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.payment.MoovAppIpnForwarder;
import com.moovpark.moovparkbackend.services.payment.PaymentAdminAlertService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentCallbackRateLimiter;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.PaymentService;
import com.moovpark.moovparkbackend.services.payment.impl.PayPalGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** IPN VNPAY trên terminal dùng chung: đơn moov-app chuyển đi, không chạm invoice; đơn của ta đi đường cũ. */
class PaymentControllerVnPayIpnForwardTest {

    private PaymentService paymentService;
    private MoovAppIpnForwarder forwarder;
    private PaymentController controller;

    @BeforeEach
    void setUp() {
        paymentService = mock(PaymentService.class);
        forwarder = mock(MoovAppIpnForwarder.class);
        PaymentCallbackRateLimiter limiter = mock(PaymentCallbackRateLimiter.class);
        when(limiter.tryAcquire(anyString(), any())).thenReturn(true);
        controller = new PaymentController(paymentService, mock(PartnerService.class), mock(PaymentAuditLogger.class),
                mock(PaymentAdminAlertService.class), mock(PayPalGateway.class), new ObjectMapper(), limiter, forwarder);
    }

    private MockHttpServletRequest ipn(String txnRef) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/payments/ipn/vnpay");
        request.setQueryString("vnp_TxnRef=" + txnRef + "&vnp_SecureHash=ab12");
        request.addParameter("vnp_TxnRef", txnRef);
        request.addParameter("vnp_SecureHash", "ab12");
        return request;
    }

    @Test
    void aMoovAppOrderIsForwardedAndNeverTouchesOurInvoices() {
        String ref = "0f8fad5bd9cb469fa16570867728950e";
        when(forwarder.handles(ref)).thenReturn(true);
        when(forwarder.forward("vnp_TxnRef=" + ref + "&vnp_SecureHash=ab12")).thenReturn(Map.of("RspCode", "00", "Message", "Confirm Success"));

        var res = controller.ipnVnPay(ipn(ref));

        assertThat(res.getBody()).containsEntry("RspCode", "00");
        verify(paymentService, never()).handleCallback(any(), anyMap());
    }

    @Test
    void ourOwnOrderStillGoesThroughThePaymentService() {
        when(forwarder.handles("SUB0000600f8fad5b")).thenReturn(false);
        when(paymentService.handleCallback(eq(PaymentProvider.VNPAY), anyMap())).thenReturn(CallbackResult.upgraded("SUB0000600f8fad5b", "Professional"));

        var res = controller.ipnVnPay(ipn("SUB0000600f8fad5b"));

        assertThat(res.getBody()).containsEntry("RspCode", "00");
        verify(forwarder, never()).forward(anyString());
    }
}
