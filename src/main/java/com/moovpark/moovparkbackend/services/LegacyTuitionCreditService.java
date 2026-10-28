package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.points.PointWalletService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor
public class LegacyTuitionCreditService {
    private final PointTopupRepository topups;
    private final PointWalletRepository wallets;
    private final PointLedgerEntryRepository points;
    private final EnrollmentExitRepository exits;
    private final StudentRepository students;
    private final PartnerRepository partners;
    private final RevenueLedgerRepository revenue;
    private final TuitionCreditEntryRepository credits;
    private final TuitionCreditAccountRepository accounts;
    private final LegacyTuitionCreditMigrationRepository migrations;
    private final LegacyTuitionCreditConversionRepository conversions;
    private final LegacyPointAllocationReviewRepository allocationReviews;
    private final LegacyPointAllocationDisputeService disputes;
    private final LegacyPointAllocationCorrectionService corrections;
    private final PointWalletService walletService;
    private final EntityManager entityManager;

    public record Review(Integer topupId, Integer exitId, Integer studentId, String status, String reason,
                         int points, BigDecimal amount, String currencyCode, String quoteHash) {}
    private record Evidence(Review review, PointWallet wallet, EnrollmentExit exit, RevenueLedger source,
                            boolean partial, BigDecimal previouslyConverted) {}

    public record PointHistory(Integer walletId, LegacyPaidPointAccounting.Result accounting,String reviewHash,
                               List<LegacyPointAllocationService.Evidence> reviews,
                               LegacyPointAllocationDisputeService.Dispute dispute,
                               LegacyPointAllocationCorrectionService.Correction correction) {}

    @Transactional(readOnly = true)
    public PointHistory pointHistory(Integer root, Integer topupId) {
        var topup=requireTopup(root,topupId,false);
        var wallet=wallets.findById(topup.getWalletId()).filter(w -> Objects.equals(w.getRootPartnerId(),root))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        var ledger=points.findByWalletIdOrderByIdAsc(wallet.getId());
        var correction=corrections.current(wallet.getId());
        var snapshot=LegacyPointAllocationService.snapshot(wallet,ledger,
                allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(wallet.getId()),correction);
        var dispute=disputes.current(wallet.getId());
        if (!pointReceiptsMatch(ledger)) return new PointHistory(wallet.getId(),new LegacyPaidPointAccounting.Result(
                Map.of(),"POINT_CONVERSION_RECEIPT_MISMATCH",null,Map.of()),snapshot.reviewHash(),snapshot.reviews(),dispute,correction);
        return new PointHistory(wallet.getId(),snapshot.accounting(),snapshot.reviewHash(),snapshot.reviews(),dispute,correction);
    }

    /** Bounded report; unknown and already voided rows remain visible for reconciliation. */
    @Transactional(readOnly = true)
    public Page<Review> report(Integer root, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new BusinessException("Use a page size between 1 and 100.");
        return topups.findByRootPartnerIdAndChannelOrderByIdAsc(root, PointTopupChannel.CREDIT, PageRequest.of(page, size))
                .map(t -> inspect(t, null).review());
    }

    @Transactional(readOnly = true)
    public Review preview(Integer root, Integer topupId) {
        return inspect(requireTopup(root, topupId, false), null).review();
    }

    /** Same lock order as topup corrections: topup, refreshed wallet, original revenue. */
    @Transactional
    public Review migrate(Integer root, Integer topupId, String quoteHash, Integer actor) {
        var topup = requireTopup(root, topupId, true);
        var wallet = wallets.findById(topup.getWalletId()).orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        var existing = migrations.findById(topupId).orElse(null);
        if (existing != null) {
            if (existing.getQuoteHash()!=null && !existing.getQuoteHash().equals(quoteHash)) {
                throw new BusinessException("LEGACY_CREDIT_QUOTE_CHANGED", "This credit was converted with a different quote.");
            }
            return migrated(topup, existing);
        }
        if (quoteHash!=null) {
            var replay=conversions.findByTopupIdAndQuoteHash(topupId,quoteHash).orElse(null);
            if (replay!=null) return converted(topup,replay);
        }
        if (disputes.isDisputed(wallet.getId()))
            throw new BusinessException("LEGACY_CREDIT_DISPUTED","This wallet has disputed allocation evidence.");
        var evidence = inspect(topup, wallet);
        var review = evidence.review();
        if (!"READY".equals(review.status())) throw new BusinessException("LEGACY_CREDIT_REVIEW_REQUIRED", review.reason());
        if (quoteHash == null || !quoteHash.equals(review.quoteHash())) {
            throw new BusinessException("LEGACY_CREDIT_QUOTE_CHANGED", "Re-open reconciliation before converting this credit.");
        }
        var original = revenue.findByIdForUpdate(evidence.source().getId()).orElseThrow();
        entityManager.refresh(original, LockModeType.PESSIMISTIC_WRITE);
        if (revenue.refundedForOriginal(original.getId()).compareTo(evidence.previouslyConverted()) != 0) {
            throw new BusinessException("LEGACY_CREDIT_REVIEW_REQUIRED", "SOURCE_ALREADY_DISPOSED");
        }
        accounts.ensureAccount(evidence.exit().getStudentId(), root);
        var account = accounts.lockAccount(evidence.exit().getStudentId()).orElseThrow();
        if (!root.equals(account.getRootTenantId()) || !exitCreditsMatch(evidence.exit().getId(),
                conversions.findByTopupIdOrderByPointLedgerIdAsc(topupId))) {
            throw new BusinessException("LEGACY_CREDIT_REVIEW_REQUIRED", "CREDIT_ACCOUNT_OR_EXIT_MISMATCH");
        }
        var debit = evidence.partial()
                ? walletService.migrateTuitionCredit(wallet.getId(),review.points(),topupId,actor,"tuition-credit-part-"+topupId+"-"+
                    points.findByWalletIdOrderByIdAsc(wallet.getId()).getLast().getId())
                : walletService.migrateTuitionCredit(wallet.getId(), review.points(), topupId, actor);
        var reversal = revenue.save(RevenueLedger.builder().occurredAt(LocalDateTime.now())
                .complexId(original.getComplexId()).zoneId(original.getZoneId()).custodianNodeId(original.getCustodianNodeId())
                .sourceType(RevenueSourceType.POINT_CREDIT_MIGRATION).sourceRefId(topupId).reversesEntryId(original.getId())
                .currencyCode(original.getCurrencyCode())
                // C12: converting point revenue into tuition credit liability moves no cash.
                .cashMovementAmount(BigDecimal.ZERO)
                .grossAmount(review.amount().negate()).commissionRate(original.getCommissionRate())
                .zoneNet(BigDecimal.ZERO).complexNet(review.amount().negate())
                .note("Legacy withdrawal credit moved to tuition credit").build());
        var credit = credits.save(TuitionCreditEntry.builder().rootTenantId(root).studentId(evidence.exit().getStudentId())
                .exitId(evidence.exit().getId()).entryType(evidence.partial()?"LEGACY_POINT_CREDIT":"EXIT_CREDIT")
                .pointMigrationLedgerId(evidence.partial()?debit.getId():null).sourceRevenueId(original.getId())
                .custodianNodeId(original.getCustodianNodeId()).amount(review.amount()).currencyCode(topup.getCurrencyCode())
                .actorUserId(actor).build());
        if (evidence.partial()) {
            var receipt=conversions.save(LegacyTuitionCreditConversion.builder().pointLedgerId(debit.getId()).topupId(topupId)
                    .exitId(evidence.exit().getId()).revenueLedgerId(reversal.getId()).creditEntryId(credit.getId())
                    .points(review.points()).amount(review.amount()).currencyCode(topup.getCurrencyCode())
                    .quoteHash(quoteHash).actorUserId(actor).build());
            return converted(topup,receipt);
        }
        var migration = migrations.save(LegacyTuitionCreditMigration.builder().topupId(topupId).exitId(evidence.exit().getId())
                .pointLedgerId(debit.getId()).revenueLedgerId(reversal.getId()).creditEntryId(credit.getId())
                .points(topup.getPaidPoints()).amount(topup.getAmount()).currencyCode(topup.getCurrencyCode())
                .quoteHash(quoteHash).actorUserId(actor).build());
        return migrated(topup, migration);
    }

    private PointTopup requireTopup(Integer root, Integer id, boolean lock) {
        return (lock ? topups.findByIdForUpdate(id) : topups.findById(id))
                .filter(t -> Objects.equals(root, t.getRootPartnerId()) && t.getChannel() == PointTopupChannel.CREDIT)
                .orElseThrow(() -> new ResourceNotFoundException("Legacy credit not found."));
    }

    private Evidence inspect(PointTopup topup, PointWallet locked) {
        var migration = migrations.findById(topup.getId()).orElse(null);
        if (migration != null) return new Evidence(migrated(topup, migration), null, null, null,false,BigDecimal.ZERO);
        var wallet = locked != null ? locked : wallets.findById(topup.getWalletId()).orElse(null);
        if (wallet == null) return blocked(topup, "WALLET_MISSING");
        if (disputes.isDisputed(wallet.getId())) return blocked(topup,"LEGACY_CREDIT_DISPUTED");
        var ledger = points.findByWalletIdOrderByIdAsc(wallet.getId());
        String reason = LegacyTuitionCreditPolicy.reviewReason(topup, wallet, ledger);
        var previous=conversions.findByTopupIdOrderByPointLedgerIdAsc(topup.getId());
        boolean partial="PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE".equals(reason) || !previous.isEmpty();
        int remaining=topup.getPaidPoints();
        BigDecimal disposed=previous.stream().map(LegacyTuitionCreditConversion::getAmount).reduce(BigDecimal.ZERO,BigDecimal::add);
        int convertedPoints=previous.stream().mapToInt(LegacyTuitionCreditConversion::getPoints).sum();
        if (reason!=null && !"PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE".equals(reason)) return blocked(topup,reason);
        if (partial) {
            if (!pointReceiptsMatch(ledger)) return blocked(topup,"POINT_CONVERSION_RECEIPT_MISMATCH");
            var stored=allocationReviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(wallet.getId());
            var accounting=LegacyPaidPointAccounting.replay(wallet,ledger,
                    LegacyPointAllocationCorrectionService.effectiveAllocations(stored,corrections.current(wallet.getId())));
            if (!accounting.complete()) return blocked(topup,accounting.reason());
            remaining=accounting.remainingByTopup().getOrDefault(topup.getId(),0);
            if (remaining==0) {
                if (!previous.isEmpty()) return new Evidence(converted(topup,previous.getLast()),null,null,null,true,disposed);
                return new Evidence(new Review(topup.getId(),null,null,"NO_REMAINING","POINTS_SPENT_OR_RETURNED",0,
                        BigDecimal.ZERO,topup.getCurrencyCode(),null),null,null,null,true,disposed);
            }
        }
        if ((long)convertedPoints+remaining>topup.getPaidPoints()) return blocked(topup,"POINT_CONVERSION_CAP_MISMATCH");
        var linked = exits.findByPointTopupId(topup.getId());
        if (linked.size() != 1) return blocked(topup, "EXIT_LINK_MISSING_OR_DUPLICATED");
        var exit = linked.get(0);
        var student = students.findById(exit.getStudentId()).orElse(null);
        var seller = partners.findById(exit.getPartnerId()).orElse(null);
        if (exit.getOutcome() != ExitOutcome.WALLET_CREDIT || exit.getAmountReturned().compareTo(topup.getAmount()) != 0
                || student == null || !Objects.equals(student.getRootTenantId(), topup.getRootPartnerId())
                || seller == null || !Objects.equals(seller.resolveTenantRootId(), topup.getRootPartnerId())
                || !exitCreditsMatch(exit.getId(),previous)) return blocked(topup, "EXIT_ACCOUNT_OR_AMOUNT_MISMATCH");
        try {
            Currency.getInstance(topup.getCurrencyCode());
            if (topup.getAmount().signum() <= 0 || EnrollmentExitPolicy.roundMoney(topup.getAmount(), topup.getCurrencyCode())
                    .compareTo(topup.getAmount()) != 0) return blocked(topup, "CURRENCY_OR_MINOR_UNIT_MISMATCH");
        } catch (IllegalArgumentException ex) { return blocked(topup, "CURRENCY_OR_MINOR_UNIT_MISMATCH"); }
        var sources = revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_TOPUP, topup.getId());
        if (sources.size() != 1) return blocked(topup, "POINT_REVENUE_MISSING_OR_DUPLICATED");
        var source = sources.get(0);
        if (!Objects.equals(source.getComplexId(), topup.getRootPartnerId()) || source.getZoneId() != null
                || !Objects.equals(source.getCustodianNodeId(), topup.getRootPartnerId())
                || source.getGrossAmount().compareTo(topup.getAmount()) != 0
                || source.getComplexNet().compareTo(topup.getAmount()) != 0 || source.getZoneNet().signum() != 0
                || revenue.refundedForOriginal(source.getId()).compareTo(disposed) != 0
                || revenue.existsBySourceTypeAndSourceRefId(RevenueSourceType.POINT_TOPUP_VOID, topup.getId())
                || !conversionRevenueMatches(topup.getId(),previous)) {
            return blocked(topup, "POINT_REVENUE_MISMATCH_OR_DISPOSED");
        }
        var refunds = revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.ENROLLMENT_REFUND, exit.getId());
        if (refunds.isEmpty() || refunds.stream().anyMatch(r -> r.getGrossAmount().signum() >= 0
                || !Objects.equals(r.getComplexId(), topup.getRootPartnerId())
                || !Objects.equals(r.getZoneId() != null ? r.getZoneId() : r.getComplexId(), exit.getPartnerId()))
                || refunds.stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .negate().compareTo(topup.getAmount()) != 0) return blocked(topup, "ENROLLMENT_REFUND_MISMATCH");
        BigDecimal amount=conversionAmount(topup.getAmount(),topup.getCurrencyCode(),topup.getPaidPoints(),convertedPoints,remaining,disposed);
        if (amount.signum()<=0) return blocked(topup,"POINT_VALUE_BELOW_MINOR_UNIT");
        String hash = hash(topup.getId() + ":" + exit.getId() + ":" + exit.getStudentId() + ":" + source.getId()
                + ":" + source.getCustodianNodeId() + ":" + remaining + ":" + amount.toPlainString() + ":" + disposed.toPlainString()
                + ":" + topup.getCurrencyCode() + ":" + ledger.get(ledger.size()-1).getId() + ":" + wallet.getPaidBalance());
        return new Evidence(new Review(topup.getId(), exit.getId(), exit.getStudentId(), "READY", null,
                remaining, amount, topup.getCurrencyCode(), hash), wallet, exit, source,partial,disposed);
    }

    private Evidence blocked(PointTopup topup, String reason) {
        return new Evidence(new Review(topup.getId(), null, null, "REVIEW_REQUIRED", reason,
                topup.getPaidPoints(), topup.getAmount(), topup.getCurrencyCode(), null), null, null, null,false,BigDecimal.ZERO);
    }

    private Review migrated(PointTopup topup, LegacyTuitionCreditMigration migration) {
        return new Review(topup.getId(), migration.getExitId(), null, "MIGRATED", null,
                migration.getPoints(), migration.getAmount(), migration.getCurrencyCode(), null);
    }

    private Review converted(PointTopup topup,LegacyTuitionCreditConversion receipt) {
        return new Review(topup.getId(),receipt.getExitId(),null,"MIGRATED",null,receipt.getPoints(),receipt.getAmount(),receipt.getCurrencyCode(),null);
    }

    private boolean exitCreditsMatch(Integer exit,List<LegacyTuitionCreditConversion> previous) {
        var issued=credits.findByExitIdOrderByIdAsc(exit);
        return issued.size()==previous.size() && issued.stream().allMatch(c -> previous.stream().anyMatch(p ->
                Objects.equals(p.getCreditEntryId(),c.getId()) && Objects.equals(p.getPointLedgerId(),c.getPointMigrationLedgerId())
                && "LEGACY_POINT_CREDIT".equals(c.getEntryType()) && p.getAmount().compareTo(c.getAmount())==0));
    }

    private boolean conversionRevenueMatches(Integer topup,List<LegacyTuitionCreditConversion> previous) {
        var rows=revenue.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.POINT_CREDIT_MIGRATION,topup);
        return rows.size()==previous.size() && rows.stream().allMatch(r -> previous.stream().anyMatch(p ->
                Objects.equals(p.getRevenueLedgerId(),r.getId()) && p.getAmount().negate().compareTo(r.getGrossAmount())==0));
    }

    private boolean pointReceiptsMatch(List<PointLedgerEntry> ledger) {
        for (var row:ledger) if (row.getEntryType()==PointLedgerEntryType.CREDIT_MIGRATION) {
            if (row.getRefId()==null || row.getPaidDelta()>=0 || row.getBonusDelta()!=0) return false;
            var old=migrations.findById(row.getRefId()).orElse(null);
            if (old!=null && Objects.equals(old.getPointLedgerId(),row.getId()) && old.getPoints()==-(long)row.getPaidDelta()) continue;
            var receipt=conversions.findById(row.getId()).orElse(null);
            if (receipt==null || !Objects.equals(receipt.getTopupId(),row.getRefId()) || receipt.getPoints()!=-(long)row.getPaidDelta()) return false;
        }
        return true;
    }

    static BigDecimal conversionAmount(BigDecimal original,String currency,int originalPoints,int converted,int remaining,BigDecimal previousAmount) {
        int scale=com.moovpark.moovparkbackend.utils.CurrencyResolver.minorUnitsPerMajor(currency)==1?0:2;
        BigDecimal cumulative=original.multiply(BigDecimal.valueOf((long)converted+remaining))
                .divide(BigDecimal.valueOf(originalPoints),scale,java.math.RoundingMode.DOWN);
        return cumulative.subtract(previousAmount);
    }

    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
