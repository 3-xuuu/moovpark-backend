package com.moovpark.moovparkbackend.services;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness=Strictness.LENIENT)
class LegacyPointAllocationCorrectionServiceTest {
    @Mock PointTopupRepository topups;
    @Mock PointWalletRepository wallets;
    @Mock PointLedgerEntryRepository points;
    @Mock LegacyPointAllocationReviewRepository reviews;
    @Mock LegacyPointAllocationDisputeService disputes;
    @Mock EntityManager entityManager;
    @Mock JdbcTemplate jdbc;
    LegacyPointAllocationCorrectionService service;
    PointWallet wallet=PointWallet.builder().id(20).rootPartnerId(1).paidBalance(120).build();
    PointTopup credit=PointTopup.builder().id(10).walletId(20).rootPartnerId(1).channel(PointTopupChannel.CREDIT).paidPoints(100).build();
    PointTopup cash=PointTopup.builder().id(11).walletId(20).rootPartnerId(1).channel(PointTopupChannel.COUNTER).paidPoints(100).build();
    List<PointLedgerEntry> ledger;
    List<LegacyPointAllocationReview> stored;

    @BeforeEach void setup() {
        service=spy(new LegacyPointAllocationCorrectionService(topups,wallets,points,reviews,disputes,entityManager,jdbc));
        ledger=List.of(row(1,PointLedgerEntryType.TOPUP,100,100,10),row(2,PointLedgerEntryType.TOPUP,100,200,11),
                row(3,PointLedgerEntryType.REDEEM,-80,120,50));
        stored=List.of(review(10,30),review(11,50));
        when(topups.findByIdForUpdate(10)).thenReturn(Optional.of(credit));
        when(wallets.findById(20)).thenReturn(Optional.of(wallet));
        when(topups.findById(10)).thenReturn(Optional.of(credit));
        when(topups.findById(11)).thenReturn(Optional.of(cash));
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(ledger);
        when(reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(20)).thenReturn(stored);
        when(disputes.current(20)).thenReturn(new LegacyPointAllocationDisputeService.Dispute(
                20,3,"archive/dispute","Wrong source",90,LocalDateTime.now()));
    }

    @Test void correctionReplacesDisputedAllocationWithoutChangingLedgers() {
        var request=request(40,40);
        var saved=new LegacyPointAllocationCorrectionService.Correction(20,3,request.reviewHash(),request.evidenceRef(),
                request.reason(),99,LocalDateTime.now(),request.portions());
        doReturn(null,saved).when(service).current(20);
        when(jdbc.queryForObject(anyString(),eq(Boolean.class),eq(20))).thenReturn(false);
        var result=service.correct(1,10,request,99);
        assertThat(result).isEqualTo(saved);
        assertThat(LegacyPointAllocationCorrectionService.effectiveAllocations(stored,result).get(3))
                .containsEntry(10,40).containsEntry(11,40);
        verify(jdbc,times(3)).update(anyString(),any(Object[].class));
        verify(wallets,never()).save(any());
        verify(points,never()).save(any());
    }

    @Test void receiptInSameWalletRequiresCompensationInsteadOfCorrection() {
        doReturn(null).when(service).current(20);
        when(jdbc.queryForObject(anyString(),eq(Boolean.class),eq(20))).thenReturn(true);
        assertThatThrownBy(() -> service.correct(1,10,request(40,40),99))
                .hasMessage("ALLOCATION_CORRECTION_REQUIRES_COMPENSATION");
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    @Test void invalidReplacementRollsBackBeforeInsert() {
        doReturn(null).when(service).current(20);
        when(jdbc.queryForObject(anyString(),eq(Boolean.class),eq(20))).thenReturn(false);
        assertThatThrownBy(() -> service.correct(1,10,request(79,2),99))
                .hasMessage("INVALID_ALLOCATION_CORRECTION");
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    @Test void exactRetryReturnsOriginalCorrection() {
        var request=request(40,40);
        var saved=new LegacyPointAllocationCorrectionService.Correction(20,3,request.reviewHash(),request.evidenceRef(),
                request.reason(),98,LocalDateTime.now(),request.portions());
        doReturn(saved).when(service).current(20);
        assertThat(service.correct(1,10,request,99).actorUserId()).isEqualTo(98);
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    @Test void differentRetryCannotReplaceStoredCorrection() {
        var request=request(40,40);
        var saved=new LegacyPointAllocationCorrectionService.Correction(20,3,request.reviewHash(),request.evidenceRef(),
                request.reason(),98,LocalDateTime.now(),request.portions());
        doReturn(saved).when(service).current(20);
        var changed=new LegacyPointAllocationCorrectionService.Request(request.reviewHash(),"archive/other",
                request.reason(),request.portions());
        assertThatThrownBy(() -> service.correct(1,10,changed,99))
                .hasMessage("ALLOCATION_CORRECTION_ALREADY_RECORDED");
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    @Test void staleReviewHashCannotWriteCorrection() {
        doReturn(null).when(service).current(20);
        when(jdbc.queryForObject(anyString(),eq(Boolean.class),eq(20))).thenReturn(false);
        var request=request(40,40);
        var stale=new LegacyPointAllocationCorrectionService.Request("0".repeat(64),request.evidenceRef(),
                request.reason(),request.portions());
        assertThatThrownBy(() -> service.correct(1,10,stale,99))
                .hasMessage("ALLOCATION_SNAPSHOT_CHANGED");
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    private LegacyPointAllocationCorrectionService.Request request(int creditPoints,int cashPoints) {
        return new LegacyPointAllocationCorrectionService.Request(
                LegacyPointAllocationService.snapshot(wallet,ledger,stored).reviewHash(),"archive/correction","Verified replacement",
                List.of(new LegacyPointAllocationCorrectionService.Portion(10,creditPoints),
                        new LegacyPointAllocationCorrectionService.Portion(11,cashPoints)));
    }
    private PointLedgerEntry row(int id,PointLedgerEntryType type,int delta,int after,int ref) {
        return PointLedgerEntry.builder().id(id).walletId(20).entryType(type).paidDelta(delta).paidAfter(after).refId(ref).build();
    }
    private LegacyPointAllocationReview review(int source,int quantity) {
        return LegacyPointAllocationReview.builder().walletId(20).rootTenantId(1).debitLedgerId(3).sourceTopupId(source)
                .points(quantity).evidenceRef("archive/original").actorUserId(90).build();
    }
}
