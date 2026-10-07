package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PayPalGatewayTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private PayPalGateway gateway(String clientId) {
        return new PayPalGateway(true, "sandbox", clientId, "secret", "WH-1",
                "https://admin.example.test/admin/subscription",
                "https://admin.example.test/admin/subscription?status=cancelled", mapper);
    }

    private JsonNode json(String raw) throws Exception {
        return mapper.readTree(raw);
    }

    @Test
    void acceptsUsdButNotVnd() {
        PayPalGateway gw = gateway("id");
        assertThat(gw.acceptsCurrency("USD")).isTrue();
        assertThat(gw.acceptsCurrency("usd")).isTrue();
        assertThat(gw.acceptsCurrency("VND")).isFalse();
        assertThat(gw.acceptsCurrency(null)).isFalse();
    }

    @Test
    void unavailableWithoutCredentials() {
        assertThat(gateway("").isAvailable()).isFalse();
        assertThat(gateway("id").isAvailable()).isTrue();
    }

    @Test
    void convertsMinorUnitsToPayPalValueAndBack() {
        assertThat(PayPalGateway.toPayPalValue(9900, "USD")).isEqualTo("99.00");
        assertThat(PayPalGateway.toPayPalValue(1, "USD")).isEqualTo("0.01");
        assertThat(PayPalGateway.toMinor("99.00", "USD")).isEqualTo(9900L);
        assertThat(PayPalGateway.toMinor("12.5", "USD")).isEqualTo(1250L);
    }

    @Test
    void completedCaptureIsSuccessWithAmountInCents() throws Exception {
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"COMPLETED","purchase_units":[{"custom_id":"SUB000042abcd1234",
                 "payments":{"captures":[{"id":"CAP1","status":"COMPLETED",
                 "amount":{"currency_code":"USD","value":"99.00"}}]}}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        assertThat(v.orderId()).isEqualTo("SUB000042abcd1234");
        assertThat(v.transactionId()).isEqualTo("CAP1");
        assertThat(v.paidAmount()).isEqualTo(9900L);
    }

    @Test
    void pendingCaptureKeepsInvoicePending() throws Exception {
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"COMPLETED","purchase_units":[{"custom_id":"SUB1",
                 "payments":{"captures":[{"id":"CAP1","status":"PENDING",
                 "status_details":{"reason":"PENDING_REVIEW"},
                 "amount":{"currency_code":"USD","value":"99.00"}}]}}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    @Test
    void declinedCaptureFails() throws Exception {
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"COMPLETED","purchase_units":[{"custom_id":"SUB1",
                 "payments":{"captures":[{"id":"CAP1","status":"DECLINED"}]}}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.FAILED);
        assertThat(v.orderId()).isEqualTo("SUB1");
    }

    @Test
    void unapprovedOrderIsNotTerminal() throws Exception {
        // Khách có thể còn đang ở trang PayPal — KHÔNG được khoá FAILED.
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"PAYER_ACTION_REQUIRED","purchase_units":[{"custom_id":"SUB1"}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    @Test
    void voidedOrderFails() throws Exception {
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"VOIDED","purchase_units":[{"custom_id":"SUB1"}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.FAILED);
    }

    @Test
    void missingCustomIdIsInvalid() throws Exception {
        PaymentVerification v = gateway("id").resolveOutcome(json("""
                {"id":"PP1","status":"COMPLETED","purchase_units":[{}]}
                """));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(v.orderId()).isNull();
    }

    @Test
    void missingTokenIsInvalidWithoutCallingPayPal() {
        PaymentVerification v = gateway("id").verifyCallback(java.util.Map.of());
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }
}
