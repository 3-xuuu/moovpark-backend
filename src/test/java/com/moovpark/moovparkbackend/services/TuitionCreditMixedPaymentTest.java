package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.TuitionCreditPaymentService.MixedRequest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
class TuitionCreditMixedPaymentTest {
    @Mock CallerContextService callers; @Mock GuardianAccessService guardians; @Mock FinanceSettingsService finance;
    @Mock TuitionChargeRepository charges; @Mock TuitionCreditAccountRepository accounts;
    @Mock TuitionCreditEntryRepository credits; @Mock RegistrationService registrations;
    @Mock BankAccountService banks; @Mock InvoiceRepository invoices;
    @Mock TuitionCreditHoldService holds; @Mock RegistrationPaymentCleanup paymentCleanup;
    @InjectMocks TuitionCreditPaymentService service;
    User actor=User.builder().id(99).build();
    Student student=Student.builder().id(5).rootTenantId(1).build();
    CallerContext staff=new CallerContext(1,1,true,null,null,true,"root","root");
    TuitionCharge charge=TuitionCharge.builder().id(20).studentId(5).partnerId(2).registrationRequestId(30)
            .classId(40).currencyCode("USD").totalAmount(new BigDecimal("100.01")).status(TuitionChargeStatus.DUE).build();
    Invoice receipt;
    MixedRequest cash(String credit,String collected) {
        return new MixedRequest(new BigDecimal(credit),new BigDecimal(collected),InvoicePaymentMethod.CASH,null,null);
    }
    MixedRequest bank(Integer index,String reference) {
        return new MixedRequest(new BigDecimal("30"),new BigDecimal("70.01"),InvoicePaymentMethod.BANK_TRANSFER,index,reference);
    }
    @BeforeEach void setup() {
        when(charges.findByIdForUpdate(20)).thenReturn(Optional.of(charge));
        when(callers.resolve(actor)).thenReturn(staff);when(callers.requireStudent(staff,5)).thenReturn(student);
        var account=new TuitionCreditAccount();ReflectionTestUtils.setField(account,"studentId",5);ReflectionTestUtils.setField(account,"rootTenantId",1);
        when(accounts.lockAccount(5)).thenReturn(Optional.of(account));
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(10).studentId(5).rootTenantId(1).currencyCode("USD")
                        .custodianNodeId(3).sourceRevenueId(80).amount(new BigDecimal("30")).build()));
        when(banks.resolveManualCustodianId(1,InvoicePaymentMethod.CASH)).thenReturn(1);
        when(banks.resolveManualCustodianId(1,InvoicePaymentMethod.BANK_TRANSFER)).thenReturn(4);
        when(banks.listActiveForPayment(1)).thenReturn(List.of(new BankAccountDetail(0,"bank-id","123","Bank","Owner",null,true,"123456")));
        when(registrations.confirmChargePaymentMixed(eq(charge),eq(99),any())).thenAnswer(i -> {
            RegistrationService.MixedCreditEvidence e=i.getArgument(2);
            receipt=Invoice.builder().id(70).amount(charge.getTotalAmount()).tuitionCreditAmount(e.creditAmount())
                    .tuitionCreditPaymentHash(e.requestHash()).tuitionCreditChargeId(20).paymentMethod(e.method())
                    .custodianNodeId(e.custodianNodeId()).bankInfoSnapshot(e.bankSnapshot()).paymentReference(e.paymentReference()).build();
            when(invoices.findById(70)).thenReturn(Optional.of(receipt));return Optional.of(receipt);
        });
    }
    @Test void cashSettlementUsesOnlyChosenCreditAndCollectsExactRemainder() {
        var result=service.payMixed(20,cash("30","70.01"),actor);
        assertThat(result.invoiceId()).isEqualTo(70);assertThat(result.status()).isEqualTo("PAID");
        assertThat(result.creditAmount()).isEqualByComparingTo("30");assertThat(result.collectedAmount()).isEqualByComparingTo("70.01");
        assertThat(result.currencyCode()).isEqualTo("USD");assertThat(charge.getInvoiceId()).isEqualTo(70);
        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);assertThat(charge.getPaidAt()).isNotNull();
        assertThat(receipt.getAmount()).isEqualByComparingTo("100.01");assertThat(receipt.getCustodianNodeId()).isEqualTo(1);
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.CASH);assertThat(receipt.getBankInfoSnapshot()).isNull();
        var saved=ArgumentCaptor.forClass(TuitionCreditEntry.class);verify(credits).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("-30");
        assertThat(saved.getValue().getCustodianNodeId()).isEqualTo(3);assertThat(saved.getValue().getSourceRevenueId()).isEqualTo(80);
        assertThat(saved.getValue().getCreditEntryId()).isEqualTo(10);assertThat(saved.getValue().getChargeId()).isEqualTo(20);
        assertThat(saved.getValue().getStudentId()).isEqualTo(5);assertThat(saved.getValue().getRootTenantId()).isEqualTo(1);
        assertThat(saved.getValue().getCurrencyCode()).isEqualTo("USD");assertThat(saved.getValue().getActorUserId()).isEqualTo(99);
        var order=inOrder(charges,accounts,credits,registrations);
        order.verify(charges).findByIdForUpdate(20);order.verify(accounts).ensureAccount(5,1);order.verify(accounts).lockAccount(5);
        order.verify(credits).findByRootTenantIdAndStudentIdOrderByIdAsc(1,5);order.verify(credits).save(any());order.verify(credits).flush();
        order.verify(registrations).confirmChargePaymentMixed(eq(charge),eq(99),any());
    }
    @Test void bankSettlementSnapshotsActualReceivingAccountAndCustodian() {
        service.payMixed(20,bank(0," ref-123 "),actor);
        assertThat(receipt.getPaymentReference()).isEqualTo("ref-123");assertThat(receipt.getCustodianNodeId()).isEqualTo(4);
        assertThat(receipt.getBankInfoSnapshot().id()).isEqualTo("bank-id");
        assertThat(receipt.getBankInfoSnapshot().bankAccountNumber()).isEqualTo("123");
        assertThat(receipt.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
    }
    @Test void normalizedReplayReturnsOriginalReceiptWithoutSpendingAgain() {
        service.payMixed(20,cash("30","70.01"),actor);
        var result=service.payMixed(20,cash("30.00","70.010"),actor);
        assertThat(result.invoiceId()).isEqualTo(70);assertThat(result.creditAmount()).isEqualByComparingTo("30");
        verify(credits,times(1)).save(any());verify(registrations,times(1)).confirmChargePaymentMixed(any(),any(),any());
        verify(finance,times(2)).assertCanConfirmPayments(actor);
    }
    @Test void bankReplayDoesNotDependOnTheAccountStillBeingActive() {
        service.payMixed(20,bank(0,"ref-123"),actor);
        when(banks.listActiveForPayment(1)).thenReturn(List.of());
        assertThat(service.payMixed(20,bank(0," ref-123 "),actor).invoiceId()).isEqualTo(70);
        verify(banks,times(1)).listActiveForPayment(1);verify(credits,times(1)).save(any());
    }
    @Test void changedReplayCannotReplaceReceiptEvidence() {
        service.payMixed(20,cash("30","70.01"),actor);
        assertThatThrownBy(() -> service.payMixed(20,cash("29","71.01"),actor)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("different payment evidence")
                .satisfies(e -> assertThat(((BusinessException)e).getErrorCode()).isEqualTo("TUITION_MIXED_PAYMENT_MISMATCH"));
        verify(credits,times(1)).save(any());
    }
    @Test void absentReferenceAndLiteralNullAreDifferentEvidence() {
        service.payMixed(20,cash("30","70.01"),actor);
        var changed=new MixedRequest(new BigDecimal("30"),new BigDecimal("70.01"),InvoicePaymentMethod.CASH,null,"null");
        assertThatThrownBy(() -> service.payMixed(20,changed,actor)).hasMessageContaining("different payment evidence");
        verify(credits,times(1)).save(any());
    }
    @Test void parentCannotSelfConfirmCash() {
        when(callers.resolve(actor)).thenReturn(new CallerContext(CallerContext.Persona.PARENT,null,null,false,null,null,false,null,null,List.of(),null,7,List.of(5)));
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(accounts,credits,registrations,banks);
    }
    @Test void scopeAndFinancialPermissionAreRequiredEvenForReplay() {
        doThrow(new ForbiddenException("foreign charge")).when(callers).requireNodeInScope(staff,2);
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).hasMessageContaining("foreign charge");
        doReturn(null).when(callers).requireNodeInScope(staff,2);
        doThrow(new ForbiddenException("payment denied")).when(finance).assertCanConfirmPayments(actor);
        charge.setStatus(TuitionChargeStatus.PAID);charge.setInvoiceId(70);
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).hasMessageContaining("payment denied");
        verifyNoInteractions(accounts,credits,registrations,banks,invoices);
    }
    @ParameterizedTest @CsvSource({"0,100.01","-1,101.01","100.01,0","101.01,-1","30,70","30.001,70.009","10000000000000000,1"})
    void invalidSplitsNeverDebit(String credit,String collected) {
        assertThatThrownBy(() -> service.payMixed(20,cash(credit,collected),actor)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(accounts,credits,registrations,banks);
    }
    @Test void zeroDecimalCurrencyRejectsFractionalComponents() {
        charge.setCurrencyCode("VND");charge.setTotalAmount(new BigDecimal("100"));
        assertThatThrownBy(() -> service.payMixed(20,cash("30.01","69.99"),actor)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(accounts,credits,registrations,banks);
    }
    @Test void invalidMethodAndMissingOrInactiveBankCannotDebit() {
        List<MixedRequest> invalid=List.of(new MixedRequest(new BigDecimal("30"),new BigDecimal("70.01"),InvoicePaymentMethod.PAYOS,null,null),
                bank(null,"ref"),bank(-1,"ref"),bank(0," "),bank(0,"x".repeat(201)),bank(1,"ref"));
        for (var request:invalid) assertThatThrownBy(() -> service.payMixed(20,request,actor)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(accounts,credits,registrations);
    }
    @Test void bankReferenceAlreadyUsedCannotBeAppliedToAnotherCharge() {
        when(invoices.existsByCustodianNodeIdAndPaymentMethodAndPaymentReferenceAndTuitionCreditPaymentHashIsNotNull(4,InvoicePaymentMethod.BANK_TRANSFER,"ref"))
                .thenReturn(true);
        assertThatThrownBy(() -> service.payMixed(20,bank(0,"ref"),actor)).hasMessageContaining("already settled");
        verifyNoInteractions(accounts,credits,registrations);
    }
    @Test void otherCurrencyCreditDoesNotCoverChosenPortion() {
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,5)).thenReturn(List.of(
                TuitionCreditEntry.builder().id(10).currencyCode("EUR").amount(new BigDecimal("100")).build()));
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).hasMessageContaining("not enough tuition credit");
        verify(credits,never()).save(any());verifyNoInteractions(registrations);
    }
    @Test void failedConfirmationLeavesChargeUnpaidAndThrowsForTransactionRollback() {
        when(registrations.confirmChargePaymentMixed(eq(charge),eq(99),any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).hasMessageContaining("no longer awaiting payment");
        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.DUE);assertThat(charge.getInvoiceId()).isNull();
        verify(charges,never()).save(any());
    }
    @Test void nonDueChargeCannotCollectOrDebit() {
        charge.setStatus(TuitionChargeStatus.CANCELLED);
        assertThatThrownBy(() -> service.payMixed(20,cash("30","70.01"),actor)).hasMessageContaining("due tuition charge");
        verifyNoInteractions(accounts,credits,registrations,banks);
    }
}
