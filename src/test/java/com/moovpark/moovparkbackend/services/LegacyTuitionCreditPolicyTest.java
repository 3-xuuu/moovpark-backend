package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

class LegacyTuitionCreditPolicyTest {
    PointTopup topup = PointTopup.builder().id(10).rootPartnerId(1).walletId(20).channel(PointTopupChannel.CREDIT)
            .status(PointTopupStatus.PAID).paidPoints(100).build();
    PointWallet wallet = PointWallet.builder().id(20).rootPartnerId(1).ownerType(PointWalletOwnerType.PARENT)
            .status(PointWalletStatus.LOCKED).paidBalance(100).build();
    PointLedgerEntry row(int id, PointLedgerEntryType type, int delta, int after, Integer ref) {
        return PointLedgerEntry.builder().id(id).walletId(20).entryType(type).paidDelta(delta).paidAfter(after).refId(ref).build();
    }
    PointLedgerEntry source() { return row(1, PointLedgerEntryType.TOPUP, 100, 100, 10); }
    String reason(PointLedgerEntry... rows) { return LegacyTuitionCreditPolicy.reviewReason(topup, wallet, List.of(rows)); }

    @Test void untouchedCreditCanMoveFromLockedWalletWithoutProgram() { assertThat(reason(source())).isNull(); }
    @Test void bonusOnlySpendingDoesNotUseCredit() {
        var bonus = row(2, PointLedgerEntryType.BONUS_GRANT, 0, 100, null); bonus.setBonusDelta(5); bonus.setBonusAfter(5);
        var spend = row(3, PointLedgerEntryType.REDEEM, 0, 100, 50); spend.setBonusDelta(-5);
        assertThat(reason(source(), bonus, spend)).isNull();
    }
    @Test void laterTopupDoesNotHidePaidSpending() {
        wallet.setPaidBalance(150);
        assertThat(reason(source(), row(2, PointLedgerEntryType.REDEEM, -50, 50, 50),
                row(3, PointLedgerEntryType.TOPUP, 100, 150, 11))).isEqualTo("PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE");
    }
    @Test void multipleUnspentTopupsAreSafe() {
        wallet.setPaidBalance(200);
        assertThat(reason(source(), row(2, PointLedgerEntryType.TOPUP, 100, 200, 11))).isNull();
    }
    @Test void anotherEvidencedMigrationDoesNotConsumeThisLot() {
        assertThat(reason(source(), row(2, PointLedgerEntryType.TOPUP, 100, 200, 11),
                row(3, PointLedgerEntryType.CREDIT_MIGRATION, -100, 100, 11))).isNull();
    }
    @Test void paidActivityBeforeCreditDoesNotConsumeFutureLot() {
        assertThat(reason(row(1, PointLedgerEntryType.TOPUP, 100, 100, 11),
                row(2, PointLedgerEntryType.REFUND, -100, 0, null), row(3, PointLedgerEntryType.TOPUP, 100, 100, 10))).isNull();
    }
    @Test void spentThenVoidedRequiresEvidenceRatherThanAssumingReturnAttribution() {
        assertThat(reason(source(), row(2, PointLedgerEntryType.REDEEM, -50, 50, 50),
                row(3, PointLedgerEntryType.REDEEM_VOID, 50, 100, 50))).isEqualTo("PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE");
    }
    @Test void refundedCreditIsNotReissued() {
        wallet.setPaidBalance(0);
        assertThat(reason(source(), row(2, PointLedgerEntryType.REFUND, -100, 0, null)))
                .isEqualTo("PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE");
    }
    @Test void voidedCreditIsNotReissued() {
        topup.setStatus(PointTopupStatus.VOIDED);
        assertThat(reason(source())).isEqualTo("TOPUP_OR_WALLET_MISMATCH");
    }
    @Test void brokenIntermediateBalanceIsRejectedEvenWhenFinalBalanceMatches() {
        assertThat(reason(row(1, PointLedgerEntryType.TOPUP, 100, 99, 10)))
                .isEqualTo("POINT_LEDGER_INCONSISTENT");
    }
    @Test void walletMustMatchLedger() {
        wallet.setPaidBalance(101); assertThat(reason(source())).isEqualTo("POINT_LEDGER_INCONSISTENT");
    }
    @Test void missingOrDuplicateSourceNeedsReview() {
        wallet.setPaidBalance(0); assertThat(reason()).isEqualTo("TOPUP_LEDGER_MISMATCH");
        wallet.setPaidBalance(200);
        assertThat(reason(source(), row(2, PointLedgerEntryType.TOPUP, 100, 200, 10))).isEqualTo("TOPUP_LEDGER_MISMATCH");
    }
    @Test void paidAdjustmentCannotBeAssignedToCredit() {
        wallet.setPaidBalance(90);
        assertThat(reason(source(), row(2, PointLedgerEntryType.ADJUST, -10, 90, null)))
                .isEqualTo("PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE");
    }
    @Test void wrongRootAndBonusCreditNeedReview() {
        wallet.setRootPartnerId(2); assertThat(reason(source())).isEqualTo("TOPUP_OR_WALLET_MISMATCH");
        wallet.setRootPartnerId(1); topup.setBonusPoints(1);
        assertThat(reason(source())).isEqualTo("TOPUP_OR_WALLET_MISMATCH");
    }
}
