package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.LegacyPointAllocationReview;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.repositories.LegacyPointAllocationReviewRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Replaces disputed allocation evidence without changing any financial ledger. */
@Service @RequiredArgsConstructor
public class LegacyPointAllocationCorrectionService {
    private final PointTopupRepository topups;
    private final PointWalletRepository wallets;
    private final PointLedgerEntryRepository points;
    private final LegacyPointAllocationReviewRepository reviews;
    private final LegacyPointAllocationDisputeService disputes;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public record Portion(@NotNull @Positive Integer topupId,@Positive int points) {}
    public record Request(@NotBlank @Pattern(regexp="[a-f0-9]{64}") String reviewHash,
                          @NotBlank @Size(max=500) String evidenceRef,
                          @NotBlank @Size(max=500) String reason,
                          @NotEmpty @Size(max=100) List<@NotNull @Valid Portion> portions) {}
    public record Correction(Integer walletId,Integer debitLedgerId,String reviewHash,String evidenceRef,String reason,
                             Integer actorUserId,LocalDateTime createdAt,List<Portion> portions) {}

    @Transactional
    public Correction correct(Integer root,Integer creditTopupId,Request request,Integer actor) {
        validate(request);
        PointTopup topup=topups.findByIdForUpdate(creditTopupId).filter(t -> Objects.equals(t.getRootPartnerId(),root)
                && t.getChannel()==PointTopupChannel.CREDIT)
                .orElseThrow(() -> new ResourceNotFoundException("Legacy credit not found."));
        PointWallet wallet=wallets.findById(topup.getWalletId()).filter(w -> Objects.equals(w.getRootPartnerId(),root))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        entityManager.refresh(wallet,LockModeType.PESSIMISTIC_WRITE);
        Map<Integer,Integer> proposed=normalize(request.portions());
        String evidence=request.evidenceRef().strip(),reason=request.reason().strip();
        Correction existing=current(wallet.getId());
        if(existing!=null) {
            if(existing.reviewHash().equals(request.reviewHash()) && existing.evidenceRef().equals(evidence)
                    && existing.reason().equals(reason) && toMap(existing.portions()).equals(proposed)) return existing;
            throw error("ALLOCATION_CORRECTION_ALREADY_RECORDED");
        }
        var dispute=disputes.current(wallet.getId());
        if(dispute==null) throw error("INVALID_ALLOCATION_CORRECTION");
        if(hasReceipt(wallet.getId())) throw error("ALLOCATION_CORRECTION_REQUIRES_COMPENSATION");
        List<PointLedgerEntry> ledger=points.findByWalletIdOrderByIdAsc(wallet.getId());
        List<LegacyPointAllocationReview> stored=reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(wallet.getId());
        var before=LegacyPointAllocationService.snapshot(wallet,ledger,stored);
        if(!before.reviewHash().equals(request.reviewHash())) throw error("ALLOCATION_SNAPSHOT_CHANGED");
        if(stored.stream().noneMatch(row -> Objects.equals(row.getDebitLedgerId(),dispute.debitLedgerId())))
            throw error("INVALID_ALLOCATION_CORRECTION");
        for(var part:proposed.entrySet()) requireSource(root,wallet,ledger,dispute.debitLedgerId(),part.getKey(),part.getValue());
        Map<Integer,Map<Integer,Integer>> allocations=LegacyPointAllocationService.allocations(stored);
        allocations.put(dispute.debitLedgerId(),Map.copyOf(proposed));
        var replay=LegacyPaidPointAccounting.replay(wallet,ledger,allocations);
        if(!replay.complete() && !("POINT_LOT_ALLOCATION_REQUIRED".equals(replay.reason())
                && replay.entryId()>dispute.debitLedgerId())) throw error("INVALID_ALLOCATION_CORRECTION");
        jdbc.update("INSERT INTO legacy_point_allocation_corrections "
                +"(wallet_id,root_tenant_id,debit_ledger_id,review_hash,evidence_ref,reason,actor_user_id) VALUES (?,?,?,?,?,?,?)",
                wallet.getId(),root,dispute.debitLedgerId(),request.reviewHash(),evidence,reason,actor);
        for(var part:proposed.entrySet()) jdbc.update("INSERT INTO legacy_point_allocation_correction_parts "
                +"(wallet_id,source_topup_id,points) VALUES (?,?,?)",wallet.getId(),part.getKey(),part.getValue());
        return current(wallet.getId());
    }

    @Transactional(readOnly=true)
    public Correction current(Integer walletId) {
        var rows=jdbc.query("SELECT wallet_id,debit_ledger_id,review_hash,evidence_ref,reason,actor_user_id,created_at "
                +"FROM legacy_point_allocation_corrections WHERE wallet_id=?",(rs,row) -> new Object[]{rs.getInt(1),rs.getInt(2),
                rs.getString(3),rs.getString(4),rs.getString(5),rs.getInt(6),rs.getTimestamp(7).toLocalDateTime()},walletId);
        if(rows.isEmpty()) return null;
        Object[] row=rows.getFirst();
        List<Portion> portions=jdbc.query("SELECT source_topup_id,points FROM legacy_point_allocation_correction_parts "
                +"WHERE wallet_id=? ORDER BY source_topup_id",(rs,index) -> new Portion(rs.getInt(1),rs.getInt(2)),walletId);
        return new Correction((Integer)row[0],(Integer)row[1],(String)row[2],(String)row[3],(String)row[4],
                (Integer)row[5],(LocalDateTime)row[6],portions);
    }

    public static Map<Integer,Map<Integer,Integer>> effectiveAllocations(List<LegacyPointAllocationReview> rows,Correction correction) {
        Map<Integer,Map<Integer,Integer>> result=LegacyPointAllocationService.allocations(rows);
        if(correction!=null) result.put(correction.debitLedgerId(),Map.copyOf(toMap(correction.portions())));
        return result;
    }

    private void requireSource(Integer root,PointWallet wallet,List<PointLedgerEntry> ledger,Integer debit,Integer sourceId,
                               int points) {
        var source=topups.findById(sourceId).filter(t -> Objects.equals(t.getRootPartnerId(),root)
                && Objects.equals(t.getWalletId(),wallet.getId())).orElseThrow(() -> error("INVALID_ALLOCATION_CORRECTION"));
        // A correction may not assign more points than the source top-up ever paid (P4-6). Without this
        // limit the row is accepted but replay can never prove it.
        if(source.getPaidPoints()<points) throw error("INVALID_ALLOCATION_CORRECTION");
        if(ledger.stream().noneMatch(row -> row.getId()<debit && row.getEntryType()==PointLedgerEntryType.TOPUP
                && Objects.equals(row.getRefId(),sourceId) && row.getPaidDelta()==source.getPaidPoints()))
            throw error("INVALID_ALLOCATION_CORRECTION");
    }

    private boolean hasReceipt(Integer walletId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM point_topups t "
                +"LEFT JOIN legacy_tuition_credit_migrations m ON m.topup_id=t.id "
                +"LEFT JOIN legacy_tuition_credit_conversions c ON c.topup_id=t.id "
                +"WHERE t.wallet_id=? AND (m.topup_id IS NOT NULL OR c.topup_id IS NOT NULL))",Boolean.class,walletId));
    }

    private static void validate(Request request) {
        if(request==null || request.reviewHash()==null || !request.reviewHash().matches("[a-f0-9]{64}")
                || request.evidenceRef()==null || request.evidenceRef().isBlank() || request.evidenceRef().length()>500
                || request.reason()==null || request.reason().isBlank() || request.reason().length()>500
                || request.portions()==null || request.portions().isEmpty() || request.portions().size()>100)
            throw error("INVALID_ALLOCATION_CORRECTION");
        normalize(request.portions());
    }

    private static Map<Integer,Integer> normalize(List<Portion> portions) {
        Map<Integer,Integer> result=new TreeMap<>();
        for(var part:portions) if(part==null || part.topupId()==null || part.topupId()<=0 || part.points()<=0
                || result.putIfAbsent(part.topupId(),part.points())!=null) throw error("INVALID_ALLOCATION_CORRECTION");
        return result;
    }
    private static Map<Integer,Integer> toMap(List<Portion> portions) {
        Map<Integer,Integer> result=new TreeMap<>();
        for(var part:portions) result.put(part.topupId(),part.points());
        return result;
    }
    private static BusinessException error(String code) {return new BusinessException(code,code);}
}
