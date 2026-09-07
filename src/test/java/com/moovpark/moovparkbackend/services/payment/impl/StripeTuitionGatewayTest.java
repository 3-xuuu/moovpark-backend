package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Trọng tâm: QUY ĐỔI SỐ TIỀN và phân nhánh trạng thái — hai chỗ sai là mất tiền thật.
 *
 * <p>Cố ý KHÔNG test {@code createCheckout}/{@code verifyWebhook} đầu-cuối: cả hai gọi
 * thẳng Stripe API / hàm verify chữ ký tĩnh, muốn test phải dựng HTTP giả và tự ký lại
 * HMAC — công sức đó chỉ kiểm tra chính cái giả lập. Phần logic thật đã được tách sẵn
 * ra {@code mapEvent}/{@code mapSessionStatus}/{@code toVendorAmount} để test trực tiếp
 * (cùng cách PayOsGateway đã làm).</p>
 */
class StripeTuitionGatewayTest {

    private final StripeTuitionGateway gateway = new StripeTuitionGateway();

    @Test
    void provider_isStripe() {
        assertThat(gateway.provider()).isEqualTo(TuitionPaymentProvider.STRIPE);
    }

    // ── supportsCurrency ──────────────────────────────────────────────

    @Test
    void supportsCurrency_acceptsNonVnd_unlikeOtherTuitionGateways() {
        // Chính là lý do tồn tại của gateway này: PayOS/VNPAY trả false cho SGD.
        assertThat(gateway.supportsCurrency("SGD")).isTrue();
        assertThat(gateway.supportsCurrency("usd")).isTrue();
        assertThat(gateway.supportsCurrency("VND")).isTrue();
        assertThat(new PayOsGateway().supportsCurrency("SGD")).isFalse();
    }

    @Test
    void supportsCurrency_rejectsNullOrMalformed() {
        assertThat(gateway.supportsCurrency(null)).isFalse();
        assertThat(gateway.supportsCurrency("")).isFalse();
        assertThat(gateway.supportsCurrency("DOLLAR")).isFalse();
    }

    // ── toVendorAmount ────────────────────────────────────────────────

    @Test
    void toVendorAmount_twoDecimalCurrency_convertsToCents() {
        assertThat(gateway.toVendorAmount(new BigDecimal("120.50"), "SGD")).isEqualTo(12050L);
        assertThat(gateway.toVendorAmount(new BigDecimal("99"), "USD")).isEqualTo(9900L);
    }

    @Test
    void toVendorAmount_zeroDecimalCurrency_keepsWholeUnits() {
        assertThat(gateway.toVendorAmount(new BigDecimal("500000"), "VND")).isEqualTo(500_000L);
        assertThat(gateway.toVendorAmount(new BigDecimal("5000.00"), "JPY")).isEqualTo(5_000L);
    }

    /**
     * Bảng zero-decimal của Stripe KHÁC bảng nội bộ {@code CurrencyResolver}: IDR và ISK
     * là 2 chữ số thập phân với Stripe. Nếu ai đó "gom cho gọn" hai bảng lại, test này vỡ
     * trước khi tiền chạy sai 100 lần.
     */
    @Test
    void toVendorAmount_idrAndIsk_areTwoDecimalForStripe_notZero() {
        assertThat(gateway.toVendorAmount(new BigDecimal("150000"), "IDR")).isEqualTo(15_000_000L);
        assertThat(gateway.toVendorAmount(new BigDecimal("1000"), "ISK")).isEqualTo(100_000L);
    }

    @Test
    void toVendorAmount_moreDecimalsThanCurrencyAllows_throwsBusinessException() {
        // Đây là lỗ 7.1 cũ: longValueExact() ném ArithmeticException thô ra tận controller.
        assertThatThrownBy(() -> gateway.toVendorAmount(new BigDecimal("120.505"), "SGD"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SGD");
        assertThatThrownBy(() -> gateway.toVendorAmount(new BigDecimal("500000.50"), "VND"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("VND");
    }

    @Test
    void toVendorAmount_threeDecimalCurrency_requiresMultipleOfTen() {
        assertThat(gateway.toVendorAmount(new BigDecimal("10.500"), "KWD")).isEqualTo(10_500L);
        assertThatThrownBy(() -> gateway.toVendorAmount(new BigDecimal("10.505"), "KWD"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("0.010");
    }

    @Test
    void toVendorAmount_nullAmountOrCurrency_throwsBusinessException() {
        assertThatThrownBy(() -> gateway.toVendorAmount(null, "SGD"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> gateway.toVendorAmount(BigDecimal.TEN, null))
                .isInstanceOf(BusinessException.class);
    }

    // ── mapSessionStatus (đối soát) ───────────────────────────────────

    @Test
    void mapSessionStatus_paid_isSuccessWithVendorAmountAndPaymentIntentId() {
        Session session = new Session();
        session.setPaymentStatus("paid");
        session.setStatus("complete");
        session.setAmountTotal(12_050L);
        session.setPaymentIntent("pi_123");

        PaymentVerification v = gateway.mapSessionStatus("42", session);

        assertThat(v.isSuccess()).isTrue();
        assertThat(v.orderId()).isEqualTo("42");
        assertThat(v.paidAmount()).isEqualTo(12_050L);
        assertThat(v.transactionId()).isEqualTo("pi_123");
    }

    @Test
    void mapSessionStatus_expired_isCancelled() {
        Session session = new Session();
        session.setStatus("expired");
        session.setPaymentStatus("unpaid");

        assertThat(gateway.mapSessionStatus("42", session).outcome())
                .isEqualTo(PaymentVerification.Outcome.CANCELLED);
    }

    /**
     * Phụ huynh đang trả dở = CHƯA xác định. Đánh FAILED ở đây sẽ khoá cứng một đơn
     * mà tiền có thể về ngay sau đó (đúng lỗi đã từng fix ở StripeGateway subscription).
     */
    @Test
    void mapSessionStatus_openUnpaid_isInvalid_notFailed() {
        Session session = new Session();
        session.setStatus("open");
        session.setPaymentStatus("unpaid");

        PaymentVerification v = gateway.mapSessionStatus("42", session);
        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    // ── verifyWebhook: bảo vệ hợp đồng payload ────────────────────────

    @Test
    void verifyWebhook_wrongPayloadType_isInvalid_neverThrows() {
        // Controller lỡ truyền Map (như PayOS) thay vì body thô -> phải báo rõ chứ không
        // được ném ra ngoài: webhook luôn phải trả 200 cho vendor.
        PaymentVerification v = gateway.verifyWebhook(Map.of("a", "b"),
                Map.of("webhookSecret", "whsec_x"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(v.message()).contains("StripeWebhookPayload");
    }

    @Test
    void verifyWebhook_missingWebhookSecret_isInvalid() {
        PaymentVerification v = gateway.verifyWebhook(
                new com.moovpark.moovparkbackend.services.payment.dto.StripeWebhookPayload("{}", "sig"),
                Map.of());

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(v.message()).contains("Webhook Signing Secret");
    }

    // ── queryPaymentLink ──────────────────────────────────────────────

    @Test
    void queryPaymentLink_withoutSessionId_isInvalid_doesNotCallStripe() {
        // Đơn tạo hỏng giữa chừng: KHÔNG suy đoán được, và cũng không có gì để hỏi Stripe.
        PaymentVerification v = gateway.queryPaymentLink("42", null, null, Map.of("secretKey", "sk_x"));

        assertThat(v.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
        assertThat(v.message()).contains("sessionId");
    }
}
