package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

/**
 * Luồng HTTP của PayPalGateway trên mock server — không gọi PayPal thật.
 */
class PayPalGatewayHttpTest {

    private static final String BASE = "https://api-m.sandbox.paypal.com";
    private static final String TOKEN_JSON = "{\"access_token\":\"AT-1\",\"expires_in\":32400}";

    private final ObjectMapper mapper = new ObjectMapper();
    private MockRestServiceServer server;
    private PayPalGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new PayPalGateway(true, "sandbox", "client", "secret", "WH-1",
                "https://admin.example.test/admin/subscription",
                "https://admin.example.test/admin/subscription?status=cancelled", mapper, builder);
    }

    private void expectToken() {
        server.expect(requestTo(BASE + "/v1/oauth2/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Basic Y2xpZW50OnNlY3JldA=="))
                .andRespond(withSuccess(TOKEN_JSON, MediaType.APPLICATION_JSON));
    }

    private static String completedOrder(String customId, String value, String currency) {
        return """
                {"id":"PP1","status":"COMPLETED","purchase_units":[{"custom_id":"%s",
                 "amount":{"currency_code":"%s","value":"%s"},
                 "payments":{"captures":[{"id":"CAP1","status":"COMPLETED",
                 "amount":{"currency_code":"%s","value":"%s"}}]}}]}
                """.formatted(customId, currency, value, currency, value);
    }

    @Test
    void createCheckoutSendsUsdAmountAndReturnsApproveLink() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer AT-1"))
                .andExpect(header("PayPal-Request-Id", "create-SUB000042abcd1234"))
                .andExpect(jsonPath("$.intent").value("CAPTURE"))
                .andExpect(jsonPath("$.purchase_units[0].custom_id").value("SUB000042abcd1234"))
                .andExpect(jsonPath("$.purchase_units[0].amount.currency_code").value("USD"))
                .andExpect(jsonPath("$.purchase_units[0].amount.value").value("99.00"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.return_url")
                        .value("https://admin.example.test/admin/subscription?provider=paypal"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.cancel_url")
                        .value("https://admin.example.test/admin/subscription?status=cancelled&provider=paypal"))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"PAYER_ACTION_REQUIRED","links":[
                         {"rel":"self","href":"https://api/self"},
                         {"rel":"payer-action","href":"https://www.sandbox.paypal.com/checkoutnow?token=PP1"}]}
                        """, MediaType.APPLICATION_JSON));

        PaymentInitResult result = gateway.createCheckout(PaymentInitRequest.builder()
                .orderId("SUB000042abcd1234").amount(9900).currency("USD").description("Professional").build());

        assertThat(result.paymentUrl()).isEqualTo("https://www.sandbox.paypal.com/checkoutnow?token=PP1");
        assertThat(result.providerOrderRef()).isEqualTo("PP1");
        server.verify();
    }

    @Test
    void createCheckoutRejectsVnd() {
        assertThatThrownBy(() -> gateway.createCheckout(PaymentInitRequest.builder()
                .orderId("SUB1").amount(2_574_000).currency("VND").build()))
                .isInstanceOf(BusinessException.class);
        server.verify();
    }

    @Test
    void approvedOrderIsCapturedThenSucceeds() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"APPROVED","purchase_units":[{"custom_id":"SUB1",
                         "amount":{"currency_code":"USD","value":"99.00"}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1/capture"))
                .andExpect(method(HttpMethod.POST))
                // Cố định theo order id → capture lặp (FE callback + webhook) là idempotent.
                .andExpect(header("PayPal-Request-Id", "capture-PP1"))
                .andRespond(withSuccess(completedOrder("SUB1", "99.00", "USD"), MediaType.APPLICATION_JSON));

        PaymentVerification v = gateway.verifyCallback(Map.of("token", "PP1"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        assertThat(v.orderId()).isEqualTo("SUB1");
        assertThat(v.paidAmount()).isEqualTo(9900L);
        assertThat(v.transactionId()).isEqualTo("CAP1");
        server.verify();
    }

    @Test
    void alreadyCapturedByConcurrentCallReReadsOrder() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"APPROVED","purchase_units":[{"custom_id":"SUB1"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1/capture"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"name\":\"UNPROCESSABLE_ENTITY\",\"details\":[{\"issue\":\"ORDER_ALREADY_CAPTURED\"}]}"));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess(completedOrder("SUB1", "99.00", "USD"), MediaType.APPLICATION_JSON));

        PaymentVerification v = gateway.verifyCallback(Map.of("token", "PP1"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        server.verify();
    }

    @Test
    void declinedInstrumentKeepsInvoicePending() {
        // INSTRUMENT_DECLINED: order vẫn APPROVED, capture lại sau vẫn có thể thành công
        // → KHÔNG được trả FAILED (khoá terminal rồi tiền vào sau = mất gói).
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"APPROVED","purchase_units":[{"custom_id":"SUB1"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1/capture"))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"details\":[{\"issue\":\"INSTRUMENT_DECLINED\"}]}"));

        PaymentVerification v = gateway.verifyCallback(Map.of("token", "PP1"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        server.verify();
    }

    @Test
    void captureCurrencyMismatchIsRejected() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"COMPLETED","purchase_units":[{"custom_id":"SUB1",
                         "amount":{"currency_code":"USD","value":"99.00"},
                         "payments":{"captures":[{"id":"CAP1","status":"COMPLETED",
                         "amount":{"currency_code":"EUR","value":"99.00"}}]}}]}
                        """, MediaType.APPLICATION_JSON));

        PaymentVerification v = gateway.verifyCallback(Map.of("token", "PP1"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        server.verify();
    }

    @Test
    void malformedTokenNeverReachesPayPal() {
        PaymentVerification v = gateway.verifyCallback(Map.of("token", "../../v1/identity/oauth2/userinfo"));
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        server.verify(); // không có request nào
    }

    @Test
    void apiErrorKeepsInvoicePending() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withServerError());

        assertThat(gateway.verifyCallback(Map.of("token", "PP1")).outcome())
                .isEqualTo(PaymentVerification.Outcome.INVALID);
        server.verify();
    }

    @Test
    void revokedAccessTokenIsDroppedAndRefetched() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withUnauthorizedRequest());
        // Lần sau phải xin token MỚI, không dùng lại token chết.
        server.expect(requestTo(BASE + "/v1/oauth2/token"))
                .andRespond(withSuccess("{\"access_token\":\"AT-2\",\"expires_in\":32400}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer AT-2"))
                .andRespond(withSuccess(completedOrder("SUB1", "99.00", "USD"), MediaType.APPLICATION_JSON));

        assertThat(gateway.verifyCallback(Map.of("token", "PP1")).outcome())
                .isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(gateway.verifyCallback(Map.of("token", "PP1")).outcome())
                .isEqualTo(PaymentVerification.Outcome.SUCCESS);
        server.verify();
    }

    @Test
    void rejectedCredentialsTakeGatewayOutOfRoutingButKeepCallbacksWorking() {
        server.expect(requestTo(BASE + "/v1/oauth2/token"))
                .andRespond(withUnauthorizedRequest().contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_client\"}"));
        server.expect(requestTo(BASE + "/v1/oauth2/token"))
                .andRespond(withSuccess(TOKEN_JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess(completedOrder("SUB1", "99.00", "USD"), MediaType.APPLICATION_JSON));

        assertThat(gateway.isAvailable()).isTrue();
        gateway.probeCredentials();

        // Checkout mới phải rơi về VNPAY...
        assertThat(gateway.isAvailable()).isFalse();
        // ...nhưng callback của đơn PayPal cũ vẫn được thử (không throw, không chặn).
        assertThat(gateway.verifyCallback(Map.of("token", "PP1")).outcome())
                .isEqualTo(PaymentVerification.Outcome.SUCCESS);
        // Token lấy lại được → cred dùng được trở lại.
        assertThat(gateway.isAvailable()).isTrue();
        server.verify();
    }

    @Test
    void webhookSignatureIsVerifiedWithRawEventBody() {
        String event = "{\"id\":\"WH-EVT-1\",\"event_type\":\"CHECKOUT.ORDER.APPROVED\",\"resource\":{\"id\":\"PP1\"}}";
        expectToken();
        server.expect(requestTo(BASE + "/v1/notifications/verify-webhook-signature"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.webhook_id").value("WH-1"))
                .andExpect(jsonPath("$.transmission_id").value("T-1"))
                .andExpect(jsonPath("$.webhook_event.id").value("WH-EVT-1"))
                .andRespond(withSuccess("{\"verification_status\":\"SUCCESS\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.verifyWebhookSignature(webhookHeaders(), event)).isTrue();
        server.verify();
    }

    @Test
    void webhookFailureStatusIsRejected() {
        expectToken();
        server.expect(requestTo(BASE + "/v1/notifications/verify-webhook-signature"))
                .andRespond(withSuccess("{\"verification_status\":\"FAILURE\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.verifyWebhookSignature(webhookHeaders(), "{\"id\":\"E\"}")).isFalse();
        server.verify();
    }

    @Test
    void webhookBodyCannotInjectAnotherWebhookId() {
        // Nối thêm key sau object event để PayPal kiểm theo webhook của kẻ tấn công.
        String injected = "{\"id\":\"E\"},\"webhook_id\":\"ATTACKER\"";
        assertThat(gateway.verifyWebhookSignature(webhookHeaders(), injected)).isFalse();
        assertThat(gateway.verifyWebhookSignature(webhookHeaders(), "[1,2]")).isFalse();
        assertThat(gateway.verifyWebhookSignature(webhookHeaders(), "not json")).isFalse();
        server.verify(); // không gửi gì sang PayPal
    }

    @Test
    void webhookRejectedWithoutWebhookId() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer noCalls = MockRestServiceServer.bindTo(builder).build();
        PayPalGateway noWebhookId = new PayPalGateway(true, "sandbox", "client", "secret", "",
                "https://r", "https://c", mapper, builder);

        assertThat(noWebhookId.verifyWebhookSignature(webhookHeaders(), "{\"id\":\"E\"}")).isFalse();
        noCalls.verify();
    }

    @Test
    void accessTokenIsCachedAcrossCalls() {
        expectToken();
        server.expect(ExpectedCount.twice(), requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess(completedOrder("SUB1", "99.00", "USD"), MediaType.APPLICATION_JSON));

        gateway.verifyCallback(Map.of("token", "PP1"));
        gateway.verifyCallback(Map.of("token", "PP1"));
        server.verify();
    }

    private static HttpHeaders webhookHeaders() {
        HttpHeaders h = new HttpHeaders();
        h.set("PAYPAL-AUTH-ALGO", "SHA256withRSA");
        h.set("PAYPAL-CERT-URL", "https://api.sandbox.paypal.com/v1/notifications/certs/CERT");
        h.set("PAYPAL-TRANSMISSION-ID", "T-1");
        h.set("PAYPAL-TRANSMISSION-SIG", "SIG");
        h.set("PAYPAL-TRANSMISSION-TIME", "2026-10-07T10:00:00Z");
        return h;
    }

    @Test
    void inspectCaptureReadsStatusAndOrderIdFromPayPal() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/payments/captures/CAP1"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"CAP1","status":"REFUNDED","custom_id":"SUB1","invoice_id":"SUB1"}
                        """, MediaType.APPLICATION_JSON));

        var info = gateway.inspectCapture("CAP1");

        assertThat(info).isPresent();
        assertThat(info.get().orderId()).isEqualTo("SUB1");
        assertThat(info.get().fullyRefunded()).isTrue();
        server.verify();
    }

    @Test
    void partiallyRefundedCaptureIsNotFull() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/payments/captures/CAP1"))
                .andRespond(withSuccess("{\"id\":\"CAP1\",\"status\":\"PARTIALLY_REFUNDED\",\"custom_id\":\"SUB1\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(gateway.inspectCapture("CAP1").orElseThrow().fullyRefunded()).isFalse();
        server.verify();
    }

    @Test
    void inspectCaptureRejectsMalformedIdAndApiErrors() {
        assertThat(gateway.inspectCapture("../orders/x")).isEmpty();
        expectToken();
        server.expect(requestTo(BASE + "/v2/payments/captures/CAP1")).andRespond(withServerError());
        assertThat(gateway.inspectCapture("CAP1")).isEmpty();
        server.verify();
    }

    @Test
    void unapprovedOrderCarriesItsStatusForExpiryJob() {
        expectToken();
        server.expect(requestTo(BASE + "/v2/checkout/orders/PP1"))
                .andRespond(withSuccess("""
                        {"id":"PP1","status":"PAYER_ACTION_REQUIRED","purchase_units":[{"custom_id":"SUB1"}]}
                        """, MediaType.APPLICATION_JSON));

        var v = gateway.queryTransaction("SUB1", null, null, "PP1");

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(v.rawCode()).isEqualTo("PAYER_ACTION_REQUIRED");
        assertThat(v.orderId()).isEqualTo("SUB1");
        server.verify();
    }
}
