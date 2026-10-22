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
            .tuitionCreditChargeId(20).build();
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
        assertThat(rows.getAllValues()).extracting(RevenueLedger::getCustodianNodeId).containsExactly(1,3);
        assertThat(rows.getAllValues()).allSatisfy(e -> {
            assertThat(e.getZoneId()).isEqualTo(2);assertThat(e.getSourceType()).isEqualTo(RevenueSourceType.REGISTRATION_FEE);
            assertThat(e.getSourceRefId()).isEqualTo(30);
        });
        assertThat(rows.getAllValues().stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO,BigDecimal::add))
                .isEqualByComparingTo("100.01");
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
}
