package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.Test;
import vn.payos.exception.BadRequestException;
import vn.payos.exception.ConnectionTimeoutException;
import vn.payos.model.v2.paymentRequests.PaymentLink;
import vn.payos.model.v2.paymentRequests.PaymentLinkStatus;
import vn.payos.model.webhooks.WebhookData;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * mapWebhookData/mapPaymentLinkStatus la nhanh THUAN cua PayOsGateway (tach
 * khoi cac call PayOS API that qua SDK — xem javadoc 2 method do trong
 * PayOsGateway). Dung builder cua model SDK (POJO thuong, khong goi mang) de
 * test khong can tai khoan PayOS that.
 *
 * WHY helper paymentLink() dien du 8 field?
 * -> Xac minh qua javap: PaymentLink dung Lombok @NonNull tren HAU HET field
 *    (id/orderCode/amount/amountPaid/amountRemaining/status/createdAt/
 *    transactions) — builder nem NullPointerException ngay neu thieu bat ky
 *    field nao trong so do, du test chi quan tam status/amountPaid.
 */
class PayOsGatewayTest {

    private final PayOsGateway gateway = new PayOsGateway();

    private PaymentLink paymentLink(PaymentLinkStatus status, Long amountPaid) {
        return PaymentLink.builder()
                .id("pl_test")
                .orderCode(1L)
                .amount(100_000L)
                .amountPaid(amountPaid)
                .amountRemaining(100_000L - amountPaid)
                .status(status)
                .createdAt("2026-08-16T00:00:00Z")
                .transactions(List.of())
                .build();
    }

    // desc la nguyen van phu huynh tung thay tren app; ma "231" chi la gia tri mau.
    @Test
    void toCheckoutFailure_apiError_hidesVendorDesc_keepsPayosCode() {
        String desc = "Cổng thanh toán không tồn tại hoặc đã tạm dừng, vui lòng chọn cổng khác.";

        BusinessException ex = PayOsGateway.toCheckoutFailure(new BadRequestException(desc, 400, "231", desc));

        assertThat(ex.getErrorCode()).isEqualTo(TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE);
        assertThat(ex.getMessage()).isEqualTo("Could not create the PayOS payment link (PayOS error code 231).");
        assertThat(ex.getMessage()).doesNotContain(desc);
    }

    @Test
    void toCheckoutFailure_networkError_stillCarriesErrorCode() {
        BusinessException ex = PayOsGateway.toCheckoutFailure(new ConnectionTimeoutException("Read timed out"));

        assertThat(ex.getErrorCode()).isEqualTo(TuitionPaymentGateway.ERROR_GATEWAY_UNAVAILABLE);
        assertThat(ex.getMessage()).isEqualTo("Could not create the PayOS payment link.");
    }

    @Test
    void mapWebhookData_codeZeroZero_isSuccess() {
        // WebhookData cung dung @NonNull tren hau het field (orderCode/amount/
        // description/accountNumber/reference/transactionDateTime/currency/
        // paymentLinkId/code/desc) — dien du de builder khong nem NPE, du test
        // chi doc lai orderCode/reference/amount/code.
        WebhookData data = WebhookData.builder()
                .orderCode(123L)
                .amount(2_400_000L)
                .description("Hoc phi")
                .accountNumber("0123456789")
                .reference("FT26081812345")
                .transactionDateTime("2026-08-16T10:00:00Z")
                .currency("VND")
                .paymentLinkId("pl_test")
                .code("00")
                .desc("success")
                .build();

        PaymentVerification result = gateway.mapWebhookData(data);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        assertThat(result.orderId()).isEqualTo("123");
        assertThat(result.transactionId()).isEqualTo("FT26081812345");
        assertThat(result.paidAmount()).isEqualTo(2_400_000L);
    }

    @Test
    void mapWebhookData_nonSuccessCode_isNotSuccess_keepsStateAndOrderId() {
        // Chữ ký hợp lệ ≠ thanh toán thành công (TC-M-08): code khác "00" không được đánh dấu PAID.
        for (String code : new String[] {"01", "02", "99", "0"}) {
            WebhookData data = WebhookData.builder()
                    .orderCode(123L)
                    .amount(2_400_000L)
                    .description("Hoc phi")
                    .accountNumber("0123456789")
                    .reference("FT26081812345")
                    .transactionDateTime("2026-08-16T10:00:00Z")
                    .currency("VND")
                    .paymentLinkId("pl_test")
                    .code(code)
                    .desc("failed")
                    .build();

            PaymentVerification result = gateway.mapWebhookData(data);

            assertThat(result.outcome()).as("code %s", code).isEqualTo(PaymentVerification.Outcome.INVALID);
            assertThat(result.orderId()).isEqualTo("123");
            assertThat(result.paidAmount()).isNull();
        }
    }

    @Test
    void mapPaymentLinkStatus_paid_isSuccess() {
        PaymentVerification result = gateway.mapPaymentLinkStatus("777", paymentLink(PaymentLinkStatus.PAID, 500_000L));

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        assertThat(result.paidAmount()).isEqualTo(500_000L);
    }

    @Test
    void mapPaymentLinkStatus_cancelled_isCancelled() {
        PaymentVerification result = gateway.mapPaymentLinkStatus("777", paymentLink(PaymentLinkStatus.CANCELLED, 0L));

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.CANCELLED);
    }

    @Test
    void mapPaymentLinkStatus_expiredOrFailed_isFailed() {
        assertThat(gateway.mapPaymentLinkStatus("1", paymentLink(PaymentLinkStatus.EXPIRED, 0L)).outcome())
                .isEqualTo(PaymentVerification.Outcome.FAILED);
        assertThat(gateway.mapPaymentLinkStatus("1", paymentLink(PaymentLinkStatus.FAILED, 0L)).outcome())
                .isEqualTo(PaymentVerification.Outcome.FAILED);
    }

    /**
     * Trong tam: PENDING/UNDERPAID/PROCESSING KHONG duoc la FAILED — user co
     * the dang tra do (dung bug da fix o StripeGateway lam chuan).
     */
    @Test
    void mapPaymentLinkStatus_pendingUnderpaidProcessing_isInvalid_notFailed() {
        for (PaymentLinkStatus s : new PaymentLinkStatus[]{
                PaymentLinkStatus.PENDING, PaymentLinkStatus.UNDERPAID, PaymentLinkStatus.PROCESSING}) {
            PaymentVerification result = gateway.mapPaymentLinkStatus("1", paymentLink(s, 0L));
            assertThat(result.outcome())
                    .as("status=%s phai la INVALID (giu nguyen), khong phai FAILED", s)
                    .isEqualTo(PaymentVerification.Outcome.INVALID);
        }
    }
}
