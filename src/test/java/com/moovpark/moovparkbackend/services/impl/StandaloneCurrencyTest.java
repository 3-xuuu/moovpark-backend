package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StandaloneCurrencyTest {
    private PartnerRepository partners;
    private MoovPassKeyRepository keys;
    private CenterKeyConfigRepository configs;
    private SessionLedgerService sessions;
    private RevenueLedgerService revenue;
    private MoovPassKeyServiceImpl service;
    private CenterKeyConfig config;
    private Partner branch;

    @BeforeEach
    void setup() {
        partners = mock(PartnerRepository.class); keys = mock(MoovPassKeyRepository.class);
        configs = mock(CenterKeyConfigRepository.class); sessions = mock(SessionLedgerService.class);
        revenue = mock(RevenueLedgerService.class);
        service = new MoovPassKeyServiceImpl(keys, partners, mock(ClassRepository.class), mock(StudentRepository.class),
                mock(ParentRepository.class), mock(QRCodeService.class), configs, mock(ClassScheduleRepository.class),
                revenue, mock(PlanQuotaValidator.class), mock(DelegationGuard.class), mock(InvoiceRepository.class),
                mock(SessionPurchasePricing.class), mock(BankAccountService.class), mock(CallerContextService.class),
                mock(FinanceSettingsService.class), mock(MoovPassSessionAdjustmentRepository.class),
                mock(PassTypePolicy.class), sessions, mock(RenewalCarryService.class), mock(SessionPriceResolver.class));
        branch = Partner.builder().id(2).parentId(1).type(PartnerType.PARTNER).country("VN").build();
        when(partners.findById(2)).thenReturn(Optional.of(branch));
        config = CenterKeyConfig.builder().centerId(1).price(new BigDecimal("10"))
                .currencyCode("USD").defaultSessions(3).build();
        when(configs.existsByCenterIdAndPassTypeAndEffectiveToIsNull(eq(1), anyInt())).thenReturn(true);
        when(configs.findByCenterIdAndPassTypeAndEffectiveToIsNull(eq(1), anyInt())).thenReturn(Optional.of(config));
        when(keys.save(any())).thenAnswer(call -> { MoovPassKey key = call.getArgument(0); key.setId(7); return key; });
    }

    @Test
    void sessionSaleCopiesSelectedConfigCurrencyIntoKeyAndExplicitPurchase() {
        var result = service.generateKeys(new GenerateMoovPassRequest("par-9", 8, 3, 3, 1, null, null), 2);
        var key = savedKeys(1).getFirst();
        assertThat(result.count()).isEqualTo(1);
        // config.price (10) is the TOTAL for defaultSessions (3); quantity 3 = the full bundle, so no x3 (TC-C-12).
        assertThat(key.getIssuePrice()).isEqualByComparingTo("10");
        assertThat(key.getIssueCurrencyCode()).isEqualTo("USD");
        assertThat(key.getTotalSessions()).isEqualTo(3);
        assertThat(key.getRemainingSessions()).isEqualTo(3);
        assertThat(key.getPartnerId()).isEqualTo(2);
        assertThat(key.getClassId()).isEqualTo(8);
        assertThat(key.getParentId()).isEqualTo(9);
        verify(sessions).recordPurchase(key, 3, "STANDALONE", 7, null, new BigDecimal("10"), "USD");
        verify(sessions, never()).recordPurchase(any(), anyInt(), any(), any(), any());
        verify(revenue).recordMoovPassStandaloneRevenue(key);
    }

    @Test
    void batchRetainsCountAndSingleSelectedCurrency() {
        var result = service.generateKeys(new GenerateMoovPassRequest(null, null, 1, 1, 2, "Child", null), 2);
        assertThat(result.count()).isEqualTo(2);
        assertThat(savedKeys(2)).allSatisfy(key -> {
            assertThat(key.getIssuePrice()).isEqualByComparingTo("10");
            assertThat(key.getIssueCurrencyCode()).isEqualTo("USD");
            assertThat(key.getTotalSessions()).isEqualTo(1);
        });
        verify(configs).findByCenterIdAndPassTypeAndEffectiveToIsNull(1, 1);
    }

    @ParameterizedTest
    @CsvSource({"usd,USD", "idr,IDR"})
    void sourceCasingNormalizesUnderTurkishLocale(String source, String expected) {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR")); config.setCurrencyCode(source);
            service.generateKeys(entry(), 2);
            assertThat(savedKeys(1).getFirst().getIssueCurrencyCode()).isEqualTo(expected);
        } finally { Locale.setDefault(previous); }
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "US", "USDD", "U1D", "€UR"})
    void invalidPaidConfigFailsBeforeMoneyOrKeyPersistence(String currency) {
        config.setCurrencyCode(currency);
        assertThatThrownBy(() -> service.generateKeys(entry(), 2)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo("STANDALONE_CURRENCY_REQUIRED"));
        verify(keys, never()).save(any()); verifyNoInteractions(sessions, revenue);
    }

    @Test
    void freeUnknownIssueKeepsZeroAmount() {
        config.setPrice(BigDecimal.ZERO); config.setCurrencyCode(null);
        service.generateKeys(entry(), 2);
        var key = savedKeys(1).getFirst();
        assertThat(key.getIssuePrice()).isZero(); assertThat(key.getIssueCurrencyCode()).isNull();
        verify(sessions).recordPurchase(key, 1, "STANDALONE", 7, null, BigDecimal.ZERO, null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "US", "U1D"})
    void freeIssueWithMalformedConfigCurrencyStoresUnknownCurrency(String currency) {
        config.setPrice(BigDecimal.ZERO); config.setCurrencyCode(currency);
        service.generateKeys(entry(), 2);
        var key = savedKeys(1).getFirst();
        assertThat(key.getIssuePrice()).isZero(); assertThat(key.getIssueCurrencyCode()).isNull();
        verify(sessions).recordPurchase(key, 1, "STANDALONE", 7, null, BigDecimal.ZERO, null);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"USD"})
    void standaloneRevenueUsesSnapshotAndPreservesCommissionScopeAndCustody(String currency) {
        var ledger = mock(RevenueLedgerRepository.class);
        var writer = new RevenueLedgerServiceImpl(null, ledger, mock(SessionLedgerRepository.class), partners,
                mock(TuitionCreditEntryRepository.class));
        branch.setCommissionPercent(new BigDecimal("10"));
        var key = MoovPassKey.builder().id(7).partnerId(2).issuePrice(new BigDecimal("100"))
                .issueCurrencyCode(currency).build();
        writer.recordMoovPassStandaloneRevenue(key);
        var row = ArgumentCaptor.forClass(RevenueLedger.class); verify(ledger).save(row.capture());
        // Unknown issue currency falls back to the tenant currency (branch country VN).
        assertThat(row.getValue().getCurrencyCode()).isEqualTo(currency == null ? "VND" : currency);
        assertThat(row.getValue().getGrossAmount()).isEqualByComparingTo("100");
        assertThat(row.getValue().getComplexNet()).isEqualByComparingTo("10");
        assertThat(row.getValue().getZoneNet()).isEqualByComparingTo("90");
        assertThat(row.getValue().getComplexId()).isEqualTo(1);
        assertThat(row.getValue().getZoneId()).isEqualTo(2);
        assertThat(row.getValue().getCustodianNodeId()).isEqualTo(2);
    }

    @Test
    void revenueStillSkipsRepeatedAndNonpositiveKeys() {
        var ledger = mock(RevenueLedgerRepository.class);
        var writer = new RevenueLedgerServiceImpl(null, ledger, mock(SessionLedgerRepository.class), partners,
                mock(TuitionCreditEntryRepository.class));
        var key = MoovPassKey.builder().id(7).partnerId(2).issuePrice(new BigDecimal("100"))
                .issueCurrencyCode("USD").build();
        when(ledger.existsBySourceTypeAndSourceRefId(RevenueSourceType.MOOVPASS_STANDALONE, 7)).thenReturn(true);
        writer.recordMoovPassStandaloneRevenue(key);
        when(ledger.existsBySourceTypeAndSourceRefId(RevenueSourceType.MOOVPASS_STANDALONE, 7)).thenReturn(false);
        key.setIssuePrice(BigDecimal.ZERO); writer.recordMoovPassStandaloneRevenue(key);
        key.setIssuePrice(null); writer.recordMoovPassStandaloneRevenue(key);
        verify(ledger, never()).save(any());
    }

    @Test
    void royaltyUsesKeyEvidenceDespiteCurrentConfigAndCountry() {
        var calculator = new PlatformFeeCalculator(partners, keys, configs, mock(InvoiceRepository.class),
                mock(RevenueLedgerRepository.class), mock(PlatformFeeRuleRepository.class));
        var from = LocalDateTime.of(2026, 9, 1, 0, 0); var to = from.plusMonths(1);
        when(partners.findIdsByParentId(2)).thenReturn(List.of());
        when(keys.findForRevenueByPartnerIds(List.of(2), from, to)).thenReturn(List.of(
                MoovPassKey.builder().partnerId(2).issuePrice(new BigDecimal("100"))
                        .issueCurrencyCode("USD").generatedAt(from).build()));
        config.setCurrencyCode("VND"); config.setPrice(new BigDecimal("999"));
        var rows = calculator.computeForPartner(2, from, to);
        assertThat(PlatformFeeCalculator.currencyOf(rows)).isEqualTo("USD");
        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.base()).isEqualByComparingTo("100");
            assertThat(row.fee()).isEqualByComparingTo("5");
        });
    }

    @Test
    void keyWithCurrencyButWithoutIssuePriceDoesNotTurnConfigIntoEvidence() {
        var calculator = new PlatformFeeCalculator(partners, keys, configs, mock(InvoiceRepository.class),
                mock(RevenueLedgerRepository.class), mock(PlatformFeeRuleRepository.class));
        var from = LocalDateTime.of(2026, 9, 1, 0, 0); var to = from.plusMonths(1);
        when(keys.findForRevenueByPartnerIds(List.of(2), from, to)).thenReturn(List.of(
                MoovPassKey.builder().partnerId(2).issueCurrencyCode("USD").generatedAt(from).build()));
        var rows = calculator.computeForPartner(2, from, to);
        assertThat(rows.getFirst().currency()).isNull();
        assertThatThrownBy(() -> PlatformFeeCalculator.currencyOf(rows)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo("ROYALTY_CURRENCY_REVIEW_REQUIRED"));
    }

    private GenerateMoovPassRequest entry() {
        return new GenerateMoovPassRequest(null, null, 1, 1, 1, "Child", null);
    }

    private List<MoovPassKey> savedKeys(int count) {
        var capture = ArgumentCaptor.forClass(MoovPassKey.class); verify(keys, times(count)).save(capture.capture());
        return capture.getAllValues();
    }
}
