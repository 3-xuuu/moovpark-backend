package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.impl.RevenueLedgerServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class TuitionCreditRevenueTest {
    final RevenueLedgerRepository ledger=mock(RevenueLedgerRepository.class);
    final PartnerRepository partners=mock(PartnerRepository.class);
    final TuitionCreditEntryRepository credits=mock(TuitionCreditEntryRepository.class);
    final RevenueLedgerServiceImpl service=new RevenueLedgerServiceImpl(null,ledger,mock(SessionLedgerRepository.class),partners,credits);
    final RegistrationRequest registration=RegistrationRequest.builder().id(30).studentId(5).partnerId(2).build();
    final Invoice invoice=Invoice.builder().amount(new BigDecimal("100.01")).paymentMethod(InvoicePaymentMethod.TUITION_CREDIT)
            .tuitionCreditChargeId(20).currencyCode("USD").build();
    TuitionCreditRevenueTest() {
        when(partners.findById(2)).thenReturn(Optional.of(Partner.builder().id(2).parentId(1).type(PartnerType.PARTNER).build()));
    }
    private TuitionCreditEntry debit(int id,String amount,int custodian) {
        return TuitionCreditEntry.builder().id(id).studentId(5).chargeId(20).creditEntryId(10+id).custodianNodeId(custodian)
                .amount(new BigDecimal(amount)).build();
    }
    @Test void recognizesTuitionAtNewSellerWithOriginalMoneyCustodians() {
        when(credits.findByChargeIdOrderByIdAsc(20)).thenReturn(List.of(debit(1,"-30",1),debit(2,"-70.01",3)));
        service.recordRegistrationRevenue(registration,invoice);
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(ledger,times(2)).save(rows.capture());
        assertThat(rows.getAllValues()).allSatisfy(r -> assertThat(r.getCurrencyCode()).isEqualTo("USD"));
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCustodianNodeId).containsExactly(1,3);
        assertThat(rows.getAllValues()).allSatisfy(e -> {
            assertThat(e.getZoneId()).isEqualTo(2);assertThat(e.getSourceType()).isEqualTo(RevenueSourceType.REGISTRATION_FEE);
            assertThat(e.getSourceRefId()).isEqualTo(30);
        });
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("100.01");
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(BigDecimal.ZERO,BigDecimal.ZERO);
    }
    @Test void mismatchedAmountCannotProduceTuitionRevenue() {
        when(credits.findByChargeIdOrderByIdAsc(20)).thenReturn(List.of(debit(1,"-100",1)));
        assertThatThrownBy(() -> service.recordRegistrationRevenue(registration,invoice)).isInstanceOf(BusinessException.class);
        verify(ledger,never()).save(any());
    }
    @Test void replayDoesNotRecognizeRevenueAgain() {
        when(ledger.existsBySourceTypeAndSourceRefId(RevenueSourceType.REGISTRATION_FEE,30)).thenReturn(true);
        service.recordRegistrationRevenue(registration,invoice);verifyNoInteractions(credits);verify(ledger,never()).save(any());
    }
    @Test void mixedReceiptSeparatesOriginalCreditCustodiansFromNewMoneyCollector() {
        invoice.setPaymentMethod(InvoicePaymentMethod.CASH);invoice.setCustodianNodeId(2);
        invoice.setTuitionCreditAmount(new BigDecimal("30"));invoice.setTuitionCreditPaymentHash("a".repeat(64));
        when(credits.findByChargeIdOrderByIdAsc(20)).thenReturn(List.of(debit(1,"-10",1),debit(2,"-20",3)));
        service.recordRegistrationRevenue(registration,invoice);
        var rows=ArgumentCaptor.forClass(RevenueLedger.class);verify(ledger,times(3)).save(rows.capture());
        assertThat(rows.getAllValues()).allSatisfy(r -> assertThat(r.getCurrencyCode()).isEqualTo("USD"));
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCustodianNodeId).containsExactly(1,3,2);
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getGrossAmount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("10"),new BigDecimal("20"),new BigDecimal("70.01"));
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("100.01");
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCashMovementAmount)
                .usingElementComparator(BigDecimal::compareTo).containsExactly(BigDecimal.ZERO,BigDecimal.ZERO,new BigDecimal("70.01"));
    }
    @Test void mixedReceiptCannotRecognizeRevenueWithMissingCreditOrCollector() {
        invoice.setPaymentMethod(InvoicePaymentMethod.BANK_TRANSFER);invoice.setTuitionCreditAmount(new BigDecimal("30"));
        invoice.setTuitionCreditPaymentHash("a".repeat(64));invoice.setCustodianNodeId(2);
        when(credits.findByChargeIdOrderByIdAsc(20)).thenReturn(List.of(debit(1,"-29.99",1)));
        assertThatThrownBy(() -> service.recordRegistrationRevenue(registration,invoice)).isInstanceOf(BusinessException.class);
        when(credits.findByChargeIdOrderByIdAsc(20)).thenReturn(List.of(debit(1,"-30",1)));
        invoice.setCustodianNodeId(null);
        assertThatThrownBy(() -> service.recordRegistrationRevenue(registration,invoice)).isInstanceOf(BusinessException.class);
        verify(ledger,never()).save(any());
    }
}
