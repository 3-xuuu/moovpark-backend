package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class LegacyPaidPointAccountingTest {
    private PointLedgerEntry row(int id,PointLedgerEntryType type,int delta,int after,Integer ref) {
        return PointLedgerEntry.builder().id(id).walletId(20).entryType(type).paidDelta(delta).paidAfter(after).refId(ref).build();
    }
    private LegacyPaidPointAccounting.Result replay(int balance,PointLedgerEntry... ledger) {
        return LegacyPaidPointAccounting.replay(PointWallet.builder().id(20).paidBalance(balance).build(),List.of(ledger));
    }
    private PointLedgerEntry topup() {return row(1,PointLedgerEntryType.TOPUP,100,100,10);}
    @Test void singleSourcePartialSpendingIsProvable() {
        var result=replay(60,topup(),row(2,PointLedgerEntryType.REDEEM,-40,60,50));
        assertThat(result.complete()).isTrue();assertThat(result.remainingByTopup()).containsExactlyEntriesOf(Map.of(10,60));
    }
    @Test void multipleSourcesPartialSpendingNeedsEvidence() {
        var result=replay(160,topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.REDEEM,-40,160,50));
        assertThat(result.reason()).isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");assertThat(result.entryId()).isEqualTo(3);
        assertThat(result.availableAtEntry()).containsEntry(10,100).containsEntry(11,100);
        assertThat(result.remainingByTopup()).isEmpty();
    }
    @Test void manualReductionAlwaysNeedsReviewedEvidenceEvenWithOneSource() {
        var single=replay(60,topup(),row(2,PointLedgerEntryType.ADJUST,-40,60,null));
        assertThat(single.reason()).isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");assertThat(single.entryId()).isEqualTo(2);
        assertThat(single.availableAtEntry()).containsExactlyEntriesOf(Map.of(10,100));
        var singleReviewed=LegacyPaidPointAccounting.replay(PointWallet.builder().id(20).paidBalance(60).build(),
                List.of(topup(),row(2,PointLedgerEntryType.ADJUST,-40,60,null)),Map.of(2,Map.of(10,40)));
        assertThat(singleReviewed.complete()).isTrue();assertThat(singleReviewed.remainingByTopup()).containsExactlyEntriesOf(Map.of(10,60));
        var several=replay(160,topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.ADJUST,-40,160,null));
        assertThat(several.reason()).isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");assertThat(several.entryId()).isEqualTo(3);
        var reviewed=LegacyPaidPointAccounting.replay(PointWallet.builder().id(20).paidBalance(160).build(),
                List.of(topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.ADJUST,-40,160,null)),
                Map.of(3,Map.of(10,15,11,25)));
        assertThat(reviewed.complete()).isTrue();assertThat(reviewed.remainingByTopup()).containsEntry(10,85).containsEntry(11,75);
    }
    @Test void manualIncreaseOfPaidPointsStillHasNoMoneySourceAndStops() {
        var result=replay(150,topup(),row(2,PointLedgerEntryType.ADJUST,50,150,null));
        assertThat(result.reason()).isEqualTo("PAID_ADJUSTMENT_REQUIRES_EVIDENCE");assertThat(result.entryId()).isEqualTo(2);
    }
    @Test void manualReductionIsNotAnOrderSoItCannotBeReturnedByAVoid() {
        var result=LegacyPaidPointAccounting.replay(PointWallet.builder().id(20).paidBalance(100).build(),
                List.of(topup(),row(2,PointLedgerEntryType.ADJUST,-40,60,50),row(3,PointLedgerEntryType.REDEEM_VOID,40,100,50)),
                Map.of(2,Map.of(10,40)));
        assertThat(result.reason()).isEqualTo("POINT_RETURN_SOURCE_MISMATCH");
    }
    @Test void drainingAllSourcesHasExactAttributionWithoutFifo() {
        var result=replay(0,topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.REDEEM,-200,0,50));
        assertThat(result.complete()).isTrue();assertThat(result.remainingByTopup()).containsEntry(10,0).containsEntry(11,0);
    }
    @Test void cancelledOrderReturnsExactOriginalSources() {
        var result=replay(200,topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),
                row(3,PointLedgerEntryType.REDEEM,-200,0,50),row(4,PointLedgerEntryType.REDEEM_VOID,200,200,50));
        assertThat(result.complete()).isTrue();assertThat(result.remainingByTopup()).containsEntry(10,100).containsEntry(11,100);
    }
    @Test void laterReturnDoesNotReissueAlreadyConvertedPoints() {
        var result=replay(40,topup(),row(2,PointLedgerEntryType.REDEEM,-40,60,50),
                row(3,PointLedgerEntryType.CREDIT_MIGRATION,-60,0,10),row(4,PointLedgerEntryType.REDEEM_VOID,40,40,50));
        assertThat(result.remainingByTopup()).containsEntry(10,40);
    }
    @Test void originalTopupCannotBeVoidedUsingAnotherSourceBalance() {
        var result=replay(60,topup(),row(2,PointLedgerEntryType.REDEEM,-40,60,50),
                row(3,PointLedgerEntryType.TOPUP,100,160,11),row(4,PointLedgerEntryType.TOPUP_VOID,-100,60,10));
        assertThat(result.reason()).isEqualTo("POINT_SOURCE_OVERDRAWN");
    }
    @Test void duplicateReturnIsRejected() {
        var result=replay(140,topup(),row(2,PointLedgerEntryType.REDEEM,-40,60,50),
                row(3,PointLedgerEntryType.REDEEM_VOID,40,100,50),row(4,PointLedgerEntryType.REDEEM_VOID,40,140,50));
        assertThat(result.reason()).isEqualTo("POINT_RETURN_SOURCE_MISMATCH");
    }
    @Test void returnWithWrongAmountOrMissingOrderIsRejected() {
        assertThat(replay(101,topup(),row(2,PointLedgerEntryType.REDEEM_VOID,1,101,50)).reason())
                .isEqualTo("POINT_RETURN_SOURCE_MISMATCH");
        assertThat(replay(90,topup(),row(2,PointLedgerEntryType.REDEEM,-40,60,50),
                row(3,PointLedgerEntryType.REDEEM_VOID,30,90,50)).reason()).isEqualTo("POINT_RETURN_SOURCE_MISMATCH");
    }
    @Test void partialRefundAndFullRefundRemoveEntitlement() {
        assertThat(replay(60,topup(),row(2,PointLedgerEntryType.REFUND,-40,60,null)).remainingByTopup()).containsEntry(10,60);
        assertThat(replay(0,topup(),row(2,PointLedgerEntryType.REFUND,-100,0,null)).remainingByTopup()).containsEntry(10,0);
    }
    @Test void paidAdjustmentsRequireExternalEvidence() {
        assertThat(replay(110,topup(),row(2,PointLedgerEntryType.ADJUST,10,110,null)).reason())
                .isEqualTo("PAID_ADJUSTMENT_REQUIRES_EVIDENCE");
        // A reduction can be explained by reviewed allocation evidence; an increase has no money source and cannot.
        assertThat(replay(90,topup(),row(2,PointLedgerEntryType.ADJUST,-10,90,null)).reason())
                .isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");
    }
    @Test void duplicateTopupAndBrokenBalanceNeedReview() {
        assertThat(replay(200,topup(),row(2,PointLedgerEntryType.TOPUP,100,200,10)).reason()).isEqualTo("TOPUP_LEDGER_MISMATCH");
        assertThat(replay(100,row(1,PointLedgerEntryType.TOPUP,100,99,10)).reason()).isEqualTo("POINT_LEDGER_INCONSISTENT");
    }
    @Test void bonusOnlyEntriesDoNotConsumePaidSource() {
        var bonus=row(2,PointLedgerEntryType.BONUS_GRANT,0,100,null);bonus.setBonusDelta(5);bonus.setBonusAfter(5);
        var spend=row(3,PointLedgerEntryType.REDEEM,0,100,50);spend.setBonusDelta(-5);
        assertThat(replay(100,topup(),bonus,spend).remainingByTopup()).containsEntry(10,100);
    }
    @Test void cumulativeRoundingKeepsFinalCentAcrossReturns() {
        var first=LegacyTuitionCreditService.conversionAmount(new BigDecimal("10.01"),"USD",100,0,60,BigDecimal.ZERO);
        var second=LegacyTuitionCreditService.conversionAmount(new BigDecimal("10.01"),"USD",100,60,40,first);
        assertThat(first).isEqualByComparingTo("6.00");assertThat(second).isEqualByComparingTo("4.01");
        assertThat(first.add(second)).isEqualByComparingTo("10.01");
    }
    @Test void zeroDecimalCurrencyUsesWholeUnits() {
        var first=LegacyTuitionCreditService.conversionAmount(new BigDecimal("1001"),"VND",100,0,60,BigDecimal.ZERO);
        var second=LegacyTuitionCreditService.conversionAmount(new BigDecimal("1001"),"VND",100,60,40,first);
        assertThat(first).isEqualByComparingTo("600");assertThat(second).isEqualByComparingTo("401");
    }

    private List<PointLedgerEntry> mixed() {
        return List.of(topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.REDEEM,-80,120,50));
    }
    private LegacyPaidPointAccounting.Result reviewed(int balance,List<PointLedgerEntry> rows,Map<Integer,Map<Integer,Integer>> reviews) {
        return LegacyPaidPointAccounting.replay(PointWallet.builder().id(20).paidBalance(balance).build(),rows,reviews);
    }
    @Test void reviewedMixedDebitUsesAttestedSourcesWithoutFifo() {
        var result=reviewed(120,mixed(),Map.of(3,Map.of(10,30,11,50)));
        assertThat(result.complete()).isTrue();assertThat(result.remainingByTopup()).containsEntry(10,70).containsEntry(11,50);
    }
    @Test void voidRestoresExactlyReviewedSourcesDespiteLaterTopup() {
        var rows=new ArrayList<>(mixed());rows.add(row(4,PointLedgerEntryType.TOPUP,100,220,12));
        rows.add(row(5,PointLedgerEntryType.REDEEM_VOID,80,300,50));
        var result=reviewed(300,rows,Map.of(3,Map.of(10,30,11,50)));
        assertThat(result.remainingByTopup()).containsEntry(10,100).containsEntry(11,100).containsEntry(12,100);
    }
    @Test void reviewedQuantityMustMatchDebitAndAvailableSource() {
        assertThat(reviewed(120,mixed(),Map.of(3,Map.of(10,79))).reason()).isEqualTo("POINT_REVIEW_ALLOCATION_MISMATCH");
        assertThat(reviewed(120,mixed(),Map.of(3,Map.of(12,80))).reason()).isEqualTo("POINT_REVIEW_ALLOCATION_MISMATCH");
        assertThat(reviewed(120,mixed(),Map.of(3,Map.of(10,-1,11,81))).reason()).isEqualTo("POINT_REVIEW_ALLOCATION_MISMATCH");
    }
    @Test void reviewingOneDebitExposesNextAmbiguityWithoutGuessing() {
        var rows=new ArrayList<>(mixed());rows.add(row(4,PointLedgerEntryType.REDEEM,-20,100,51));
        var result=reviewed(100,rows,Map.of(3,Map.of(10,30,11,50)));
        assertThat(result.reason()).isEqualTo("POINT_LOT_ALLOCATION_REQUIRED");assertThat(result.entryId()).isEqualTo(4);
        assertThat(result.availableAtEntry()).containsEntry(10,70).containsEntry(11,50);
    }
    @Test void reviewedRefundIsNotRestoredAsOrderCancellation() {
        var rows=List.of(topup(),row(2,PointLedgerEntryType.TOPUP,100,200,11),row(3,PointLedgerEntryType.REFUND,-80,120,50),
                row(4,PointLedgerEntryType.REDEEM_VOID,80,200,50));
        assertThat(reviewed(200,rows,Map.of(3,Map.of(10,30,11,50))).reason()).isEqualTo("POINT_RETURN_SOURCE_MISMATCH");
    }
    @Test void reviewForUnrelatedEntryCannotBeIgnored() {
        assertThat(reviewed(100,List.of(topup()),Map.of(1,Map.of(10,100))).reason()).isEqualTo("POINT_REVIEW_ALLOCATION_MISMATCH");
    }
}
