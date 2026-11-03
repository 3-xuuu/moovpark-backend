package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.repositories.LegacyPointAllocationReviewRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/** Records an immutable dispute and freezes new legacy credit conversions for the whole wallet. */
@Service @RequiredArgsConstructor
public class LegacyPointAllocationDisputeService {
    private final PointTopupRepository topups;
    private final PointWalletRepository wallets;
    private final LegacyPointAllocationReviewRepository reviews;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public record Request(@NotNull @Positive Integer debitLedgerId,
                          @NotBlank @Size(max=500) String evidenceRef,
                          @NotBlank @Size(max=500) String reason) {}
    public record Dispute(Integer walletId,Integer debitLedgerId,String evidenceRef,String reason,
                          Integer actorUserId,LocalDateTime createdAt) {}

    @Transactional
    public Dispute dispute(Integer root,Integer creditTopupId,Request request,Integer actor) {
        if (request==null || request.debitLedgerId()==null || request.debitLedgerId()<=0
                || request.evidenceRef()==null || request.evidenceRef().isBlank() || request.evidenceRef().length()>500
                || request.reason()==null || request.reason().isBlank() || request.reason().length()>500)
            throw new BusinessException("INVALID_ALLOCATION_DISPUTE","A reviewed debit, evidence and reason are required.");
        var topup=topups.findByIdForUpdate(creditTopupId).filter(t -> Objects.equals(t.getRootPartnerId(),root)
                && t.getChannel()==PointTopupChannel.CREDIT)
                .orElseThrow(() -> new ResourceNotFoundException("Legacy credit not found."));
        var wallet=wallets.findById(topup.getWalletId()).filter(w -> Objects.equals(w.getRootPartnerId(),root))
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found."));
        entityManager.refresh(wallet,LockModeType.PESSIMISTIC_WRITE);
        String evidence=request.evidenceRef().strip(), reason=request.reason().strip();
        var existing=current(wallet.getId());
        if (existing!=null) {
            if (Objects.equals(existing.debitLedgerId(),request.debitLedgerId())
                    && existing.evidenceRef().equals(evidence) && existing.reason().equals(reason)) return existing;
            throw new BusinessException("ALLOCATION_DISPUTE_ALREADY_RECORDED","This wallet has a different dispute.");
        }
        if (reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(wallet.getId()).stream()
                .noneMatch(r -> Objects.equals(r.getDebitLedgerId(),request.debitLedgerId())))
            throw new BusinessException("ALLOCATION_REVIEW_NOT_FOUND","No reviewed allocation exists for this debit.");
        // A wallet already migrated/converted cannot be corrected (the receipt is immutable), so accepting
        // the dispute would freeze it forever. Refuse before the freeze instead (P4-4).
        if (hasReceipt(wallet.getId()))
            throw new BusinessException("ALLOCATION_DISPUTE_REQUIRES_COMPENSATION",
                    "This wallet already has a credit receipt; dispute needs a compensating flow.");
        jdbc.update("INSERT INTO legacy_point_allocation_disputes "
                +"(wallet_id,root_tenant_id,debit_ledger_id,evidence_ref,reason,actor_user_id) VALUES (?,?,?,?,?,?)",
                wallet.getId(),root,request.debitLedgerId(),evidence,reason,actor);
        return current(wallet.getId());
    }

    @Transactional(readOnly=true)
    public boolean isDisputed(Integer walletId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM legacy_point_allocation_disputes d "
                        +"WHERE d.wallet_id=? AND NOT EXISTS (SELECT 1 FROM legacy_point_allocation_corrections c "
                        +"WHERE c.wallet_id=d.wallet_id))",Boolean.class,walletId));
    }

    private boolean hasReceipt(Integer walletId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM point_topups t "
                +"LEFT JOIN legacy_tuition_credit_migrations m ON m.topup_id=t.id "
                +"LEFT JOIN legacy_tuition_credit_conversions c ON c.topup_id=t.id "
                +"WHERE t.wallet_id=? AND (m.topup_id IS NOT NULL OR c.topup_id IS NOT NULL))",Boolean.class,walletId));
    }

    @Transactional(readOnly=true)
    public Dispute current(Integer walletId) {
        return jdbc.query("SELECT wallet_id,debit_ledger_id,evidence_ref,reason,actor_user_id,created_at "
                +"FROM legacy_point_allocation_disputes WHERE wallet_id=?",(rs,row) -> new Dispute(
                rs.getInt(1),rs.getInt(2),rs.getString(3),rs.getString(4),rs.getInt(5),rs.getTimestamp(6).toLocalDateTime()),walletId)
                .stream().findFirst().orElse(null);
    }
}
