package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class LegacyPointAllocationServiceTest {
    @Mock PointTopupRepository topups; @Mock PointWalletRepository wallets;
    @Mock PointLedgerEntryRepository points; @Mock LegacyPointAllocationReviewRepository reviews;
    @Mock LegacyPointAllocationDisputeService disputes;
    @Mock LegacyPointAllocationCorrectionService corrections;
    @Mock EntityManager entityManager; @InjectMocks LegacyPointAllocationService service;
    PointWallet wallet=PointWallet.builder().id(20).rootPartnerId(1).paidBalance(120).build();
    PointTopup credit=PointTopup.builder().id(10).walletId(20).rootPartnerId(1).channel(PointTopupChannel.CREDIT).paidPoints(100).build();
    PointTopup cash=PointTopup.builder().id(11).walletId(20).rootPartnerId(1).channel(PointTopupChannel.COUNTER).paidPoints(100).build();
    List<PointLedgerEntry> ledger;
    private PointLedgerEntry row(int id,PointLedgerEntryType type,int delta,int after,int ref) {
        return PointLedgerEntry.builder().id(id).walletId(20).entryType(type).paidDelta(delta).paidAfter(after).refId(ref).build();
    }
    @BeforeEach void setup() {
        ledger=List.of(row(1,PointLedgerEntryType.TOPUP,100,100,10),row(2,PointLedgerEntryType.TOPUP,100,200,11),
                row(3,PointLedgerEntryType.REDEEM,-80,120,50));
        when(topups.findByIdForUpdate(10)).thenReturn(Optional.of(credit));when(wallets.findById(20)).thenReturn(Optional.of(wallet));
        when(topups.findById(10)).thenReturn(Optional.of(credit));when(topups.findById(11)).thenReturn(Optional.of(cash));
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(ledger);
        when(reviews.saveAllAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }
    private LegacyPointAllocationService.Request request(List<LegacyPointAllocationService.Portion> portions) {
        return new LegacyPointAllocationService.Request(LegacyPointAllocationService.snapshot(wallet,ledger,List.of()).reviewHash(),"archive/receipt-2026-01",3,portions);
    }
    private List<LegacyPointAllocationService.Portion> portions() {
        return List.of(new LegacyPointAllocationService.Portion(10,30),new LegacyPointAllocationService.Portion(11,50));
    }
    private List<LegacyPointAllocationReview> saved() {
        return List.of(LegacyPointAllocationReview.builder().walletId(20).rootTenantId(1).debitLedgerId(3).sourceTopupId(10)
                        .points(30).evidenceRef("archive/receipt-2026-01").actorUserId(99).build(),
                LegacyPointAllocationReview.builder().walletId(20).rootTenantId(1).debitLedgerId(3).sourceTopupId(11)
                        .points(50).evidenceRef("archive/receipt-2026-01").actorUserId(99).build());
    }
    @Test void evidenceResolvesMixedSourcesWithoutChangingFinancialLedgers() {
        var result=service.review(1,10,request(portions()),99);
        assertThat(result.accounting().complete()).isTrue();
        assertThat(result.accounting().remainingByTopup()).containsEntry(10,70).containsEntry(11,50);
        assertThat(result.reviews()).hasSize(2).allMatch(r -> r.actorUserId()==99 && r.evidenceRef().equals("archive/receipt-2026-01"));
        verify(entityManager).refresh(wallet,LockModeType.PESSIMISTIC_WRITE);
        verify(wallets,never()).save(any());verify(points,never()).save(any());
    }
    @Test void staleSnapshotCannotWriteEvidence() {
        var req=new LegacyPointAllocationService.Request("a".repeat(64),"receipt",3,portions());
        assertThatThrownBy(() -> service.review(1,10,req,99)).hasMessage("ALLOCATION_SNAPSHOT_CHANGED");
        verify(reviews,never()).saveAllAndFlush(any());
    }
    @Test void disputedWalletCannotRecordAnotherAllocation() {
        when(disputes.isDisputed(20)).thenReturn(true);
        assertThatThrownBy(() -> service.review(1,10,request(portions()),99))
                .hasMessage("LEGACY_CREDIT_DISPUTED");
        verify(reviews,never()).saveAllAndFlush(any());
    }
    @Test void allocationMustEqualPaidDebit() {
        assertThatThrownBy(() -> service.review(1,10,request(List.of(new LegacyPointAllocationService.Portion(10,79))),99))
                .hasMessage("POINT_REVIEW_ALLOCATION_MISMATCH");
        verify(reviews,never()).saveAllAndFlush(any());
    }
    @Test void unknownSourceAndOverdrawingLotAreRejected() {
        assertThatThrownBy(() -> service.review(1,10,request(List.of(new LegacyPointAllocationService.Portion(12,80))),99))
                .hasMessage("POINT_REVIEW_ALLOCATION_MISMATCH");
        assertThatThrownBy(() -> service.review(1,10,request(List.of(new LegacyPointAllocationService.Portion(10,101))),99))
                .hasMessage("POINT_REVIEW_ALLOCATION_MISMATCH");
    }
    @Test void duplicateSourceCannotBeSilentlyOverwritten() {
        assertThatThrownBy(() -> service.review(1,10,request(List.of(new LegacyPointAllocationService.Portion(10,30),
                new LegacyPointAllocationService.Portion(10,50))),99)).hasMessage("INVALID_ALLOCATION_EVIDENCE");
    }
    @Test void blankEvidenceReferenceIsRejectedBeforeDatabaseAccess() {
        assertThatThrownBy(() -> service.review(1,10,new LegacyPointAllocationService.Request("a".repeat(64)," ",3,portions()),99))
                .hasMessage("INVALID_ALLOCATION_EVIDENCE");verifyNoInteractions(topups);
    }
    @Test void exactRetryKeepsOriginalReviewerAndDoesNotAppend() {
        when(reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(20)).thenReturn(saved());
        var result=service.review(1,10,request(portions()),100);
        assertThat(result.reviews()).allMatch(r -> r.actorUserId()==99);
        verify(reviews,never()).saveAllAndFlush(any());
    }
    @Test void reviewedAllocationCannotBeChanged() {
        when(reviews.findByWalletIdOrderByDebitLedgerIdAscSourceTopupIdAsc(20)).thenReturn(saved());
        assertThatThrownBy(() -> service.review(1,10,request(List.of(new LegacyPointAllocationService.Portion(10,40),
                new LegacyPointAllocationService.Portion(11,40))),99)).hasMessage("ALLOCATION_ALREADY_REVIEWED");
    }
    @Test void tenantScopeAppliesBeforeReplayOrEvidenceWrites() {
        assertThatThrownBy(() -> service.review(2,10,request(portions()),99)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(wallets,reviews,points);
    }
    @Test void sourceTopupMustBelongToSameWalletAndMatchItsLedger() {
        cash.setRootPartnerId(2);
        assertThatThrownBy(() -> service.review(1,10,request(portions()),99)).hasMessage("ALLOCATION_SOURCE_MISMATCH");
        cash.setRootPartnerId(1);cash.setPaidPoints(99);
        assertThatThrownBy(() -> service.review(1,10,request(portions()),99)).hasMessage("ALLOCATION_SOURCE_MISMATCH");
        verify(reviews,never()).saveAllAndFlush(any());
    }
    @Test void mustReviewFirstAmbiguityBeforeLaterDebits() {
        var original=request(portions());
        var req=new LegacyPointAllocationService.Request(original.reviewHash(),original.evidenceRef(),4,original.portions());
        assertThatThrownBy(() -> service.review(1,10,req,99)).hasMessage("REVIEW_FIRST_AMBIGUOUS_DEBIT");
    }
    @Test void balanceCorruptionAfterAmbiguousDebitStillBlocksEvidence() {
        var corrupt=new ArrayList<>(ledger);corrupt.add(row(4,PointLedgerEntryType.BONUS_GRANT,0,119,0));
        when(points.findByWalletIdOrderByIdAsc(20)).thenReturn(corrupt);
        var req=new LegacyPointAllocationService.Request(LegacyPointAllocationService.snapshot(wallet,corrupt,List.of()).reviewHash(),"receipt",3,portions());
        assertThatThrownBy(() -> service.review(1,10,req,99)).hasMessage("REVIEW_FIRST_AMBIGUOUS_DEBIT");
    }
}
