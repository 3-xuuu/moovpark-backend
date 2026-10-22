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
        assertThat(replay(90,topup(),row(2,PointLedgerEntryType.ADJUST,-10,90,null)).reason())
                .isEqualTo("PAID_ADJUSTMENT_REQUIRES_EVIDENCE");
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
}
