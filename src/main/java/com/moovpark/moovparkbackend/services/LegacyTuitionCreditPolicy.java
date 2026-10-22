package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import java.util.List;
import java.util.Objects;

/** Paid-point lots were never recorded. Never invent FIFO attribution for historical spending. */
public final class LegacyTuitionCreditPolicy {
    private LegacyTuitionCreditPolicy() {}

    public static String reviewReason(PointTopup topup, PointWallet wallet, List<PointLedgerEntry> ledger) {
        if (topup.getChannel() != PointTopupChannel.CREDIT || topup.getStatus() != PointTopupStatus.PAID
                || topup.getPaidPoints() <= 0 || topup.getBonusPoints() != 0
                || !Objects.equals(topup.getWalletId(), wallet.getId())
                || !Objects.equals(topup.getRootPartnerId(), wallet.getRootPartnerId())
                || wallet.getOwnerType() != PointWalletOwnerType.PARENT) return "TOPUP_OR_WALLET_MISMATCH";
        long paid = 0, bonus = 0;
        int lastId = 0, sources = 0;
        boolean seen = false, spending = false;
        for (var row : ledger) {
            if (row.getId() == null || row.getId() <= lastId || !Objects.equals(row.getWalletId(), wallet.getId())) {
                return "POINT_LEDGER_INCONSISTENT";
            }
            lastId = row.getId();
            paid += row.getPaidDelta(); bonus += row.getBonusDelta();
            if (paid < 0 || bonus < 0 || paid != row.getPaidAfter() || bonus != row.getBonusAfter()) {
                return "POINT_LEDGER_INCONSISTENT";
            }
            if (row.getEntryType() == PointLedgerEntryType.TOPUP && Objects.equals(row.getRefId(), topup.getId())) {
                if (row.getPaidDelta() != topup.getPaidPoints() || row.getBonusDelta() != 0) return "TOPUP_LEDGER_MISMATCH";
                sources++; seen = true;
            } else if (seen && row.getPaidDelta() < 0) {
                // A conversion of ANOTHER evidenced, untouched topup cannot consume this source.
                if (row.getEntryType() != PointLedgerEntryType.CREDIT_MIGRATION
                        || Objects.equals(row.getRefId(), topup.getId())) spending = true;
            }
        }
        if (paid != wallet.getPaidBalance() || bonus != wallet.getBonusBalance()) return "POINT_LEDGER_INCONSISTENT";
        if (sources != 1) return "TOPUP_LEDGER_MISMATCH";
        if (spending) return "PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE";
        return paid < topup.getPaidPoints() ? "POINT_LEDGER_INCONSISTENT" : null;
    }
}
