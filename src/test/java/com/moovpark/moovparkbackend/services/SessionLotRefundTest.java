package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.SessionLedgerRepository;
import com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SessionLotRefundTest {
    private final RevenueLedgerRepository revenues = mock(RevenueLedgerRepository.class);
    private final SessionLedgerRepository sessions = mock(SessionLedgerRepository.class);
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partners=mock(com.moovpark.moovparkbackend.repositories.PartnerRepository.class);
    private final RevenueLedgerServiceImpl service = new RevenueLedgerServiceImpl(null, revenues, sessions, partners, mock(com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository.class));

    private RevenueLedger original(int id, String gross) {
        var amount = new BigDecimal(gross);
        var row = RevenueLedger.builder().id(id).complexId(1).zoneId(2).custodianNodeId(1).grossAmount(amount)
                .zoneNet(amount.multiply(new BigDecimal("0.9"))).complexNet(amount.multiply(new BigDecimal("0.1")))
                .commissionRate(new BigDecimal("0.1")).build();
        when(revenues.findByIdForUpdate(id)).thenReturn(Optional.of(row));
        when(revenues.refundedForOriginal(id)).thenReturn(BigDecimal.ZERO);
        when(revenues.refundedComplexForOriginal(id)).thenReturn(BigDecimal.ZERO);
        return row;
    }

    @Test void refundFollowsLotValuesAndOriginalBranchAfterTransfer() {
        when(sessions.findAllById(any())).thenReturn(List.of(
                SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build(),
                SessionLedgerEntry.builder().id(20).refType("TOPUP_MANUAL").moovPassKeyId(200).build()));
        var reg = original(1, "1000000");
        var topup = original(2, "3000000");
        reg.setCurrencyCode("VND"); topup.setCurrencyCode("VND");
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE, 100)).thenReturn(List.of(reg));
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.MOOVPASS_TOPUP, 200)).thenReturn(List.of(topup));
        var sources = List.of(new SessionLotAccounting.Slice(10, 4, new BigDecimal("400000"), "VND"),
                new SessionLotAccounting.Slice(20, 10, new BigDecimal("3000000"), "VND"));

        service.recordSessionLotRefund(sources, new BigDecimal("3400000"), 500, "withdraw after transfer");

        var rows = ArgumentCaptor.forClass(RevenueLedger.class);
        verify(revenues, times(2)).save(rows.capture());
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getGrossAmount)
                .containsExactly(new BigDecimal("-400000.00"), new BigDecimal("-3000000.00"));
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-400000"),new BigDecimal("-3000000"));
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getReversesEntryId).containsExactly(1, 2);
        assertThat(rows.getAllValues()).allSatisfy(r -> {
            assertThat(r.getCurrencyCode()).isEqualTo("VND");
            assertThat(r.getZoneId()).isEqualTo(2);
            assertThat(r.getCustodianNodeId()).isEqualTo(1);
            assertThat(r.getComplexNet().add(r.getZoneNet())).isEqualByComparingTo(r.getGrossAmount());
        });
        var order = inOrder(revenues);
        order.verify(revenues).findByIdForUpdate(1);
        order.verify(revenues).findByIdForUpdate(2);
    }

    @Test void exitCreditPreservesFundingForEachOriginal() {
        when(sessions.findAllById(any())).thenReturn(List.of(SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build()));
        var reg=original(1,"1000000");
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE,100)).thenReturn(List.of(reg));
        var funding=service.recordSessionLotCredit(List.of(new SessionLotAccounting.Slice(10,7,new BigDecimal("700000"),"VND")),
                new BigDecimal("700000"),500,"tuition credit");
        assertThat(funding).singleElement().satisfies(f -> {
            assertThat(f.sourceRevenueId()).isEqualTo(1);assertThat(f.custodianNodeId()).isEqualTo(1);
            assertThat(f.amount()).isEqualByComparingTo("700000");
        });
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(revenues).save(rows.capture());
        assertThat(rows.getValue().getGrossAmount()).isEqualByComparingTo("-700000");
        assertThat(rows.getValue().getCashMovementAmount()).isEqualByComparingTo("0");
    }

    @Test void priorRefundsCapTheOriginalEvenWhenSessionMovesToAnotherCard() {
        when(sessions.findAllById(any())).thenReturn(List.of(SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build()));
        var reg = original(1, "1000000");
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE, 100)).thenReturn(List.of(reg));
        when(revenues.refundedForOriginal(1)).thenReturn(new BigDecimal("800000"));
        assertThatThrownBy(() -> service.recordSessionLotRefund(List.of(new SessionLotAccounting.Slice(10, 4, new BigDecimal("400000"), "VND")),
                new BigDecimal("400000"), 501, "retry elsewhere"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("already been refunded");
    }

    @Test void missingRevenueEvidenceFailsInsteadOfSilentlyDroppingARefund() {
        when(sessions.findAllById(any())).thenReturn(List.of(SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build()));
        assertThatThrownBy(() -> service.recordSessionLotRefund(List.of(new SessionLotAccounting.Slice(10, 1, new BigDecimal("100"), "VND")),
                new BigDecimal("100"), 501, "missing"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("no revenue evidence");
        verify(revenues, never()).save(any());
    }

    @Test void repeatedSmallRefundsKeepTheCumulativeBranchSplit() {
        when(sessions.findAllById(any())).thenReturn(List.of(SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build()));
        var reg = original(1, "0.03");
        reg.setCurrencyCode("USD");
        reg.setComplexNet(new BigDecimal("0.01")); reg.setZoneNet(new BigDecimal("0.02"));
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE, 100)).thenReturn(List.of(reg));
        when(revenues.refundedForOriginal(1)).thenReturn(new BigDecimal("0.02"));
        when(revenues.refundedComplexForOriginal(1)).thenReturn(new BigDecimal("0.01"));
        service.recordSessionLotRefund(List.of(new SessionLotAccounting.Slice(10, 1, new BigDecimal("0.01"), "USD")),
                new BigDecimal("0.01"), 501, "final cent");
        var rows = ArgumentCaptor.forClass(RevenueLedger.class);
        verify(revenues).save(rows.capture());
        assertThat(rows.getValue().getCurrencyCode()).isEqualTo("USD");
        assertThat(rows.getValue().getComplexNet()).isZero();
        assertThat(rows.getValue().getZoneNet()).isEqualByComparingTo("-0.01");
    }

    private void sourceForTransfer() {
        when(sessions.findAllById(any())).thenReturn(List.of(SessionLedgerEntry.builder().id(10).refType("REGISTRATION").refId(100).build()));
        var reg=original(1,"1000000");
        when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE,100)).thenReturn(List.of(reg));
        var branch=com.moovpark.moovparkbackend.models.Partner.builder().parentId(1)
                .type(com.moovpark.moovparkbackend.models.enums.PartnerType.PARTNER).commissionPercent(new BigDecimal("20")).build();
        branch.setId(3);when(partners.findById(3)).thenReturn(Optional.of(branch));
    }

    @Test void creditTransferCombinesCarriedAndAppliedFundingWithoutCashAttribution() {
        sourceForTransfer();
        var transfer=com.moovpark.moovparkbackend.models.EnrollmentTransfer.builder().id(90).sourceValue(new BigDecimal("800000"))
                .destinationValue(new BigDecimal("1600000")).difference(new BigDecimal("800000")).currencyCode("VND").build();
        var credit=service.recordSessionLotTransferWithCredit(List.of(new SessionLotAccounting.Slice(10,8,new BigDecimal("800000"),"VND")),
                transfer,3,List.of(new RevenueLedgerService.CreditFunding(201,2,new BigDecimal("600000")),
                        new RevenueLedgerService.CreditFunding(202,4,new BigDecimal("200000"))));
        assertThat(credit).isEmpty();
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(revenues,times(4)).save(rows.capture());
        var incoming=rows.getAllValues().stream().filter(r -> r.getSourceType()==RevenueSourceType.ENROLLMENT_TRANSFER_IN).toList();
        assertThat(incoming).allSatisfy(r -> assertThat(r.getCurrencyCode()).isEqualTo("VND"));
        assertThat(rows.getAllValues().get(0).getCurrencyCode()).isNull();
        assertThat(incoming).extracting(RevenueLedger::getCustodianNodeId).containsExactly(1,2,4);
        assertThat(incoming).extracting(RevenueLedger::getGrossAmount).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("800000"),new BigDecimal("600000"),new BigDecimal("200000"));
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO);
        assertThat(incoming).allSatisfy(r -> {assertThat(r.getZoneId()).isEqualTo(3);assertThat(r.getSourceRefId()).isEqualTo(90);});
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("800000");
    }
    @Test void creditTransferRejectsMissingDifferenceFundingBeforeRevenueWrites() {
        var transfer=com.moovpark.moovparkbackend.models.EnrollmentTransfer.builder().id(90).sourceValue(new BigDecimal("800000"))
                .destinationValue(new BigDecimal("1600000")).difference(new BigDecimal("800000")).currencyCode("VND").build();
        assertThatThrownBy(() -> service.recordSessionLotTransferWithCredit(List.of(),transfer,3,
                List.of(new RevenueLedgerService.CreditFunding(201,2,new BigDecimal("799999")))))
                .hasMessageContaining("Credit funding");
        verify(revenues,never()).save(any());
    }

    @Test void higherPriceMovesOldValueToNewBranchAndPreservesCustodyOfOldAndNewCash() {
        sourceForTransfer();
        var transfer=com.moovpark.moovparkbackend.models.EnrollmentTransfer.builder().id(90).sourceValue(new BigDecimal("800000"))
                .destinationValue(new BigDecimal("1600000")).difference(new BigDecimal("800000")).currencyCode("VND").build();
        var credit=service.recordSessionLotTransfer(List.of(new SessionLotAccounting.Slice(10,8,new BigDecimal("800000"),"VND")),transfer,3,4);
        assertThat(credit).isEmpty();
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(revenues,times(3)).save(rows.capture());
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getSourceType)
                .containsExactly(RevenueSourceType.ENROLLMENT_TRANSFER_OUT,RevenueSourceType.ENROLLMENT_TRANSFER_IN,RevenueSourceType.ENROLLMENT_TRANSFER_IN);
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCurrencyCode).containsExactly(null,"VND","VND");
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getZoneId).containsExactly(2,3,3);
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCustodianNodeId).containsExactly(1,1,4);
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(BigDecimal.ZERO,BigDecimal.ZERO,new BigDecimal("800000"));
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("800000");
        assertThat(RevenueSourceType.ENROLLMENT_TRANSFER_OUT.isReversal()).isFalse();
    }

    @Test void cheaperClassKeepsTheDifferenceAsTuitionLiabilityAtTheOriginalCustodian() {
        sourceForTransfer();
        var transfer=com.moovpark.moovparkbackend.models.EnrollmentTransfer.builder().id(90).sourceValue(new BigDecimal("800000"))
                .destinationValue(new BigDecimal("400000")).difference(new BigDecimal("-400000")).build();
        var credit=service.recordSessionLotTransfer(List.of(new SessionLotAccounting.Slice(10,8,new BigDecimal("800000"),"VND")),transfer,3,null);
        assertThat(credit).containsExactly(new RevenueLedgerService.CreditFunding(1,1,new BigDecimal("400000")));
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(revenues,times(2)).save(rows.capture());
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("-400000");
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(BigDecimal.ZERO,BigDecimal.ZERO);
    }

    @Test void tinySourcesDoNotPushTheRoundingResidualBeyondOneSource() {
        var originals=new java.util.ArrayList<RevenueLedger>();
        var origins=new java.util.ArrayList<SessionLedgerEntry>();
        var sources=new java.util.ArrayList<SessionLotAccounting.Slice>();
        for(int id=1;id<=3;id++) {
            var original=original(id,"0.01");originals.add(original);
            origins.add(SessionLedgerEntry.builder().id(10+id).refType("REGISTRATION").refId(100+id).build());
            sources.add(new SessionLotAccounting.Slice(10+id,1,new BigDecimal("0.01"),"USD"));
            when(revenues.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.REGISTRATION_FEE,100+id)).thenReturn(List.of(original));
        }
        when(sessions.findAllById(any())).thenReturn(origins);
        var seller=com.moovpark.moovparkbackend.models.Partner.builder().type(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER).build();
        seller.setId(1);when(partners.findById(1)).thenReturn(Optional.of(seller));
        var transfer=com.moovpark.moovparkbackend.models.EnrollmentTransfer.builder().id(90).sourceValue(new BigDecimal("0.03"))
                .destinationValue(new BigDecimal("0.02")).difference(new BigDecimal("-0.01")).build();
        var credit=service.recordSessionLotTransfer(sources,transfer,1,null);
        assertThat(credit.stream().map(RevenueLedgerService.CreditFunding::amount).reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("0.01");
    }

    @Test void sameExitDoesNotRecordTheRefundTwice() {
        when(revenues.existsBySourceTypeAndSourceRefId(RevenueSourceType.ENROLLMENT_REFUND, 500)).thenReturn(true);
        service.recordSessionLotRefund(List.of(), new BigDecimal("100"), 500, "retry");
        verifyNoInteractions(sessions);
        verify(revenues, never()).save(any());
    }
}
