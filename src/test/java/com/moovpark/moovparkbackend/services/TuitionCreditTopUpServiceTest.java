package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class TuitionCreditTopUpServiceTest {
    @Mock MoovPassTopUpRequestRepository requests; @Mock MoovPassKeyRepository keys;
    @Mock ClassRepository classes; @Mock StudentClassRepository enrollments;
    @Mock PartnerRepository partners;
    @Mock CallerContextService callers; @Mock GuardianAccessService guardians; @Mock FinanceSettingsService finance;
    @Mock TuitionCreditAccountRepository accounts; @Mock TuitionCreditEntryRepository credits;
    @Mock TuitionCreditHoldService tuitionCreditHolds;
    @Mock TuitionPaymentIntentRepository intents; @Mock ManualPaymentProofRepository proofs;
    @Mock InvoiceRepository invoices; @Mock SessionLedgerService sessions; @Mock RevenueLedgerService revenue;
    @Mock jakarta.persistence.EntityManager entityManager;
    @InjectMocks TuitionCreditTopUpService service;
    User actor=User.builder().id(99).build();
    Student student=Student.builder().id(5).rootTenantId(1).build();
    CallerContext parent=new CallerContext(CallerContext.Persona.PARENT,null,null,false,null,null,false,null,null,List.of(),null,7,List.of(5));
    MoovPassTopUpRequest request=MoovPassTopUpRequest.builder().id(10).moovPassKeyId(20).studentId(5).partnerId(2)
            .approvedSessions(5).totalAmount(new BigDecimal("100.01")).currencyCode("USD").status(MoovPassTopUpRequestStatus.APPROVED).build();
    MoovPassKey key=MoovPassKey.builder().id(20).studentId(5).partnerId(2).classId(30).passType(3).totalSessions(10).remainingSessions(0).build();
    ClassEntity clazz=ClassEntity.builder().id(30).partnerId(2).build();
    StudentClass enrollment=StudentClass.builder().studentId(5).classId(30).status(EnrollmentStatus.ACTIVE).build();
    @BeforeEach void setup() {
        when(requests.findByIdForUpdate(10)).thenReturn(Optional.of(request));
        when(callers.resolve(actor)).thenReturn(parent);when(callers.requireStudent(parent,5)).thenReturn(student);
        when(guardians.has(7,student,GuardianAccessService.Right.PAY)).thenReturn(true);
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2).parentId(1).type(PartnerType.PARTNER).build()));
        when(keys.findByIdForUpdate(20)).thenReturn(Optional.of(key));when(classes.findById(30)).thenReturn(Optional.of(clazz));
        when(enrollments.findByStudentIdAndClassId(5,30)).thenReturn(Optional.of(enrollment));
        var account=new TuitionCreditAccount();ReflectionTestUtils.setField(account,"studentId",5);ReflectionTestUtils.setField(account,"rootTenantId",1);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(40).rootTenantId(1).studentId(5).sourceRevenueId(80).custodianNodeId(1)
                        .currencyCode("USD").amount(new BigDecimal("50.01")).build(),
                TuitionCreditEntry.builder().id(41).rootTenantId(1).studentId(5).sourceRevenueId(81).custodianNodeId(3)
                        .currencyCode("USD").amount(new BigDecimal("80")).build()));
        when(invoices.save(any())).thenAnswer(i -> {var invoice=(Invoice)i.getArgument(0);invoice.setId(70);
            when(invoices.findByTuitionCreditTopupId(10)).thenReturn(Optional.of(invoice));return invoice;});
    }
    @Test void approvedTopUpUsesExactMoneySessionsAndOriginalFunding() {
        var result=service.pay(10,actor);
        assertThat(result.requestId()).isEqualTo(10);assertThat(result.invoiceId()).isEqualTo(70);
        assertThat(result.moovPassKeyId()).isEqualTo(20);assertThat(result.sessions()).isEqualTo(5);
        assertThat(result.amount()).isEqualByComparingTo("100.01");assertThat(result.currencyCode()).isEqualTo("USD");
        assertThat(result.status()).isEqualTo("PAID");assertThat(request.getStatus()).isEqualTo(MoovPassTopUpRequestStatus.PAID);
        assertThat(request.getPaidAt()).isNotNull();assertThat(key.getTotalSessions()).isEqualTo(15);assertThat(key.getRemainingSessions()).isEqualTo(5);
        var applications=ArgumentCaptor.forClass(TuitionCreditEntry.class);verify(credits,times(2)).save(applications.capture());
        assertThat(applications.getAllValues()).extracting(TuitionCreditEntry::getAmount).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("-50.01"),new BigDecimal("-50"));
        assertThat(applications.getAllValues()).extracting(TuitionCreditEntry::getCustodianNodeId).containsExactly(1,3);
        assertThat(applications.getAllValues()).extracting(TuitionCreditEntry::getSourceRevenueId).containsExactly(80,81);
        assertThat(applications.getAllValues()).extracting(TuitionCreditEntry::getCreditEntryId).containsExactly(40,41);
        assertThat(applications.getAllValues()).allSatisfy(e -> {
            assertThat(e.getTopupRequestId()).isEqualTo(10);assertThat(e.getChargeId()).isNull();
            assertThat(e.getEntryType()).isEqualTo("TOPUP_APPLICATION");assertThat(e.getStudentId()).isEqualTo(5);
            assertThat(e.getRootTenantId()).isEqualTo(1);assertThat(e.getCurrencyCode()).isEqualTo("USD");assertThat(e.getActorUserId()).isEqualTo(99);
        });
        verify(sessions).recordPurchase(key,5,"TOPUP_TUITION_CREDIT",10,99,new BigDecimal("100.01"),"USD");
        verify(revenue).recordMoovPassTopUpCredit(eq(key),eq(new BigDecimal("50.01")),anyString(),eq(1),eq("USD"));
        verify(revenue).recordMoovPassTopUpCredit(eq(key),eq(new BigDecimal("50.00")),anyString(),eq(3),eq("USD"));
        var receipt=ArgumentCaptor.forClass(Invoice.class);verify(invoices).save(receipt.capture());
        assertThat(receipt.getValue().getCurrencyCode()).isEqualTo("USD");
        assertThat(receipt.getValue().getTuitionCreditTopupId()).isEqualTo(10);assertThat(receipt.getValue().getMoovPassKeyId()).isEqualTo(20);
        assertThat(receipt.getValue().getAmount()).isEqualByComparingTo("100.01");assertThat(receipt.getValue().getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(receipt.getValue().getStatus()).isEqualTo(InvoiceStatus.CONFIRMED);assertThat(receipt.getValue().getConfirmedBy()).isEqualTo(99);
        assertThat(receipt.getValue().getCustodianNodeId()).isNull();assertThat(receipt.getValue().getBankInfoSnapshot()).isNull();
        var order=inOrder(requests,accounts,keys,entityManager,credits,sessions,invoices);
        order.verify(requests).findByIdForUpdate(10);order.verify(accounts).ensureAccount(5,1);order.verify(accounts).lockAccount(5);
        order.verify(keys).findByIdForUpdate(20);order.verify(entityManager).refresh(key,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        order.verify(credits).findByRootTenantIdAndStudentIdOrderByIdAsc(1,5);order.verify(credits,times(2)).save(any());
        order.verify(credits).flush();order.verify(sessions).recordPurchase(any(),anyInt(),anyString(),anyInt(),anyInt(),any(),anyString());
        order.verify(invoices).save(any());verifyNoInteractions(finance);
    }
    @Test void topUpAddsToDebtInsteadOfResettingIt() {
        key.setRemainingSessions(-2);
        service.pay(10,actor);assertThat(key.getRemainingSessions()).isEqualTo(3);assertThat(key.getTotalSessions()).isEqualTo(15);
    }
    @Test void replayReturnsReceiptAfterCardRevocationWithoutAnotherFinancialWrite() {
        service.pay(10,actor);key.revoke("withdrawn");
        var result=service.pay(10,actor);assertThat(result.invoiceId()).isEqualTo(70);assertThat(result.sessions()).isEqualTo(5);
        assertThat(key.getRemainingSessions()).isEqualTo(5);verify(keys,times(1)).findByIdForUpdate(20);
        verify(credits,times(2)).save(any());verify(invoices,times(1)).save(any());verify(sessions,times(1)).recordPurchase(any(),anyInt(),anyString(),anyInt(),anyInt(),any(),anyString());
    }
    @Test void requestPaidOutsideCreditDoesNotReportAnotherCreditSettlement() {
        request.setStatus(MoovPassTopUpRequestStatus.PAID);
        assertThatThrownBy(() -> service.pay(10,actor)).isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo("TOPUP_ALREADY_PAID"));
        verifyNoInteractions(accounts,credits,keys,sessions,revenue);
    }
    @Test void guardianNeedsPayPermissionEvenOnReplay() {
        request.setStatus(MoovPassTopUpRequestStatus.PAID);when(guardians.has(7,student,GuardianAccessService.Right.PAY)).thenReturn(false);
        assertThatThrownBy(() -> service.pay(10,actor)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void foreignStudentIsRejectedBeforeFinancialAccess() {
        when(callers.requireStudent(parent,5)).thenThrow(new ForbiddenException("foreign student"));
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("foreign student");
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void parentCannotSpendCreditAtASellerOutsideTheChildTenant() {
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2).parentId(3).type(PartnerType.PARTNER).build()));
        assertThatThrownBy(() -> service.pay(10,actor)).isInstanceOf(ForbiddenException.class).hasMessageContaining("seller");
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void staffMustHaveStudentAndSellerScopeAndFinancialPermission() {
        var staff=new CallerContext(2,1,false,50,StaffRole.ACCOUNTANT,false,"branch","root");
        when(callers.resolve(actor)).thenReturn(staff);when(callers.requireStudent(staff,5)).thenReturn(student);
        doThrow(new ForbiddenException("seller scope denied")).when(callers).requireNodeInScope(staff,2);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("seller scope denied");
        doReturn(2).when(callers).requireNodeInScope(staff,2);
        doThrow(new ForbiddenException("finance denied")).when(finance).assertCanConfirmPayments(actor);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("finance denied");
        doNothing().when(finance).assertCanConfirmPayments(actor);
        assertThat(service.pay(10,actor).invoiceId()).isEqualTo(70);
    }
    @ParameterizedTest @EnumSource(value=MoovPassTopUpRequestStatus.class,names={"APPROVED","PAID"},mode=EnumSource.Mode.EXCLUDE)
    void unapprovedRequestCannotSpend(MoovPassTopUpRequestStatus status) {
        request.setStatus(status);assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("approved top-up");
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void invalidApprovalCannotSpend() {
        request.setApprovedSessions(0);assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("approved sessions");
        request.setApprovedSessions(5);request.setTotalAmount(BigDecimal.ZERO);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("approved sessions");
        request.setTotalAmount(new BigDecimal("100.01"));request.setCurrencyCode("VND");
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("approved sessions");
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void anyExternalHistoryRequiresReconciliation() {
        when(intents.existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType.MOOVPASS_TOPUP,10)).thenReturn(true);
        assertThatThrownBy(() -> service.pay(10,actor)).isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo("TOPUP_EXTERNAL_PAYMENT_HISTORY"));
        when(intents.existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType.MOOVPASS_TOPUP,10)).thenReturn(false);
        when(proofs.existsBySourceTypeAndSourceRefId(TuitionPaymentSourceType.MOOVPASS_TOPUP,10)).thenReturn(true);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("external payment records");
        verifyNoInteractions(accounts,credits,keys,invoices,sessions,revenue);
    }
    @Test void revokedMismatchedOrInactiveCardCannotSpend() {
        key.revoke("revoked");assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("active education-session card");
        key.setRevokedAt(null);key.setStudentId(6);assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("active education-session card");
        key.setStudentId(5);key.setPassType(2);assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("active education-session card");
        key.setPassType(3);enrollment.setStatus(EnrollmentStatus.FROZEN);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("active education-session card");
        enrollment.setStatus(EnrollmentStatus.ACTIVE);clazz.beginCancellation("cancel",99);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("active education-session card");
        verify(credits,never()).save(any());verifyNoInteractions(invoices,sessions,revenue);
    }
    @Test void currencyBalanceAndForeignCreditAccountCannotBeSpent() {
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of());
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("not enough tuition credit");
        var account=new TuitionCreditAccount();ReflectionTestUtils.setField(account,"rootTenantId",2);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("tenant mismatch");
        verify(credits,never()).save(any());assertThat(key.getRemainingSessions()).isEqualTo(0);verifyNoInteractions(invoices,sessions,revenue);
    }
    @Test void sessionOverflowCannotSpend() {
        key.setTotalSessions(Integer.MAX_VALUE);
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("session balance is too large");
        verify(credits,never()).save(any());verifyNoInteractions(invoices,sessions,revenue);
    }
    @Test void lotFailureLeavesRequestUnpaidAndThrowsForTransactionRollback() {
        doThrow(new BusinessException("lot failure")).when(sessions).recordPurchase(any(),anyInt(),anyString(),anyInt(),anyInt(),any(),anyString());
        assertThatThrownBy(() -> service.pay(10,actor)).hasMessageContaining("lot failure");
        assertThat(request.getStatus()).isEqualTo(MoovPassTopUpRequestStatus.APPROVED);assertThat(request.getPaidAt()).isNull();
        verifyNoInteractions(invoices,revenue);verify(requests,never()).save(any());
    }
}
