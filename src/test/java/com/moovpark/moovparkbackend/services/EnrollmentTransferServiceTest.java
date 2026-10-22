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
        assertThat(receipt.getValue().getAmount()).isEqualByComparingTo("800000");
        assertThat(receipt.getValue().getCustodianNodeId()).isEqualTo(1);
        assertThat(s.target.getTransferTermsVersion()).isEqualTo("signed-v1");
        assertThat(s.target.getRegistrationRequestId()).isNull();
        verify(sessions).transferPriced(anyList(),eq(20),eq(90),argThat(a -> a.compareTo(new BigDecimal("1600000"))==0),eq("VND"),anyString(),eq(99));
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
