package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.SessionLedgerEntry;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class SessionLotAccountingTest {
    private SessionLedgerEntry lot(int id, int quantity, String amount) {
        return SessionLedgerEntry.builder().id(id).studentId(1).classId(1).moovPassKeyId(1)
                .entryType(LedgerEntryType.PURCHASE).quantity(quantity).lotAmount(amount == null ? null : new BigDecimal(amount))
                .lotCurrency("VND").refType("REGISTRATION").refId(100 + id).build();
    }
    private SessionLedgerEntry movement(int quantity, LedgerEntryType type, Integer schedule) {
        return SessionLedgerEntry.builder().studentId(1).classId(1).moovPassKeyId(1).quantity(quantity)
                .entryType(type).classScheduleId(schedule).build();
    }
    private SessionLotAccounting.Valuation value(SessionLedgerEntry... entries) {
        return SessionLotAccounting.value(List.of(entries), List.of(1));
    }

    @Test void fifoKeepsTheExpensiveTopupInsteadOfAveragingIt() {
        var v = value(lot(1, 10, "1000000"), lot(2, 10, "3000000"), movement(-6, LedgerEntryType.CONSUME, 1));
        assertThat(v.remainingValue()).isEqualByComparingTo("3400000");
        assertThat(v.consumedValue()).isEqualByComparingTo("600000");
        assertThat(v.acquiredValue()).isEqualByComparingTo("4000000");
        assertThat(v.paidRemaining()).isEqualTo(14);
        assertThat(v.complete()).isTrue();
    }

    @Test void expensiveFirstDoesNotOverRefundAnAveragePrice() {
        var v = value(lot(1, 10, "3000000"), lot(2, 10, "1000000"), movement(-6, LedgerEntryType.CONSUME, 1));
        assertThat(v.remainingValue()).isEqualByComparingTo("2200000");
    }

    @Test void giftsHaveZeroValueAndAreConsumedInTheirActualOrder() {
        var v = value(lot(1, 5, "0"), lot(2, 10, "2000000"), movement(-6, LedgerEntryType.CONSUME, 1));
        assertThat(v.remainingValue()).isEqualByComparingTo("1800000");
        assertThat(v.paidSessions()).isEqualTo(10);
        assertThat(v.paidRemaining()).isEqualTo(9);
    }

    @Test void correctionRestoresOriginalPriceAndFifoPosition() {
        var rows = new ArrayList<>(List.of(lot(1, 1, "100000"), movement(-1, LedgerEntryType.CONSUME, 11),
                lot(2, 1, "300000"), movement(-1, LedgerEntryType.CONSUME, 12),
                movement(1, LedgerEntryType.CONSUME_REVERSAL, 11)));
        assertThat(SessionLotAccounting.value(rows, List.of(1)).remainingValue()).isEqualByComparingTo("100000");
        rows.add(lot(3, 1, "500000"));
        rows.add(movement(-1, LedgerEntryType.CONSUME, 13));
        assertThat(SessionLotAccounting.value(rows, List.of(1)).remainingValue()).isEqualByComparingTo("500000");
        rows.add(movement(1, LedgerEntryType.CONSUME_REVERSAL, 12));
        assertThat(SessionLotAccounting.value(rows, List.of(1)).remainingValue()).isEqualByComparingTo("800000");
    }

    @Test void debtConsumesTheNextPurchaseAndCorrectionRefundsItsActualPrice() {
        var rows = new ArrayList<>(List.of(movement(-1, LedgerEntryType.CONSUME, 11), lot(1, 2, "600000")));
        assertThat(SessionLotAccounting.value(rows, List.of(1)).remainingValue()).isEqualByComparingTo("300000");
        rows.add(movement(1, LedgerEntryType.CONSUME_REVERSAL, 11));
        assertThat(SessionLotAccounting.value(rows, List.of(1)).remainingValue()).isEqualByComparingTo("600000");
    }

    @Test void cancellingUnpaidDebtDoesNotConsumeAReceivedPurchase() {
        var v = value(movement(-1, LedgerEntryType.CONSUME, 11), movement(1, LedgerEntryType.CONSUME_REVERSAL, 11), lot(1, 2, "600000"));
        assertThat(v.remainingValue()).isEqualByComparingTo("600000");
        assertThat(v.balance()).isEqualTo(2);
    }

    @Test void wholeLotAndTransferRetainTheRoundingResidual() {
        var source = List.of(lot(1, 3, "1000000"), movement(-1, LedgerEntryType.CONSUME, 11));
        var before = SessionLotAccounting.value(source, List.of(1));
        var portions = SessionLotAccounting.transferLots(source, 1, 2);
        var incoming = new ArrayList<SessionLedgerEntry>();
        int id = 10;
        for (var p : portions) {
            incoming.add(SessionLedgerEntry.builder().id(id++).moovPassKeyId(2).entryType(LedgerEntryType.TRANSFER_IN)
                    .quantity(p.quantity()).lotAmount(p.amount()).lotCurrency(p.currency()).sourceLotId(p.sourceLotId()).build());
        }
        var after = SessionLotAccounting.value(incoming, List.of(2));
        assertThat(after.remainingValue()).isEqualByComparingTo(before.remainingValue());
        assertThat(after.remainingLots()).allMatch(p -> p.sourceLotId() == 1);
        assertThat(value(lot(1, 3, "1000000")).remainingValue()).isEqualByComparingTo("1000000");
    }

    @Test void forfeitureRemovesBothFreeAndPaidUnitsWithoutCreatingValue() {
        var v = value(lot(1, 2, "100000"), lot(2, 1, "0"), movement(-3, LedgerEntryType.FORFEIT, null));
        assertThat(v.remainingValue()).isZero();
        assertThat(v.balance()).isZero();
    }

    @Test void unknownHistoryAndMixedCurrenciesAreExplicit() {
        assertThat(value(lot(1, 2, null)).complete()).isFalse();
        var usd = lot(2, 1, "50"); usd.setLotCurrency("USD");
        var mixed = value(lot(1, 2, "100000"), usd);
        assertThat(mixed.mixedCurrencies()).isTrue();
        assertThat(mixed.complete()).isFalse();
        assertThat(mixed.currency()).isNull();
        assertThat(mixed.remainingValue()).isZero();
    }

    @Test void tinyPaidLotStillCountsEveryPurchasedSessionForPolicyThresholds() {
        var v = value(lot(1, 10, "0.01"), movement(-1, LedgerEntryType.CONSUME, 11));
        assertThat(v.paidSessions()).isEqualTo(10);
        assertThat(v.paidRemaining()).isEqualTo(9);
    }

    @Test void transferringMoreThanTheLedgerBalanceIsRejected() {
        assertThatThrownBy(() -> SessionLotAccounting.transferLots(List.of(lot(1, 2, "100")), 1, 3))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test void lotPolicyUsesExactUnusedMoneyAndTheCurrencyMinorUnit() {
        var policy = new EnrollmentExitPolicy(50, 0);
        assertThat(policy.suggestLots(new BigDecimal("4000000"), new BigDecimal("3400000"), 20, 6, 14, "VND", 50, 0).amount())
                .isEqualByComparingTo("3400000");
        assertThat(policy.suggestLots(new BigDecimal("1000000"), new BigDecimal("666666.67"), 3, 1, 2, "VND", 50, 0).amount())
                .isEqualByComparingTo("666666");
        assertThat(policy.suggestLots(new BigDecimal("100"), new BigDecimal("100"), 10, 0, 10, "USD", 50, 5).amount())
                .isEqualByComparingTo("95.00");
        assertThat(policy.suggestLots(new BigDecimal("100"), new BigDecimal("40"), 10, 6, 4, "USD", 50, 0).amount()).isZero();
    }
}
