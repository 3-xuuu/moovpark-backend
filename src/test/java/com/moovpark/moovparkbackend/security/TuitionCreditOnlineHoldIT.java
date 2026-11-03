package com.moovpark.moovparkbackend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.RegistrationPaymentCleanup;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplyDispatcher;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * V119 end to end through HTTP and the real database: a parent reserves tuition credit while the gateway
 * collects the remainder, the verified webhook turns that hold into immutable credit applications plus one
 * invoice, and cancellation or a late webhook never writes a ledger row.
 */
class TuitionCreditOnlineHoldIT extends RoleAuditTestSupport {

    @MockitoBean TuitionPaymentGatewayResolver gatewayResolver;
    @Autowired TuitionChargeRepository charges;
    @Autowired TuitionPaymentIntentRepository intents;
    @Autowired TuitionCreditEntryRepository creditLedger;
    @Autowired TuitionCreditAccountRepository creditAccounts;
    @Autowired TuitionCreditHoldService holds;
    @Autowired TuitionPaymentApplyDispatcher dispatcher;
    @Autowired RegistrationPaymentCleanup cleanup;
    @Autowired EnrollmentExitRepository exits;
    @Autowired RevenueLedgerRepository revenue;
    @Autowired InvoiceRepository invoices;
    @Autowired UnappliedPaymentRepository unapplied;

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final BigDecimal CHARGE_TOTAL = new BigDecimal("100000");
    private static final BigDecimal CREDIT_ISSUED = new BigDecimal("50000");

    private record Fixture(Partner root, User parentUser, Integer parentId, Student student,
                           RegistrationRequest registration, TuitionCharge charge) {}

    /** A PAID registration with a DUE charge and 50,000 VND of issued tuition credit for that student. */
    private Fixture fixture() {
        Partner root = rootCenter("Hold" + uid());
        User parentUser = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parentUser.getId()).orElseThrow().getId();
        Student student = studentOf(root, parentId);
        ClassEntity clazz = classOf(root);
        RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                .partnerId(root.getId()).studentId(student.getId()).parentId(parentId).classId(clazz.getId())
                .status(RegistrationStatus.PAID).build());
        TuitionCharge charge = charges.save(TuitionCharge.builder().partnerId(root.getId())
                .registrationRequestId(registration.getId()).studentId(student.getId()).parentId(parentId)
                .classId(clazz.getId()).sessions(4).baseAmount(CHARGE_TOTAL).totalAmount(CHARGE_TOTAL)
                .currencyCode("VND").status(TuitionChargeStatus.DUE).build());
        EnrollmentExit exit = exits.save(EnrollmentExit.builder().partnerId(root.getId()).studentId(student.getId())
                .classId(clazz.getId()).exitType(EnrollmentExitType.WITHDRAWN).outcome(ExitOutcome.TUITION_CREDIT)
                .paidAmount(CREDIT_ISSUED).suggestedAmount(CREDIT_ISSUED).amountReturned(CREDIT_ISSUED)
                .reason("V119 fixture").build());
        RevenueLedger row = revenue.save(RevenueLedger.builder().complexId(root.getId()).custodianNodeId(root.getId())
                .sourceType(RevenueSourceType.ENROLLMENT_REFUND).sourceRefId(exit.getId())
                .occurredAt(LocalDateTime.now()).grossAmount(CREDIT_ISSUED.negate())
                .complexNet(CREDIT_ISSUED.negate()).zoneNet(BigDecimal.ZERO).build());
        creditLedger.save(TuitionCreditEntry.builder().rootTenantId(root.getId()).studentId(student.getId())
                .exitId(exit.getId()).sourceRevenueId(row.getId()).custodianNodeId(root.getId())
                .currencyCode("VND").entryType("EXIT_CREDIT").amount(CREDIT_ISSUED).build());
        return new Fixture(root, parentUser, parentId, student, registration, charge);
    }

    private TuitionPaymentGateway stubGateway(Fixture f) {
        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gateway.provider()).thenReturn(TuitionPaymentProvider.PAYOS);
        when(gateway.supportsCurrency(anyString())).thenReturn(true);
        when(gateway.toVendorAmount(any(), any())).thenAnswer(i -> ((BigDecimal) i.getArgument(0)).longValueExact());
        when(gateway.createCheckout(any(), any()))
                .thenReturn(new TuitionCheckoutResult("https://pay.example/hold", "qr-hold", 1L, "link-hold"));
        when(gatewayResolver.resolveFor(f.root().getId()))
                .thenReturn(new TuitionPaymentGatewayResolver.Resolved(gateway, Map.of(), f.root().getId()));
        // The webhook side resolves the gateway again from the intent provider.
        when(gatewayResolver.gatewayFor(TuitionPaymentProvider.PAYOS)).thenReturn(gateway);
        return gateway;
    }

    private MvcResult mixedCheckout(Fixture f, String credit) throws Exception {
        return mockMvc.perform(post("/api/app/tuition-charges/" + f.charge().getId() + "/mixed-payment-intent")
                .param("parentId", String.valueOf(f.parentId()))
                .header("Authorization", bearer(f.parentUser()))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"creditAmount\":" + credit + "}")).andReturn();
    }

    @Test
    void mixedCheckoutHoldsCreditAndAnotherPaymentCannotSpendIt() throws Exception {
        Fixture f = fixture();
        stubGateway(f);

        MvcResult created = mixedCheckout(f, "30000");
        assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(200);
        long intentId = JSON.readTree(body(created)).get("intentId").asLong();

        var intent = intents.findById(intentId).orElseThrow();
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PENDING);
        assertThat(intent.getAmount()).isEqualByComparingTo("70000");
        var hold = holds.current(intentId);
        assertThat(hold.status()).isEqualTo("ACTIVE");
        assertThat(hold.amount()).isEqualByComparingTo("30000");
        assertThat(hold.rootTenantId()).isEqualTo(f.root().getId());
        assertThat(hold.portions()).singleElement()
                .satisfies(p -> assertThat(p.amount()).isEqualByComparingTo("30000"));

        // 50,000 issued - 30,000 held = 20,000 spendable, so a 100,000 full-credit payment must fail.
        var blocked = mockMvc.perform(post("/api/app/tuition-charges/" + f.charge().getId() + "/pay-with-credit")
                .header("Authorization", bearer(f.parentUser()))).andReturn();
        assertThat(blocked.getResponse().getStatus()).as(body(blocked)).isEqualTo(400);
        assertThat(body(blocked)).contains("TUITION_CREDIT_INSUFFICIENT");
        assertThat(creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId()))
                .singleElement().satisfies(e -> assertThat(e.getAmount()).isEqualByComparingTo(CREDIT_ISSUED));
    }

    @Test
    void replayOfTheSameCheckoutReusesTheIntentAndCreatesNoSecondHold() throws Exception {
        Fixture f = fixture();
        stubGateway(f);

        long first = JSON.readTree(body(mixedCheckout(f, "30000"))).get("intentId").asLong();
        var retry = mixedCheckout(f, "30000");
        assertThat(retry.getResponse().getStatus()).as(body(retry)).isEqualTo(200);
        assertThat(JSON.readTree(body(retry)).get("intentId").asLong()).isEqualTo(first);

        var different = mixedCheckout(f, "40000");
        assertThat(different.getResponse().getStatus()).as(body(different)).isEqualTo(400);
        assertThat(body(different)).contains("TUITION_ONLINE_CREDIT_HOLD_MISMATCH");
        assertThat(intents.findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
                TuitionPaymentSourceType.TUITION_CHARGE, f.charge().getId())).hasSize(1);
    }

    @Test
    void verifiedWebhookConsumesTheHoldOnceAndReplayWritesNothing() throws Exception {
        Fixture f = fixture();
        stubGateway(f);
        long intentId = JSON.readTree(body(mixedCheckout(f, "30000"))).get("intentId").asLong();

        assertThat(dispatcher.apply(intentId, 70_000L, "txn-hold-1", "PAYOS")).isTrue();

        TuitionCharge paid = charges.findById(f.charge().getId()).orElseThrow();
        assertThat(paid.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(holds.current(intentId).status()).isEqualTo("CONSUMED");
        assertThat(intents.findById(intentId).orElseThrow().getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);

        var ledger = creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId());
        assertThat(ledger).hasSize(2);
        assertThat(ledger.stream().map(TuitionCreditEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("20000");
        assertThat(ledger.stream().filter(e -> e.getAmount().signum() < 0))
                .singleElement().satisfies(e -> {
                    assertThat(e.getAmount()).isEqualByComparingTo("-30000");
                    assertThat(e.getEntryType()).isEqualTo("CHARGE_APPLICATION");
                });

        int invoiceId = paid.getInvoiceId();
        Invoice invoice = invoices.findById(invoiceId).orElseThrow();
        assertThat(invoice.getTuitionCreditAmount()).isEqualByComparingTo("30000");
        assertThat(invoice.getPaymentReference()).isEqualTo("txn-hold-1");
        // V101 asserts the collector is in the student tenant; the gateway merchant is not used here.
        assertThat(invoice.getCustodianNodeId()).isEqualTo(f.root().getId());

        assertThat(dispatcher.apply(intentId, 70_000L, "txn-hold-1", "PAYOS")).isTrue();
        assertThat(creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId()))
                .hasSize(2);
        assertThat(charges.findById(f.charge().getId()).orElseThrow().getInvoiceId()).isEqualTo(invoiceId);
    }

    @Test
    void cancelledCheckoutReleasesTheHoldWithoutWritingALedgerRow() throws Exception {
        Fixture f = fixture();
        stubGateway(f);
        long intentId = JSON.readTree(body(mixedCheckout(f, "30000"))).get("intentId").asLong();

        cleanup.cancelPendingIntents(f.registration().getId());

        assertThat(holds.current(intentId).status()).isEqualTo("RELEASED");
        assertThat(intents.findById(intentId).orElseThrow().getStatus())
                .isEqualTo(TuitionPaymentIntentStatus.CANCELLED);
        assertThat(creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId()))
                .singleElement().satisfies(e -> assertThat(e.getAmount()).isEqualByComparingTo(CREDIT_ISSUED));
        // A webhook that lands after the cancel must not settle anything.
        assertThat(dispatcher.apply(intentId, 70_000L, "txn-late", "PAYOS")).isFalse();
        assertThat(charges.findById(f.charge().getId()).orElseThrow().getStatus()).isEqualTo(TuitionChargeStatus.DUE);
        // The money must surface as an unapplied payment for accounting, not only a log line.
        assertThat(unapplied.existsByIntentIdAndTransactionId(intentId, "txn-late")).isTrue();
    }

    @Test
    void webhookAfterHoldReleaseLeavesTheChargeUnpaid() throws Exception {        Fixture f = fixture();
        stubGateway(f);
        long intentId = JSON.readTree(body(mixedCheckout(f, "30000"))).get("intentId").asLong();

        holds.release(intentId);

        assertThat(dispatcher.apply(intentId, 70_000L, "txn-late-hold", "PAYOS")).isFalse();
        assertThat(charges.findById(f.charge().getId()).orElseThrow().getStatus()).isEqualTo(TuitionChargeStatus.DUE);
        assertThat(unapplied.existsByIntentIdAndTransactionId(intentId, "txn-late-hold")).isTrue();
        assertThat(creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId()))
                .singleElement();
        assertThat(charges.findById(f.charge().getId()).orElseThrow().getInvoiceId()).isNull();
    }

    @Test
    void expiredIntentTtlKeepsReservingCreditUntilTheVendorGraceEnds() throws Exception {
        Fixture f = fixture();
        TuitionPaymentIntent intent = intents.save(TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(f.charge().getId())
                .partnerId(f.root().getId()).provider(TuitionPaymentProvider.PAYOS)
                .gatewayPartnerId(f.root().getId()).amount(new BigDecimal("70000")).currencyCode("VND")
                .expiresAt(LocalDateTime.now().minusMinutes(1)).build());
        holds.reserve(intent, f.charge(), f.student(), new BigDecimal("30000"), "b".repeat(64),
                f.parentUser().getId());

        assertThat(holds.current(intent.getId()).status()).isEqualTo("ACTIVE");
        // The TTL is a dedupe window, not the vendor link deadline: the hold still reserves credit.
        var held = holds.activeHeldByCreditEntry(f.root().getId(), f.student().getId(), "VND");
        assertThat(held).hasSize(1);
        assertThat(held.values().iterator().next()).isEqualByComparingTo("30000");
        assertThat(holds.releaseExpired(500)).isZero();
        assertThat(holds.current(intent.getId()).status()).isEqualTo("ACTIVE");

        // Only a PENDING intent older than the 24-hour vendor grace is treated as dead.
        intent.setExpiresAt(LocalDateTime.now().minusHours(25));
        intents.save(intent);
        assertThat(holds.releaseExpired(500)).isGreaterThanOrEqualTo(1);
        assertThat(holds.current(intent.getId()).status()).isEqualTo("RELEASED");
        assertThat(creditLedger.findByRootTenantIdAndStudentIdOrderByIdAsc(f.root().getId(), f.student().getId()))
                .singleElement().satisfies(e -> assertThat(e.getAmount()).isEqualByComparingTo(CREDIT_ISSUED));
    }

    @Test
    void expirySweepLeavesLiveHoldsAlone() throws Exception {
        Fixture f = fixture();
        stubGateway(f);
        long intentId = JSON.readTree(body(mixedCheckout(f, "30000"))).get("intentId").asLong();

        assertThat(holds.releaseExpired(500)).isGreaterThanOrEqualTo(0);
        assertThat(holds.current(intentId).status()).isEqualTo("ACTIVE");
    }
}
