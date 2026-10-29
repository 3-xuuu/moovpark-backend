package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TuitionCreditEntry;
import com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TuitionCreditServiceTest {
    private TuitionCreditEntry row(int id,String currency,String amount,Integer original) {
        return TuitionCreditEntry.builder().id(id).rootTenantId(1).studentId(5).currencyCode(currency)
                .amount(new BigDecimal(amount)).creditEntryId(original).sourceRevenueId(80+id).custodianNodeId(10+id).build();
    }
    @Test void spendsFifoAfterEarlierApplicationsAndPreservesCustody() {
        var first=row(1,"VND","100000",null);var second=row(2,"VND","200000",null);
        var result=TuitionCreditService.allocate(List.of(first,second,row(3,"VND","-70000",1)),"VND",new BigDecimal("100000"));
        assertThat(result).hasSize(2);
        assertThat(result.get(0).amount()).isEqualByComparingTo("30000");
        assertThat(result.get(1).amount()).isEqualByComparingTo("70000");
        assertThat(result.get(1).credit().getCustodianNodeId()).isEqualTo(12);
        assertThat(first.getAmount()).isEqualByComparingTo("100000");
    }
    @Test void moneyInAnotherCurrencyCannotFundTuition() {
        assertThatThrownBy(() -> TuitionCreditService.allocate(List.of(row(1,"USD","100",null)),"VND",BigDecimal.ONE))
                .isInstanceOf(BusinessException.class).hasMessageContaining("not enough");
    }
    /** A pending online checkout has already reserved the credit; a counter payment must not spend it twice. */
    @Test void activeHoldIsNotAvailableToAnotherPayment() {
        var issuance=row(1,"USD","10.00",null);
        assertThatThrownBy(() -> TuitionCreditService.allocate(List.of(issuance),"USD",new BigDecimal("8.00"),
                java.util.Map.of(1,new BigDecimal("5.00"))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("not enough");
        var result=TuitionCreditService.allocate(List.of(issuance),"USD",new BigDecimal("5.00"),
                java.util.Map.of(1,new BigDecimal("5.00")));
        assertThat(result).singleElement().satisfies(p -> assertThat(p.amount()).isEqualByComparingTo("5.00"));
    }
    @Test void exhaustedIssuanceCannotBeSpentAgain() {
        assertThatThrownBy(() -> TuitionCreditService.allocate(List.of(row(1,"USD","10",null),row(2,"USD","-10",1)),"USD",BigDecimal.ONE))
                .isInstanceOf(BusinessException.class);
    }
    @Test void keepsCentsWithoutPointDenominationRounding() {
        var result=TuitionCreditService.allocate(List.of(row(1,"USD","10.01",null)),"USD",new BigDecimal("10.01"));
        assertThat(result.get(0).amount()).isEqualByComparingTo("10.01");
    }
    @Test void existingAllocatorAcceptsPartialLegacyCreditWithoutChangingChargeApplications() {
        var credit=row(1,"USD","6.00",null);credit.setEntryType("LEGACY_POINT_CREDIT");credit.setPointMigrationLedgerId(50);
        var used=row(2,"USD","-4.00",1);used.setEntryType("CHARGE_APPLICATION");
        var result=TuitionCreditService.allocate(List.of(credit,used),"USD",new BigDecimal("2.00"));
        assertThat(result).hasSize(1);assertThat(result.getFirst().amount()).isEqualByComparingTo("2.00");
    }
    @Test void rejectsFractionalMinorUnitAndZero() {
        assertThatThrownBy(() -> TuitionCreditService.allocate(List.of(row(1,"VND","10",null)),"VND",new BigDecimal("1.01")))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> TuitionCreditService.allocate(List.of(),"USD",BigDecimal.ZERO)).isInstanceOf(BusinessException.class);
    }
    @Test void sourceMoneyMustMatchIssuedCredit() {
        var repository=mock(TuitionCreditEntryRepository.class);
        var service=new TuitionCreditService(repository);
        assertThatThrownBy(() -> service.issueExit(1,5,90,"VND",new BigDecimal("1000"),
                List.of(new RevenueLedgerService.CreditFunding(10,1,new BigDecimal("999"))),7)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(repository);
    }
    @Test void issuesStudentCreditWithOriginalFundingWithoutWallet() {
        var repository=mock(TuitionCreditEntryRepository.class);
        new TuitionCreditService(repository).issueExit(1,5,90,"USD",new BigDecimal("10.01"),
                List.of(new RevenueLedgerService.CreditFunding(10,2,new BigDecimal("10.01"))),7);
        verify(repository).save(argThat(e -> e.getExitId()==90 && e.getStudentId()==5 && e.getTransferId()==null
                && e.getSourceRevenueId()==10 && e.getCustodianNodeId()==2 && e.getAmount().compareTo(new BigDecimal("10.01"))==0));
    }
}
