package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class PointMoovPassTopUpLockTest {
    @Mock MoovPassTopUpRequestRepository requests; @Mock MoovPassKeyRepository keys;
    @Mock PartnerRepository partners; @Mock PointOrderRepository orders; @Mock PointOrderItemRepository items;
    @Mock InvoiceRepository invoices; @Mock PointWalletService wallets; @Mock PointProgramService programs;
    @Mock PointsAccessGuard access; @Mock RevenueLedgerService revenue; @Mock SessionLedgerService sessions;
    @Mock PointReceiptNumberService receipts; @Mock EntityManager entityManager;
    @InjectMocks PointMoovPassPayService service;
    final PointOwnerResolver.Owner owner=new PointOwnerResolver.Owner(1,PointWalletOwnerType.PARENT,10,100,"Parent");
    private MoovPassTopUpRequest setup() {
        var request=MoovPassTopUpRequest.builder().id(20).parentId(10).partnerId(1).moovPassKeyId(77)
                .status(MoovPassTopUpRequestStatus.APPROVED).approvedSessions(8).totalAmount(new BigDecimal("8000"))
                .currencyCode("VND").approvedBy(8).build();
        when(requests.findById(20)).thenReturn(Optional.of(request));when(requests.findByIdForUpdate(20)).thenReturn(Optional.of(request));
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).type(PartnerType.CENTER).userId(8).build()));
        when(programs.findOpen(1)).thenReturn(Optional.of(PointProgram.builder().faceValue(new BigDecimal("1000")).currencyCode("VND").build()));
        var key=MoovPassKey.builder().id(77).partnerId(1).studentId(5).classId(30).passType(3).totalSessions(10).remainingSessions(-2).build();
        when(keys.findByIdForUpdate(77)).thenReturn(Optional.of(key));
        when(keys.findById(77)).thenReturn(Optional.of(key));
        var wallet=mock(PointWallet.class);when(wallet.getId()).thenReturn(99);
        when(wallets.getOrCreate(1,PointWalletOwnerType.PARENT,10)).thenReturn(wallet);
        when(wallets.redeem(any())).thenReturn(PointLedgerEntry.builder().paidDelta(-8).paidAfter(492).build());
        when(orders.save(any())).thenAnswer(i -> {var order=(PointOrder)i.getArgument(0);order.setId(33);return order;});
        when(receipts.next(1,'S')).thenReturn("S-33");return request;
    }
    @Test void lockedBalanceAndRequestRefreshPrecedeWalletSpendAndSessionWrites() {
        var request=setup();var result=service.pay(owner,20);
        assertThat(result.requestId()).isEqualTo(20);assertThat(result.sessions()).isEqualTo(8);
        assertThat(result.pointsSpent()).isEqualTo(8);assertThat(result.paidBalanceAfter()).isEqualTo(492);
        var saved=ArgumentCaptor.forClass(MoovPassKey.class);verify(keys).save(saved.capture());
        assertThat(saved.getValue().getRemainingSessions()).isEqualTo(6);assertThat(saved.getValue().getTotalSessions()).isEqualTo(18);
        assertThat(request.getStatus()).isEqualTo(MoovPassTopUpRequestStatus.PAID);assertThat(request.getPaidAt()).isNotNull();
        var lockOrder=inOrder(requests,entityManager,keys,wallets);
        lockOrder.verify(requests).findByIdForUpdate(20);lockOrder.verify(entityManager).refresh(request,LockModeType.PESSIMISTIC_WRITE);
        lockOrder.verify(keys).findByIdForUpdate(77);lockOrder.verify(wallets).getOrCreate(1,PointWalletOwnerType.PARENT,10);
        lockOrder.verify(wallets).redeem(any());lockOrder.verify(keys).save(any());verify(keys,never()).findById(77);
        verify(sessions).recordPurchase(saved.getValue(),8,"TOPUP_POINTS",20,null,new BigDecimal("8000"),"VND");
        var invoice=ArgumentCaptor.forClass(Invoice.class);verify(invoices).save(invoice.capture());
        assertThat(invoice.getValue().getPaymentMethod()).isEqualTo(InvoicePaymentMethod.POINTS);
        assertThat(invoice.getValue().getAmount()).isEqualByComparingTo("8000");
        assertThat(invoice.getValue().getPaymentReference()).isEqualTo("point-order-33");
        assertThat(invoice.getValue().getCustodianNodeId()).isEqualTo(1);
        assertThat(invoice.getValue().getCurrencyCode()).isEqualTo("VND");
        verify(revenue).recordMoovPassPaidWithPoints(eq(saved.getValue()),eq(new BigDecimal("8000")),anyString(),eq(1),eq("VND"));
    }
    @Test void creditPaidWhileWaitingForRequestLockCannotSpendPointsFromStaleApprovedState() {
        var request=setup();doAnswer(i -> {request.setStatus(MoovPassTopUpRequestStatus.PAID);return null;})
                .when(entityManager).refresh(request,LockModeType.PESSIMISTIC_WRITE);
        assertThatThrownBy(() -> service.pay(owner,20)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("POINT_MP_TOPUP_NOT_PAYABLE");
        verifyNoInteractions(wallets,orders,items,invoices,sessions,revenue);verify(keys,never()).save(any());
    }
    @Test void insufficientPointsPropagatesBeforeAddingAnySessionsOrReceipt() {
        setup();when(wallets.redeem(any())).thenThrow(new BusinessException("POINT_INSUFFICIENT_BALANCE","Insufficient points"));
        assertThatThrownBy(() -> service.pay(owner,20)).extracting("errorCode").isEqualTo("POINT_INSUFFICIENT_BALANCE");
        verify(keys,never()).save(any());verifyNoInteractions(invoices,sessions,revenue);
    }
    @Test void ownerChangedWhileWaitingForRequestLockCannotSpendThePreviousOwnersWallet() {
        var request=setup();doAnswer(i -> {request.setParentId(11);return null;})
                .when(entityManager).refresh(request,LockModeType.PESSIMISTIC_WRITE);
        assertThatThrownBy(() -> service.pay(owner,20)).isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
        verifyNoInteractions(wallets,orders,items,invoices,sessions,revenue);verify(keys,never()).save(any());
    }
    @Test void quoteRemainsReadOnlyAndOwnershipFailureDoesNotLockAKey() {
        var request=setup();assertThat(service.quotePoints(owner,20)).isEqualTo(8);
        verify(keys,never()).findByIdForUpdate(any());verifyNoInteractions(wallets,entityManager);
        request.setParentId(11);
        assertThatThrownBy(() -> service.pay(owner,20)).isInstanceOf(com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class);
        verify(keys,never()).findByIdForUpdate(any());verifyNoInteractions(wallets,entityManager);
    }
}
