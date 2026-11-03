package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class TuitionCreditPaymentServiceTest {
    @Mock CallerContextService callers; @Mock GuardianAccessService guardians; @Mock FinanceSettingsService finance;
    @Mock TuitionChargeRepository charges; @Mock TuitionCreditAccountRepository accounts;
    @Mock TuitionCreditEntryRepository credits; @Mock RegistrationService registrations;
    @Mock TuitionCreditHoldService holds; @Mock RegistrationPaymentCleanup paymentCleanup;
    @InjectMocks TuitionCreditPaymentService service;
    User actor=User.builder().id(99).build();
    Student student=Student.builder().id(5).rootTenantId(1).build();
    TuitionCharge charge=TuitionCharge.builder().id(20).partnerId(2).studentId(5).registrationRequestId(30)
            .currencyCode("USD").totalAmount(new BigDecimal("100.01")).status(TuitionChargeStatus.DUE).build();
    CallerContext parent=new CallerContext(CallerContext.Persona.PARENT,null,null,false,null,null,false,null,null,List.of(),null,7,List.of(5));
    @BeforeEach void setup() {
        when(charges.findByIdForUpdate(20)).thenReturn(Optional.of(charge));when(callers.resolve(actor)).thenReturn(parent);
        when(callers.requireStudent(parent,5)).thenReturn(student);when(guardians.has(7,student,GuardianAccessService.Right.PAY)).thenReturn(true);
        var account=new TuitionCreditAccount();ReflectionTestUtils.setField(account,"studentId",5);ReflectionTestUtils.setField(account,"rootTenantId",1);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(10).studentId(5).rootTenantId(1).currencyCode("USD")
                        .custodianNodeId(2).sourceRevenueId(80).amount(new BigDecimal("120")).build()));
        when(registrations.confirmChargePaymentCredit(charge,99)).thenReturn(Optional.of(Invoice.builder().id(70).build()));
    }
    @Test void settlesInCommonRegistrationFlowAfterAccountLockAndDebit() {
        var result=service.pay(20,actor);
        assertThat(result.invoiceId()).isEqualTo(70);assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        var order=inOrder(charges,accounts,credits,registrations);
        order.verify(charges).findByIdForUpdate(20);order.verify(accounts).ensureAccount(5,1);order.verify(accounts).lockAccount(5);
        order.verify(credits).findByRootTenantIdAndStudentIdOrderByIdAsc(1,5);
        order.verify(credits).save(argThat(e -> e.getCreditEntryId()==10 && e.getChargeId()==20
                && e.getAmount().compareTo(new BigDecimal("-100.01"))==0 && e.getCustodianNodeId()==2));
        order.verify(credits).flush();order.verify(registrations).confirmChargePaymentCredit(charge,99);
        verifyNoInteractions(finance);
    }
    @Test void duplicatePaidChargeDoesNotSpendTwice() {
        charge.setStatus(TuitionChargeStatus.PAID);charge.setInvoiceId(70);
        assertThat(service.pay(20,actor).invoiceId()).isEqualTo(70);
        verifyNoInteractions(accounts,credits,registrations);
    }
    @Test void dueStatusIsRequired() {
        charge.setStatus(TuitionChargeStatus.CANCELLED);
        assertThatThrownBy(() -> service.pay(20,actor)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(accounts,credits,registrations);
    }
    @Test void guardianNeedsPayPermissionEvenOnReplay() {
        when(guardians.has(7,student,GuardianAccessService.Right.PAY)).thenReturn(false);
        assertThatThrownBy(() -> service.pay(20,actor)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(accounts,credits,registrations);
    }
    @Test void staffRequiresChargeScopeAndFinancialPermission() {
        var staff=new CallerContext(2,1,false,40,StaffRole.RECEPTION,false,"branch","root");
        when(callers.resolve(actor)).thenReturn(staff);when(callers.requireStudent(staff,5)).thenReturn(student);
        service.pay(20,actor);verify(callers).requireNodeInScope(staff,2);verify(finance).assertCanConfirmPayments(actor);
    }
    @Test void staffQuoteSumsOnlyThePayableCurrencyAndSpendsNothing() {
        var staff=new CallerContext(2,1,false,40,StaffRole.RECEPTION,false,"branch","root");
        when(callers.resolve(actor)).thenReturn(staff);when(callers.requireStudent(staff,5)).thenReturn(student);
        when(charges.findByRegistrationRequestIdAndStatus(30,TuitionChargeStatus.DUE)).thenReturn(Optional.of(charge));
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(10).currencyCode("USD").amount(new BigDecimal("120")).build(),
                TuitionCreditEntry.builder().id(11).currencyCode("USD").amount(new BigDecimal("-20")).build(),
                TuitionCreditEntry.builder().id(12).currencyCode("VND").amount(new BigDecimal("900000")).build()));
        var quote=service.quote(30,actor);
        assertThat(quote.chargeId()).isEqualTo(20);assertThat(quote.currencyCode()).isEqualTo("USD");
        assertThat(quote.amount()).isEqualByComparingTo("100.01");assertThat(quote.availableCredit()).isEqualByComparingTo("100");
        verify(callers).requireNodeInScope(staff,2);verify(finance).assertCanConfirmPayments(actor);
        verifyNoInteractions(accounts,registrations);verify(credits,never()).save(any());
    }
    @Test void staffQuoteNeedsADueCharge() {
        when(charges.findByRegistrationRequestIdAndStatus(30,TuitionChargeStatus.DUE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.quote(30,actor)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo("TUITION_CHARGE_NOT_DUE"));
    }
    @Test void staffQuoteDoesNotLeakOutsideTheChargeScope() {
        var staff=new CallerContext(2,1,false,40,StaffRole.RECEPTION,false,"branch","root");
        when(callers.resolve(actor)).thenReturn(staff);when(callers.requireStudent(staff,5)).thenReturn(student);
        when(charges.findByRegistrationRequestIdAndStatus(30,TuitionChargeStatus.DUE)).thenReturn(Optional.of(charge));
        doThrow(new ForbiddenException("out of scope")).when(callers).requireNodeInScope(staff,2);
        assertThatThrownBy(() -> service.quote(30,actor)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(credits);
    }
    @Test void insufficientBalanceLeavesRegistrationUnpaid() {
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of());
        assertThatThrownBy(() -> service.pay(20,actor)).isInstanceOf(BusinessException.class);
        verify(credits,never()).save(any());verifyNoInteractions(registrations);
    }
    @Test void failedConfirmationThrowsToRollBackWholeTransaction() {
        when(registrations.confirmChargePaymentCredit(charge,99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.pay(20,actor)).isInstanceOf(BusinessException.class);
        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.DUE);verify(charges,never()).save(any());
    }
    @Test void foreignAccountIsRejected() {
        var foreign=new TuitionCreditAccount();ReflectionTestUtils.setField(foreign,"rootTenantId",100);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(foreign));
        assertThatThrownBy(() -> service.pay(20,actor)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(credits,registrations);
    }
}
