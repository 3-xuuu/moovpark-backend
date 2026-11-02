package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.TransferRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness=Strictness.LENIENT)
class EnrollmentTransferServiceTest {
    @Mock StudentRepository students;
    @Mock ClassRepository classes; @Mock PartnerRepository partners; @Mock StudentClassRepository enrollments;
    @Mock MoovPassKeyRepository keys; @Mock SessionLedgerRepository ledger; @Mock ClassTuitionPlanRepository plans;
    @Mock EnrollmentTransferRepository transfers; @Mock TuitionCreditEntryRepository credits; @Mock InvoiceRepository invoices;
    @Mock UserRepository users; @Mock SessionLedgerService sessions; @Mock EnrollmentService enrollmentService;
    @Mock EnrollmentTerms terms; @Mock SeatWaitlistService seats; @Mock MakeupService makeup; @Mock EnrollmentNotifier notifier;
    @Mock RevenueLedgerService revenues; @Mock BankAccountService banks; @Mock FinanceSettingsService finance;
    @Mock jakarta.persistence.EntityManager entityManager;
    @Mock TuitionCreditAccountRepository accounts; @Mock TuitionCreditHoldService tuitionCreditHolds;
    @InjectMocks EnrollmentTransferService service;

    private final class Setup {
        final ClassEntity from=new ClassEntity(),to=new ClassEntity();
        final TuitionPlan plan=TuitionPlan.builder().id(30).partnerId(1).currencyCode("VND")
                .chargeType(TuitionChargeType.PER_SESSION).pricePerSession(new BigDecimal("200000")).build();
        final StudentClass target=StudentClass.builder().studentId(5).classId(20).build();
        Setup() throws Exception {
            from.setId(10);from.setPartnerId(1);to.setId(20);to.setPartnerId(1);
            when(classes.findById(10)).thenReturn(Optional.of(from));when(classes.findById(20)).thenReturn(Optional.of(to));
            when(classes.findByIdForUpdate(10)).thenReturn(Optional.of(from));when(classes.findByIdForUpdate(20)).thenReturn(Optional.of(to));
            var root=Partner.builder().type(PartnerType.CENTER).build();root.setId(1);
            when(partners.findById(1)).thenReturn(Optional.of(root));
            when(students.findByIdAndRootTenantId(5,1)).thenReturn(Optional.of(Student.builder().id(5).rootTenantId(1).build()));
            var source=StudentClass.builder().studentId(5).classId(10).registrationRequestId(100).build();
            when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(source));
            when(enrollments.findEnrollmentForUpdate(5,10)).thenReturn(Optional.of(source));
            when(enrollments.findByStudentIdAndClassId(5,20)).thenReturn(Optional.empty());
            var key=MoovPassKey.builder().id(1).studentId(5).classId(10).passType(3).totalSessions(10).remainingSessions(8).build();
            when(keys.findByStudentId(5)).thenReturn(List.of(key));when(keys.findCancellationSessionKeysForUpdate(5,10)).thenReturn(List.of(key));when(keys.findLiveSessionKeysForUpdate(5,10)).thenReturn(List.of(key));
            var bought=SessionLedgerEntry.builder().id(100).moovPassKeyId(1).entryType(LedgerEntryType.PURCHASE)
                    .quantity(10).lotAmount(new BigDecimal("1000000")).lotCurrency("VND").build();
            var used=SessionLedgerEntry.builder().id(101).moovPassKeyId(1).entryType(LedgerEntryType.CONSUME).quantity(-2).classScheduleId(9).build();
            when(sessions.lotRows(5,10)).thenReturn(List.of(bought,used));
            when(plans.findActiveByClassId(20)).thenReturn(List.of(ClassTuitionPlan.builder().tuitionPlanId(30).tuitionPlan(plan).build()));
            when(terms.of(5,10,1,null,null)).thenReturn(new EnrollmentTerms.View(new ObjectMapper().readTree("{\"withdrawal\":{\"adminFeePercent\":0}}"),false,"signed-v1",100));
            when(transfers.save(any())).thenAnswer(i -> {var t=(EnrollmentTransfer)i.getArgument(0);t.setId(90);return t;});
            when(invoices.save(any())).thenAnswer(i -> {var row=(Invoice)i.getArgument(0);row.setId(77);return row;});
            when(users.findById(99)).thenReturn(Optional.of(User.builder().id(99).build()));
            when(banks.resolveManualCustodianId(1,InvoicePaymentMethod.CASH)).thenReturn(1);
            when(enrollmentService.enroll(5,20,null,99)).thenAnswer(i -> {
                when(enrollments.findByStudentIdAndClassId(5,20)).thenReturn(Optional.of(target));return true;
            });
        }
        TransferRequest request(String hash) {return new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.CASH,null,null);}
        String quote() {return service.preview(5,10,20,30,1,null).quoteHash();}
    }

    @Test void collectsDifferenceAndKeepsSignedTerms() throws Exception {
        Setup s=new Setup();
        var result=service.execute(s.request(s.quote()),1,null,99,true);
        assertThat(result.difference()).isEqualByComparingTo("800000");assertThat(result.invoiceId()).isEqualTo(77);
        verify(finance).assertCanConfirmPayments(any());
        var receipt=ArgumentCaptor.forClass(Invoice.class);verify(invoices).save(receipt.capture());
        assertThat(receipt.getValue().getCurrencyCode()).isEqualTo("VND");
        assertThat(receipt.getValue().getAmount()).isEqualByComparingTo("800000");
        assertThat(receipt.getValue().getCustodianNodeId()).isEqualTo(1);
        assertThat(s.target.getTransferTermsVersion()).isEqualTo("signed-v1");
        assertThat(s.target.getRegistrationRequestId()).isNull();
        verify(sessions).transferPriced(anyList(),eq(20),eq(90),argThat(a -> a.compareTo(new BigDecimal("1600000"))==0),eq("VND"),anyString(),eq(99));
    }

    private TransferRequest creditRequest(String hash) {
        return new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.TUITION_CREDIT,null,null);
    }
    private void availableCredit() {
        var account=mock(TuitionCreditAccount.class);
        when(account.getRootTenantId()).thenReturn(1);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(501).rootTenantId(1).studentId(5).sourceRevenueId(601).custodianNodeId(2)
                        .currencyCode("VND").amount(new BigDecimal("600000")).build(),
                TuitionCreditEntry.builder().id(502).rootTenantId(1).studentId(5).sourceRevenueId(602).custodianNodeId(3)
                        .currencyCode("VND").amount(new BigDecimal("400000")).build()));
    }
    @Test void creditPaysExactDifferenceKeepsFundingAndLocksAccountBeforeCards() throws Exception {
        Setup s=new Setup();availableCredit();String hash=s.quote();
        var result=service.execute(creditRequest(hash),1,null,99,true);
        assertThat(result.difference()).isEqualByComparingTo("800000");
        assertThat(result.invoiceId()).isEqualTo(77);assertThat(result.movedSessions()).isEqualTo(8);
        var debit=ArgumentCaptor.forClass(TuitionCreditEntry.class);verify(credits,times(2)).save(debit.capture());
        assertThat(debit.getAllValues()).extracting(TuitionCreditEntry::getAmount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("-600000"),new BigDecimal("-200000"));
        assertThat(debit.getAllValues()).extracting(TuitionCreditEntry::getCreditEntryId).containsExactly(501,502);
        assertThat(debit.getAllValues()).extracting(TuitionCreditEntry::getSourceRevenueId).containsExactly(601,602);
        assertThat(debit.getAllValues()).extracting(TuitionCreditEntry::getCustodianNodeId).containsExactly(2,3);
        assertThat(debit.getAllValues()).allSatisfy(d -> {
            assertThat(d.getAppliedTransferId()).isEqualTo(90);assertThat(d.getTransferId()).isNull();
            assertThat(d.getRootTenantId()).isEqualTo(1);assertThat(d.getStudentId()).isEqualTo(5);
            assertThat(d.getCurrencyCode()).isEqualTo("VND");assertThat(d.getEntryType()).isEqualTo("TRANSFER_APPLICATION");
            assertThat(d.getActorUserId()).isEqualTo(99);
        });
        var invoice=ArgumentCaptor.forClass(Invoice.class);verify(invoices).save(invoice.capture());
        assertThat(invoice.getValue().getCurrencyCode()).isEqualTo("VND");
        assertThat(invoice.getValue().getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(invoice.getValue().getStatus()).isEqualTo(InvoiceStatus.CONFIRMED);
        assertThat(invoice.getValue().getAmount()).isEqualByComparingTo("800000");
        assertThat(invoice.getValue().getEnrollmentTransferId()).isEqualTo(90);
        assertThat(invoice.getValue().getPartnerId()).isEqualTo(1);assertThat(invoice.getValue().getConfirmedBy()).isEqualTo(99);
        assertThat(invoice.getValue().getCustodianNodeId()).isNull();assertThat(invoice.getValue().getBankInfoSnapshot()).isNull();
        assertThat(invoice.getValue().getPaymentReference()).isNull();
        var funding=ArgumentCaptor.forClass(List.class);
        verify(revenues).recordSessionLotTransferWithCredit(anyList(),any(),eq(1),funding.capture());
        assertThat(funding.getValue()).containsExactly(new RevenueLedgerService.CreditFunding(601,2,new BigDecimal("600000")),
                new RevenueLedgerService.CreditFunding(602,3,new BigDecimal("200000")));
        verifyNoInteractions(banks);
        var locks=inOrder(accounts,classes,keys,entityManager);
        locks.verify(accounts).lockAccount(5);locks.verify(classes).findByIdForUpdate(10);
        locks.verify(classes).findByIdForUpdate(20);locks.verify(keys).findLiveSessionKeysForUpdate(5,10);
        verify(entityManager).refresh(keys.findByStudentId(5).get(0),jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        assertThat(s.target.getTransferTermsVersion()).isEqualTo("signed-v1");
        verify(sessions).transferPriced(anyList(),eq(20),eq(90),argThat(a -> a.compareTo(new BigDecimal("1600000"))==0),eq("VND"),anyString(),eq(99));
    }
    @Test void creditInsufficientAndForeignAccountNeverMoveOrRecognizeRevenue() throws Exception {
        Setup s=new Setup();availableCredit();String hash=s.quote();
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of());
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("not enough tuition credit");
        var foreign=mock(TuitionCreditAccount.class);when(foreign.getRootTenantId()).thenReturn(2);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(foreign));
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("tenant mismatch");
        verify(invoices,never()).save(any());verify(credits,never()).save(any());verifyNoInteractions(revenues,enrollmentService);
        verify(sessions,never()).transferPriced(anyList(),any(),any(),any(),any(),any(),any());
    }
    @Test void creditReplayRechecksFinanceAndRejectsPaymentMethodSwitch() throws Exception {
        Setup s=new Setup();availableCredit();
        var settled=EnrollmentTransfer.builder().id(90).studentId(5).fromClassId(10).toClassId(20).sessions(8)
                .difference(new BigDecimal("800000")).invoiceId(77).currencyCode("VND").build();
        when(transfers.findByRootTenantIdAndQuoteHash(1,"done")).thenReturn(Optional.of(settled));
        when(credits.findByAppliedTransferIdOrderByIdAsc(90)).thenReturn(List.of(TuitionCreditEntry.builder().amount(new BigDecimal("-800000")).build()));
        assertThat(service.execute(creditRequest("done"),1,null,99,true).transferId()).isEqualTo(90);
        assertThatThrownBy(() -> service.execute(s.request("done"),1,null,99,true)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("payment method").extracting("errorCode").isEqualTo("TRANSFER_PAYMENT_MISMATCH");
        when(credits.findByAppliedTransferIdOrderByIdAsc(90)).thenReturn(List.of());
        assertThatThrownBy(() -> service.execute(creditRequest("done"),1,null,99,true)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("payment method").extracting("errorCode").isEqualTo("TRANSFER_PAYMENT_MISMATCH");
        doThrow(new com.moovpark.moovparkbackend.exceptions.ForbiddenException("Finance denied")).when(finance).assertCanConfirmPayments(any());
        assertThatThrownBy(() -> service.execute(creditRequest("done"),1,null,99,true)).hasMessage("Finance denied");
        verify(credits,never()).save(any());verifyNoInteractions(revenues,sessions,enrollmentService);
    }
    @Test void creditRejectsBankEvidenceAndNonPositiveDifference() throws Exception {
        Setup s=new Setup();availableCredit();String hash=s.quote();
        var evidence=new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.TUITION_CREDIT,0,"wire");
        assertThatThrownBy(() -> service.execute(evidence,1,null,99,true)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("bank evidence").extracting("errorCode").isEqualTo("TRANSFER_CREDIT_EVIDENCE_INVALID");
        var indexOnly=new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.TUITION_CREDIT,0,null);
        var referenceOnly=new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.TUITION_CREDIT,null,"wire");
        assertThatThrownBy(() -> service.execute(indexOnly,1,null,99,true)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("TRANSFER_CREDIT_EVIDENCE_INVALID");
        assertThatThrownBy(() -> service.execute(referenceOnly,1,null,99,true)).isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo("TRANSFER_CREDIT_EVIDENCE_INVALID");
        s.plan.setPricePerSession(new BigDecimal("100000"));
        assertThatThrownBy(() -> service.execute(creditRequest(s.quote()),1,null,99,true)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("positive difference").extracting("errorCode").isEqualTo("TRANSFER_CREDIT_NOT_REQUIRED");
        s.plan.setPricePerSession(new BigDecimal("50000"));
        assertThatThrownBy(() -> service.execute(creditRequest(s.quote()),1,null,99,true)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("positive difference").extracting("errorCode").isEqualTo("TRANSFER_CREDIT_NOT_REQUIRED");
        verify(credits,never()).save(any());verify(invoices,never()).save(any());verifyNoInteractions(revenues);
    }
    @Test void creditRevenueFailurePropagatesBeforeMovingEnrollment() throws Exception {
        Setup s=new Setup();availableCredit();
        doThrow(new IllegalStateException("Revenue failed")).when(revenues).recordSessionLotTransferWithCredit(anyList(),any(),any(),anyList());
        assertThatThrownBy(() -> service.execute(creditRequest(s.quote()),1,null,99,true)).hasMessage("Revenue failed");
        verifyNoInteractions(enrollmentService);verify(sessions,never()).transferPriced(anyList(),any(),any(),any(),any(),any(),any());
    }
    @Test void creditStillRejectsStaleQuoteDebtInactiveEnrollmentAndClosedDestination() throws Exception {
        Setup s=new Setup();availableCredit();String hash=s.quote();
        s.plan.setPricePerSession(new BigDecimal("250000"));
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("fresh transfer quote");
        s.plan.setPricePerSession(new BigDecimal("200000"));
        var key=keys.findByStudentId(5).get(0);key.setRemainingSessions(-1);
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("owed sessions");
        key.setRemainingSessions(8);
        var source=enrollments.findByStudentIdAndClassId(5,10).orElseThrow();source.setStatus(EnrollmentStatus.FROZEN);
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("active enrollments");
        source.setStatus(EnrollmentStatus.ACTIVE);s.to.close();
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("closed");
        verify(credits,never()).save(any());verify(invoices,never()).save(any());verifyNoInteractions(revenues,enrollmentService);
    }
    @Test void creditStillRejectsForeignStudentAndSourceBranch() throws Exception {
        Setup s=new Setup();availableCredit();String hash=s.quote();
        when(students.findByIdAndRootTenantId(5,1)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,null,99,true)).hasMessageContaining("Student not found");
        assertThatThrownBy(() -> service.execute(creditRequest(hash),1,99,99,true)).hasMessageContaining("Class not found");
        verify(credits,never()).save(any());verify(invoices,never()).save(any());verifyNoInteractions(revenues,enrollmentService);
    }
    @Test void cheaperClassRecordsTuitionCreditWithNoWalletOrCashReceipt() throws Exception {
        Setup s=new Setup();s.plan.setPricePerSession(new BigDecimal("50000"));
        when(revenues.recordSessionLotTransfer(anyList(),any(),eq(1),isNull())).thenReturn(
                List.of(new RevenueLedgerService.CreditFunding(500,1,new BigDecimal("400000"))));
        var result=service.execute(s.request(s.quote()),1,null,99,true);
        assertThat(result.tuitionCredit()).isEqualByComparingTo("400000");
        verify(invoices,never()).save(any());verifyNoInteractions(finance);
        var row=ArgumentCaptor.forClass(TuitionCreditEntry.class);verify(credits).save(row.capture());
        assertThat(row.getValue().getSourceRevenueId()).isEqualTo(500);
        assertThat(row.getValue().getCurrencyCode()).isEqualTo("VND");
    }
    @Test void missingOrChangedQuoteCannotMoveSessionsOrCollectMoney() throws Exception {
        Setup s=new Setup();String old=s.quote();s.plan.setPricePerSession(new BigDecimal("250000"));
        assertThatThrownBy(() -> service.execute(s.request(old),1,null,99,true)).isInstanceOf(BusinessException.class).hasMessageContaining("fresh transfer quote");
        assertThatThrownBy(() -> service.execute(s.request(null),1,null,99,true)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(invoices,revenues);verify(sessions,never()).transferPriced(anyList(),anyInt(),anyInt(),any(),any(),any(),any());verify(transfers,never()).save(any());
    }
    @Test void receiptRequiresManualPaymentConfirmation() throws Exception {
        Setup s=new Setup();String hash=s.quote();
        var request=new TransferRequest(5,10,20,"move",null,30,hash,InvoicePaymentMethod.POINTS,null,null);
        assertThatThrownBy(() -> service.execute(request,1,null,99,true)).isInstanceOf(BusinessException.class).hasMessageContaining("cash or bank");
        verifyNoInteractions(revenues);verify(sessions,never()).transferPriced(anyList(),anyInt(),anyInt(),any(),any(),any(),any());
    }
    @Test void crossCurrencyAndUnpricedHistoryAreBlocked() throws Exception {
        Setup s=new Setup();s.plan.setCurrencyCode("USD");
        assertThatThrownBy(s::quote).isInstanceOf(BusinessException.class).hasMessageContaining("currencies");
        s.plan.setCurrencyCode("VND");
        when(sessions.lotRows(5,10)).thenReturn(List.of());
        assertThatThrownBy(s::quote).isInstanceOf(BusinessException.class).hasMessageContaining("Reconcile");
    }
    @Test void repeatedConfirmedQuoteReturnsOriginalResultWithoutChargingAgain() throws Exception {
        Setup s=new Setup();
        when(transfers.findByRootTenantIdAndQuoteHash(1,"done")).thenReturn(Optional.of(EnrollmentTransfer.builder()
                .id(90).studentId(5).fromClassId(10).toClassId(20).sessions(8).difference(new BigDecimal("800000"))
                .invoiceId(77).currencyCode("VND").build()));
        assertThat(service.execute(s.request("done"),1,null,99,true).transferId()).isEqualTo(90);
        verifyNoInteractions(invoices,revenues,sessions,finance);
    }
    @Test void equivalentCancellationTransferKeepsValueWithoutPlanPaymentOrCredit() throws Exception {
        Setup s=new Setup();s.from.setCourseId(7);s.to.setCourseId(7);s.from.beginCancellation("Closed",99);
        when(terms.of(5,10,1,null,7)).thenReturn(new EnrollmentTerms.View(new ObjectMapper().readTree("{}"),false,"signed-v1",100));
        var quote=service.cancellationPreview(5,10,20,1);
        assertThat(quote.destinationValue()).isEqualByComparingTo("800000");assertThat(quote.difference()).isZero();
        var result=service.executeCancellation(s.request(quote.quoteHash()),1,99,12);
        assertThat(result.difference()).isZero();assertThat(result.movedSessions()).isEqualTo(8);
        verifyNoInteractions(invoices,credits,finance,plans);
        var row=ArgumentCaptor.forClass(EnrollmentTransfer.class);verify(transfers,times(2)).save(row.capture());
        assertThat(row.getValue().getCancellationChoiceId()).isEqualTo(12);
        assertThat(row.getValue().getDestinationValue()).isEqualByComparingTo("800000");
    }
    @Test void equivalentTransferRestoresFrozenCardsAtDestination() throws Exception {
        Setup s=new Setup();s.from.setCourseId(7);s.to.setCourseId(7);s.from.beginCancellation("Closed",99);
        when(terms.of(5,10,1,null,7)).thenReturn(new EnrollmentTerms.View(new ObjectMapper().readTree("{}"),false,"signed-v1",100));
        var source=enrollments.findByStudentIdAndClassId(5,10).orElseThrow();source.setStatus(EnrollmentStatus.FROZEN);
        var card=keys.findByStudentId(5).get(0);card.revoke(MoovPassKey.REVOKE_REASON_FROZEN);
        var quote=service.cancellationPreview(5,10,20,1);
        service.executeCancellation(s.request(quote.quoteHash()),1,99,12);
        assertThat(card.isRevoked()).isFalse();verify(entityManager).refresh(card,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
    }
    @Test void cancellationTransferRejectsDifferentCourseFullDestinationAndOrdinaryBypass() throws Exception {
        Setup s=new Setup();s.from.setCourseId(7);s.to.setCourseId(8);s.from.beginCancellation("Closed",99);
        assertThatThrownBy(() -> service.cancellationPreview(5,10,20,1)).hasMessageContaining("equivalent");
        assertThatThrownBy(s::quote).hasMessageContaining("guardian");
        s.to.setCourseId(7);s.to.setCapacity(1);when(seats.seatsTaken(20)).thenReturn(1L);
        when(terms.of(5,10,1,null,7)).thenReturn(new EnrollmentTerms.View(new ObjectMapper().readTree("{}"),false,"signed-v1",100));
        var quote=service.cancellationPreview(5,10,20,1);
        assertThatThrownBy(() -> service.executeCancellation(s.request(quote.quoteHash()),1,99,12)).hasMessageContaining("full");
        verifyNoInteractions(revenues,invoices,credits);
    }

    @Test void cancellationKeepsGiftSessionsFreeAlongsideOriginalPaidValue() throws Exception {
        Setup s=new Setup();s.from.setCourseId(7);s.to.setCourseId(7);s.from.beginCancellation("Closed",99);
        when(terms.of(5,10,1,null,7)).thenReturn(new EnrollmentTerms.View(new ObjectMapper().readTree("{}"),false,"signed-v1",100));
        var card=keys.findByStudentId(5).get(0);card.setTotalSessions(12);card.setRemainingSessions(10);
        var rows=new ArrayList<>(sessions.lotRows(5,10));
        rows.add(SessionLedgerEntry.builder().id(102).moovPassKeyId(1).entryType(LedgerEntryType.PURCHASE)
                .quantity(2).lotAmount(BigDecimal.ZERO).lotCurrency("VND").paidLot(false).build());
        when(sessions.lotRows(5,10)).thenReturn(rows);
        var quote=service.cancellationPreview(5,10,20,1);
        assertThat(quote.sessions()).isEqualTo(10);assertThat(quote.paidSessions()).isEqualTo(8);
        assertThat(quote.destinationValue()).isEqualByComparingTo("800000");
        service.executeCancellation(s.request(quote.quoteHash()),1,99,12);
        verify(sessions).transferPriced(anyList(),eq(20),eq(90),argThat(v -> v.compareTo(new BigDecimal("800000"))==0),eq("VND"),anyString(),eq(99));
        verifyNoInteractions(credits,invoices,finance,plans);
    }

}
