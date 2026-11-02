package com.moovpark.moovparkbackend.security;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V119 concurrency: two checkouts racing for the last credit may not both reserve it.
 * The account row serializes the allocation, so exactly one hold can win and the other
 * request must fail before any gateway call.
 */
class TuitionCreditHoldRaceIT extends RoleAuditTestSupport {

    @Autowired TuitionCreditHoldService holds;
    @Autowired TuitionChargeRepository charges;
    @Autowired TuitionPaymentIntentRepository intents;
    @Autowired TuitionCreditEntryRepository creditLedger;
    @Autowired EnrollmentExitRepository exits;
    @Autowired RevenueLedgerRepository revenue;

    private static final BigDecimal TOTAL = new BigDecimal("100000");
    private static final BigDecimal CREDIT = new BigDecimal("30000");

    private record Fixture(Partner root, Student student, Integer actor, List<TuitionCharge> charges,
                           List<TuitionPaymentIntent> intents) {}

    private Fixture fixture() {
        Partner root = rootCenter("Race" + uid());
        User parent = parentOf(root);
        Integer parentId = parentRepository.findByUserId(parent.getId()).orElseThrow().getId();
        Student student = studentOf(root, parentId);
        ClassEntity clazz = classOf(root);
        EnrollmentExit exit = exits.save(EnrollmentExit.builder().partnerId(root.getId()).studentId(student.getId())
                .classId(clazz.getId()).exitType(EnrollmentExitType.WITHDRAWN).outcome(ExitOutcome.TUITION_CREDIT)
                .paidAmount(CREDIT).suggestedAmount(CREDIT).amountReturned(CREDIT).reason("race fixture").build());
        RevenueLedger row = revenue.save(RevenueLedger.builder().complexId(root.getId()).custodianNodeId(root.getId())
                .sourceType(RevenueSourceType.ENROLLMENT_REFUND).sourceRefId(exit.getId())
                .occurredAt(LocalDateTime.now()).grossAmount(CREDIT.negate())
                .complexNet(CREDIT.negate()).zoneNet(BigDecimal.ZERO).build());
        creditLedger.save(TuitionCreditEntry.builder().rootTenantId(root.getId()).studentId(student.getId())
                .exitId(exit.getId()).sourceRevenueId(row.getId()).custodianNodeId(root.getId())
                .currencyCode("VND").entryType("EXIT_CREDIT").amount(CREDIT).build());

        List<TuitionCharge> chargeRows = new ArrayList<>();
        List<TuitionPaymentIntent> intentRows = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            RegistrationRequest registration = registrationRequestRepository.save(RegistrationRequest.builder()
                    .partnerId(root.getId()).studentId(student.getId()).parentId(parentId).classId(clazz.getId())
                    .status(RegistrationStatus.PAID).build());
            TuitionCharge charge = charges.save(TuitionCharge.builder().partnerId(root.getId())
                    .registrationRequestId(registration.getId()).studentId(student.getId()).parentId(parentId)
                    .classId(clazz.getId()).sessions(4).baseAmount(TOTAL).totalAmount(TOTAL)
                    .currencyCode("VND").status(TuitionChargeStatus.DUE).build());
            intentRows.add(intents.save(TuitionPaymentIntent.builder()
                    .sourceType(TuitionPaymentSourceType.TUITION_CHARGE).sourceRefId(charge.getId())
                    .partnerId(root.getId()).provider(TuitionPaymentProvider.PAYOS)
                    .gatewayPartnerId(root.getId()).amount(TOTAL.subtract(CREDIT)).currencyCode("VND")
                    .expiresAt(LocalDateTime.now().plusMinutes(30)).build()));
            chargeRows.add(charge);
        }
        return new Fixture(root, student, parent.getId(), chargeRows, intentRows);
    }

    @Test
    void onlyOneOfTwoRacingCheckoutsReservesTheLastCredit() throws Exception {
        Fixture f = fixture();
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < 2; i++) {
                TuitionCharge charge = f.charges().get(i);
                TuitionPaymentIntent intent = f.intents().get(i);
                results.add(pool.submit(() -> {
                    start.await(20, TimeUnit.SECONDS);
                    try {
                        holds.reserve(intent, charge, f.student(), CREDIT, "a".repeat(64), f.actor());
                        return true;
                    } catch (BusinessException ex) {
                        assertThat(ex.getErrorCode()).isEqualTo("TUITION_CREDIT_INSUFFICIENT");
                        return false;
                    }
                }));
            }
            int winners = 0;
            for (Future<Boolean> result : results) {
                if (result.get(60, TimeUnit.SECONDS)) winners++;
            }
            assertThat(winners).as("exactly one checkout may hold the last credit").isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        var active = java.util.stream.Stream.of(holds.current(f.intents().get(0).getId()),
                        holds.current(f.intents().get(1).getId()))
                .filter(java.util.Objects::nonNull).toList();
        assertThat(active).singleElement().satisfies(h -> {
            assertThat(h.status()).isEqualTo("ACTIVE");
            assertThat(h.amount()).isEqualByComparingTo(CREDIT);
            assertThat(h.portions()).singleElement()
                    .satisfies(p -> assertThat(p.amount()).isEqualByComparingTo(CREDIT));
        });
    }
}
