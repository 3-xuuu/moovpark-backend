package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RevenueCurrencyTest {
    private final RevenueLedgerRepository ledger = mock(RevenueLedgerRepository.class);
    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final RevenueLedgerServiceImpl service = new RevenueLedgerServiceImpl(null, ledger,
            mock(SessionLedgerRepository.class), partners, mock(TuitionCreditEntryRepository.class));
    private final MoovPassKey pass = MoovPassKey.builder().id(8).partnerId(1).build();

    @BeforeEach void setup() {
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1)
                .type(PartnerType.COMPLEX).country("VN").build()));
        when(ledger.save(any())).thenAnswer(i -> {
            RevenueLedger row = i.getArgument(0); row.setId(90); return row;
        });
    }

    private List<RevenueLedger> saved(int count) {
        var rows = ArgumentCaptor.forClass(RevenueLedger.class);
        verify(ledger, times(count)).save(rows.capture());
        return rows.getAllValues();
    }

    @ParameterizedTest @NullSource @ValueSource(strings = {"USD", "VND"})
    void sellerRevenueKeepsReceiptCurrencyDespitePartnerCountry(String currency) {
        service.recordGuestOrderRevenue(Invoice.builder().guestOrderId(3).partnerId(1)
                .amount(new BigDecimal("12.34")).currencyCode(currency).build());
        assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo(currency);
    }

    @Test void registrationKeepsReceiptCurrency() {
        service.recordRegistrationRevenue(RegistrationRequest.builder().id(7).partnerId(1).build(),
                Invoice.builder().amount(new BigDecimal("12.34")).currencyCode("USD").build());
        assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo("USD");
    }

    @Test void explicitSessionTopupKeepsCurrency() {
        service.recordMoovPassTopUp(pass, new BigDecimal("12.34"), "top-up", 1, "USD");
        assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo("USD");
    }

    @ParameterizedTest @CsvSource({"usd, USD", "uSd, USD", "idr, IDR"})
    void sourceCodeCasingDoesNotBreakPreviouslyAcceptedCurrencies(String source, String expected) {
        service.recordMoovPassTopUp(pass, new BigDecimal("12.34"), "existing quote", 1, source);
        assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo(expected);
    }

    @Test void legacyTopupSignatureKeepsUnknownCurrency() {
        service.recordMoovPassTopUp(pass, new BigDecimal("12.34"), "legacy", 1);
        assertThat(saved(1).get(0).getCurrencyCode()).isNull();
    }

    @Test void pointTopupKeepsCurrency() {
        service.recordPointTopup(PointTopup.builder().id(4).rootPartnerId(1)
                .amount(new BigDecimal("12.34")).currencyCode("USD").build());
        assertThat(saved(1).get(0).getCurrencyCode()).isEqualTo("USD");
    }

    @Test void pointSpendAndOffsetKeepSameCurrency() {
        service.recordPointRedemption(PointOrder.builder().id(4).sellerNodeId(1).rootPartnerId(1)
                .moneyValue(new BigDecimal("12.34")).currencyCode("USD").build());
        assertThat(saved(2)).extracting(RevenueLedger::getCurrencyCode).containsExactly("USD", "USD");
    }

    @Test void pointFundedSessionsAndOffsetKeepSameCurrency() {
        service.recordMoovPassPaidWithPoints(pass, new BigDecimal("12.34"), "points", 1, "USD");
        assertThat(saved(2)).extracting(RevenueLedger::getCurrencyCode).containsExactly("USD", "USD");
    }

    @Test void pointRefundKeepsProgramCurrency() {
        service.recordPointRefund(1, 4, new BigDecimal("12.34"), "close", "USD");
        var row = saved(1).get(0);
        assertThat(row.getCurrencyCode()).isEqualTo("USD");
        assertThat(row.getGrossAmount()).isEqualByComparingTo("-12.34");
    }

    @Test void legacyPointSignaturesKeepUnknownCurrency() {
        service.recordPointRefund(1, 4, new BigDecimal("12.34"), "legacy");
        service.recordMoovPassPaidWithPoints(pass, new BigDecimal("12.34"), "legacy", 1);
        assertThat(saved(3)).extracting(RevenueLedger::getCurrencyCode).containsExactly(null, null, null);
    }

    @ParameterizedTest @NullSource @ValueSource(strings = {"USD", "VND"})
    void reversalCopiesOriginalCurrencyEvenWhenCountryIsDifferent(String currency) {
        when(ledger.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.EVENT_TICKET, 4))
                .thenReturn(List.of(RevenueLedger.builder().id(3).complexId(1).grossAmount(new BigDecimal("12.34"))
                        .zoneNet(BigDecimal.ZERO).complexNet(new BigDecimal("12.34")).currencyCode(currency).build()));
        service.recordEventTicketReversal(4, "cancel");
        var row = saved(1).get(0);
        assertThat(row.getCurrencyCode()).isEqualTo(currency);
        assertThat(row.getGrossAmount()).isEqualByComparingTo("-12.34");
        verifyNoInteractions(partners);
    }
}
