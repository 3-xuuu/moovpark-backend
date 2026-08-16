package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * resolveOutcome() la nhanh THUAN cua StripeGateway.verifyCallback (tach rieng
 * khoi Session.retrieve() — xem StripeGateway.resolveOutcome javadoc) nen test
 * duoc bang cach dung Session qua setter, khong can goi Stripe API that.
 *
 * Trong tam: session status="open" PHAI la INVALID (giu nguyen invoice), KHONG
 * duoc la FAILED (terminal) — xem bug mo ta trong resolveOutcome javadoc.
 */
class StripeGatewayVerifyTest {

    private final StripeGateway gateway = new StripeGateway();

    @Test
    void openSession_isInvalid_notFailed() {
        Session session = new Session();
        session.setClientReferenceId("SUB00002400c88e546");
        session.setStatus("open");
        session.setPaymentStatus("unpaid");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    @Test
    void expiredSession_isFailed() {
        Session session = new Session();
        session.setClientReferenceId("SUB00002400c88e546");
        session.setStatus("expired");
        session.setPaymentStatus("unpaid");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.FAILED);
        assertThat(result.orderId()).isEqualTo("SUB00002400c88e546");
    }

    @Test
    void completeAndPaid_isSuccess() {
        Session session = new Session();
        session.setClientReferenceId("SUB00002400c88e546");
        session.setStatus("complete");
        session.setPaymentStatus("paid");
        session.setAmountTotal(2_400_000L);
        session.setPaymentIntent("pi_123");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.SUCCESS);
        assertThat(result.paidAmount()).isEqualTo(2_400_000L);
        assertThat(result.transactionId()).isEqualTo("pi_123");
    }

    @Test
    void completeButUnpaid_isInvalid_notSuccess() {
        // "pay later" method: checkout flow xong nhung tien chua ve — khong duoc
        // tinh SUCCESS chi vi status=complete.
        Session session = new Session();
        session.setClientReferenceId("SUB00002400c88e546");
        session.setStatus("complete");
        session.setPaymentStatus("unpaid");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    @Test
    void missingOrderId_isInvalid() {
        Session session = new Session();
        session.setStatus("complete");
        session.setPaymentStatus("paid");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.outcome()).isEqualTo(PaymentVerification.Outcome.INVALID);
    }

    @Test
    void orderIdFallsBackToMetadata_whenClientReferenceIdMissing() {
        Session session = new Session();
        session.setMetadata(java.util.Map.of("orderId", "SUB00002400c88e546"));
        session.setStatus("complete");
        session.setPaymentStatus("paid");

        PaymentVerification result = gateway.resolveOutcome(session);

        assertThat(result.orderId()).isEqualTo("SUB00002400c88e546");
    }
}
