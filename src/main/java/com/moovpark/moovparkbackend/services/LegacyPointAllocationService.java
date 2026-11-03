package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.repositories.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;

/** Stores reviewed documentary attribution without changing financial ledgers. */
@Service @RequiredArgsConstructor
public class LegacyPointAllocationService {
    private final PointTopupRepository topups;
    private final PointWalletRepository wallets;
    private final PointLedgerEntryRepository points;
    private final LegacyPointAllocationReviewRepository reviews;
    private final LegacyPointAllocationDisputeService disputes;
    private final LegacyPointAllocationCorrectionService corrections;
    private final EntityManager entityManager;

    public record Portion(@NotNull @Positive Integer topupId,@Positive int points) {}
    public record Request(@NotBlank @Pattern(regexp="[a-f0-9]{64}") String reviewHash,
                          @NotBlank @Size(max=500) String evidenceRef,
                          @NotNull @Positive Integer debitLedgerId,
                          @NotEmpty @Size(max=100) List<@NotNull @Valid Portion> portions) {}
    public record Evidence(Integer debitLedgerId,Integer topupId,int points,String evidenceRef,Integer actorUserId,LocalDateTime createdAt) {}
    public record Snapshot(Integer walletId,String reviewHash,LegacyPaidPointAccounting.Result accounting,List<Evidence> reviews) {}

    @Transactional
    public Snapshot review(Integer root,Integer creditTopupId,Request request,Integer actor) {
        if (request==null || request.reviewHash()==null || !request.reviewHash().matches("[a-f0-9]{64}")
                || request.evidenceRef()==null || request.evidenceRef().isBlank() || request.evidenceRef().length()>500
                || request.debitLedgerId()==null || request.debitLedgerId()<=0 || request.portions()==null
                || request.portions().isEmpty() || request.portions().size()>100) throw invalid("INVALID_ALLOCATION_EVIDENCE");
        var topup=topups.findByIdForUpdate(creditTopupId).filter(t -> Objects.equals(t.getRootPartnerId(),root)
                && t.getChannel()==PointTopupChannel.CREDIT).orElseThrow(() -> new ResourceNotFoundException("Legacy credit not found."));
        var wallet=wallets.findById(topup.getWalletId()).filter(w -> Objects.equals(w.getRootPartnerId(),root))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        entityManager.refresh(wallet,LockModeType.PESSIMISTIC_WRITE);
        var ledger=points.findByWalletIdOrderByIdAsc(wallet.getId());
        var stored=reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(wallet.getId());
        Map<Integer,Integer> proposed=new TreeMap<>();
        for(var p:request.portions()) {
            if(p==null || p.topupId()==null || p.topupId()<=0 || p.points()<=0 || proposed.putIfAbsent(p.topupId(),p.points())!=null) {
                throw invalid("INVALID_ALLOCATION_EVIDENCE");
            }
        }
        var correction=corrections.current(wallet.getId());
        var existing=stored.stream().filter(r -> r.getDebitLedgerId().equals(request.debitLedgerId())).toList();
        if(!existing.isEmpty()) {
            // A correction replaces the disputed allocation. Compare a retry with the effective rows,
            // otherwise the original stored review rejects the corrected evidence forever (P4-1).
            Map<Integer,Integer> effective=correction!=null && Objects.equals(correction.debitLedgerId(),request.debitLedgerId())
                    ? correction.portions().stream().collect(java.util.stream.Collectors.toMap(
                            LegacyPointAllocationCorrectionService.Portion::topupId,
                            LegacyPointAllocationCorrectionService.Portion::points))
                    : existing.stream().collect(java.util.stream.Collectors.toMap(
                            LegacyPointAllocationReview::getSourceTopupId,
                            LegacyPointAllocationReview::getPoints));
            boolean sameEvidence=correction!=null && Objects.equals(correction.debitLedgerId(),request.debitLedgerId())
                    ? correction.evidenceRef().equals(request.evidenceRef().strip())
                    : existing.stream().allMatch(r -> r.getEvidenceRef().equals(request.evidenceRef().strip()));
            if(!effective.equals(proposed) || !sameEvidence) throw invalid("ALLOCATION_ALREADY_REVIEWED");
            return snapshot(wallet,ledger,stored,correction);
        }
        if(disputes.isDisputed(wallet.getId())) throw invalid("LEGACY_CREDIT_DISPUTED");
        var before=snapshot(wallet,ledger,stored,correction);
        if(!before.reviewHash().equals(request.reviewHash())) throw invalid("ALLOCATION_SNAPSHOT_CHANGED");
        if(!"POINT_LOT_ALLOCATION_REQUIRED".equals(before.accounting().reason())
                || !Objects.equals(before.accounting().entryId(),request.debitLedgerId())) throw invalid("REVIEW_FIRST_AMBIGUOUS_DEBIT");
        // Replay must see the corrected allocation for an already-disputed debit; using the original
        // stored rows validated the new immutable review against stale evidence (P4-1).
        var allocation=LegacyPointAllocationCorrectionService.effectiveAllocations(stored,correction);
        allocation.put(request.debitLedgerId(),Map.copyOf(proposed));
        var after=LegacyPaidPointAccounting.replay(wallet,ledger,allocation);
        if(!after.complete() && !("POINT_LOT_ALLOCATION_REQUIRED".equals(after.reason()) && after.entryId()>request.debitLedgerId())) {
            throw invalid(after.reason());
        }
        List<LegacyPointAllocationReview> added=new ArrayList<>();
        for(var p:proposed.entrySet()) {
            var source=topups.findById(p.getKey()).filter(t -> Objects.equals(t.getRootPartnerId(),root)
                    && Objects.equals(t.getWalletId(),wallet.getId())).orElseThrow(() -> invalid("ALLOCATION_SOURCE_MISMATCH"));
            if(ledger.stream().noneMatch(r -> r.getEntryType()==com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType.TOPUP
                    && Objects.equals(r.getRefId(),source.getId()) && r.getPaidDelta()==source.getPaidPoints())) {
                throw invalid("ALLOCATION_SOURCE_MISMATCH");
            }
            added.add(LegacyPointAllocationReview.builder().rootTenantId(root).walletId(wallet.getId())
                    .debitLedgerId(request.debitLedgerId()).sourceTopupId(source.getId()).points(p.getValue())
                    .evidenceRef(request.evidenceRef().strip()).reviewHash(request.reviewHash()).actorUserId(actor).build());
        }
        reviews.saveAllAndFlush(added);
        var combined=new ArrayList<>(stored);combined.addAll(added);
        return snapshot(wallet,ledger,combined,corrections.current(wallet.getId()));
    }

    public static Map<Integer,Map<Integer,Integer>> allocations(List<LegacyPointAllocationReview> rows) {
        Map<Integer,Map<Integer,Integer>> result=new TreeMap<>();
        for(var r:rows) result.computeIfAbsent(r.getDebitLedgerId(),id -> new TreeMap<>()).put(r.getSourceTopupId(),r.getPoints());
        return result;
    }

    public static Snapshot snapshot(PointWallet wallet,List<PointLedgerEntry> ledger,List<LegacyPointAllocationReview> rows) {
        return snapshot(wallet,ledger,rows,null);
    }

    public static Snapshot snapshot(PointWallet wallet,List<PointLedgerEntry> ledger,List<LegacyPointAllocationReview> rows,
                                    LegacyPointAllocationCorrectionService.Correction correction) {
        var effective=LegacyPointAllocationCorrectionService.effectiveAllocations(rows,correction);
        StringBuilder input=new StringBuilder().append(wallet.getId()).append(':').append(wallet.getRootPartnerId())
                .append(':').append(wallet.getPaidBalance()).append(':').append(wallet.getBonusBalance());
        for(var r:ledger) input.append('|').append(r.getId()).append(':').append(r.getEntryType()).append(':').append(r.getRefId())
                .append(':').append(r.getPaidDelta()).append(':').append(r.getBonusDelta()).append(':').append(r.getPaidAfter()).append(':').append(r.getBonusAfter());
        effective.forEach((debit,parts) -> parts.forEach((source,quantity) -> input.append('|').append(debit).append('/').append(source).append('/').append(quantity)));
        String hash;
        try {hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.toString().getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException ex) {throw new IllegalStateException(ex);}
        var evidence=rows.stream().sorted(Comparator.comparing(LegacyPointAllocationReview::getDebitLedgerId)
                .thenComparing(LegacyPointAllocationReview::getSourceTopupId)).map(r -> new Evidence(r.getDebitLedgerId(),r.getSourceTopupId(),
                        r.getPoints(),r.getEvidenceRef(),r.getActorUserId(),r.getCreatedAt())).toList();
        return new Snapshot(wallet.getId(),hash,LegacyPaidPointAccounting.replay(wallet,ledger,effective),evidence);
    }

    private static BusinessException invalid(String reason) {return new BusinessException("LEGACY_POINT_ALLOCATION_REVIEW",reason);}
}
