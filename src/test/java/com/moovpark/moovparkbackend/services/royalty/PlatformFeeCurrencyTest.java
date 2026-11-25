package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlatformFeeCurrencyTest {
    private static final LocalDateTime FROM = LocalDateTime.of(2026, 9, 1, 0, 0);
    private static final LocalDateTime TO = FROM.plusMonths(1);
    private static final LocalDateTime AT = FROM.plusDays(10);
    private PartnerRepository partners;
    private InvoiceRepository invoices;
    private MoovPassKeyRepository keys;
    private RevenueLedgerRepository ledger;
    private PlatformFeeCalculator calculator;
    private Partner root;

    @BeforeEach
    void setup() {
        partners = mock(PartnerRepository.class);
        invoices = mock(InvoiceRepository.class);
        keys = mock(MoovPassKeyRepository.class);
        ledger = mock(RevenueLedgerRepository.class);
        calculator = new PlatformFeeCalculator(partners, keys, mock(CenterKeyConfigRepository.class),
                invoices, ledger, mock(PlatformFeeRuleRepository.class));
        root = Partner.builder().id(1).type(PartnerType.COMPLEX).country("VN").name("HQ").build();
        when(partners.findById(1)).thenReturn(Optional.of(root));
        when(partners.findIdsByParentId(1)).thenReturn(List.of(2));
        when(partners.findAll()).thenReturn(List.of(root, branch()));
    }

    @Test
    void invoiceAndRefundKeepUsdAmountDateRateAndRootScope() {
        invoice("USD", "100");
        when(ledger.findByComplexIdAndSourceTypeInAndOccurredAtBetween(1,
                List.of(RevenueSourceType.POINT_REFUND, RevenueSourceType.ENROLLMENT_REFUND), FROM, TO)).thenReturn(List.of(
                RevenueLedger.builder().currencyCode("USD").grossAmount(new BigDecimal("-40"))
                        .occurredAt(AT).build()));
        var result = calculator.computeForPartner(1, FROM, TO);
        assertThat(result).hasSize(2).allSatisfy(a -> {
            assertThat(a.currency()).isEqualTo("USD");
            assertThat(a.date()).isEqualTo(AT.toLocalDate());
            assertThat(a.complexId()).isEqualTo(1);
            assertThat(a.feeRate()).isEqualByComparingTo("0.05");
        });
        assertThat(result.stream().map(PlatformFeeCalculator.FeeAccrual::base).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("60");
        assertThat(result.stream().map(PlatformFeeCalculator.FeeAccrual::fee).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("3");
        verify(invoices).findConfirmedInRange(List.of(2, 1), InvoiceStatus.CONFIRMED, FROM, TO);
        verify(keys).findForRevenueByPartnerIds(List.of(2, 1), FROM, TO);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void unknownInvoiceCurrencyDoesNotBecomeCountryCurrency(String currency) {
        invoice(currency, "100");
        assertThat(calculator.computeForPartner(1, FROM, TO)).allSatisfy(a -> {
            assertThat(a.currency()).isNull();
            assertThat(a.reviewRequired()).isTrue();
        });
        assertReview(calculator.computeAll(FROM, TO));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void zeroInvoiceWithoutCurrencyCarriesNoMoneyAndDoesNotBlockRoyalty(String currency) {
        when(invoices.findConfirmedInRange(List.of(2, 1), InvoiceStatus.CONFIRMED, FROM, TO))
                .thenReturn(List.of(receipt(currency, "0"), receipt("VND", "200")));
        var accruals = calculator.computeForPartner(1, FROM, TO);
        assertThat(accruals).noneMatch(PlatformFeeCalculator.FeeAccrual::reviewRequired);
        assertThat(PlatformFeeCalculator.currencyOf(accruals)).isEqualTo("VND");
    }

    @Test
    void zeroInvoiceThatNamesAnotherCurrencyStillBlocksRoyalty() {
        when(invoices.findConfirmedInRange(List.of(2, 1), InvoiceStatus.CONFIRMED, FROM, TO))
                .thenReturn(List.of(receipt("USD", "0"), receipt("VND", "200")));
        assertReview(calculator.computeForPartner(1, FROM, TO));
    }

    @Test
    void mixedNetZeroHistoryCannotBypassRootGuard() {
        when(invoices.findConfirmedInRange(anyList(), any(), eq(FROM), eq(TO))).thenReturn(List.of(
                receipt("USD", "100"), receipt("USD", "-100"), receipt("VND", "0")));
        assertReview(calculator.computeAll(FROM, TO));
    }

    @Test
    void counterKeyHasUnknownCurrencyEvenWithPriceSnapshotAndOtherKeysStayExcluded() {
        var key = key(MoovPassSource.STANDALONE_PURCHASE, null);
        when(keys.findForRevenueByPartnerIds(List.of(2, 1), FROM, TO)).thenReturn(List.of(
                key, key(MoovPassSource.BUNDLED_REGISTRATION, null), key(MoovPassSource.STANDALONE_PURCHASE, 9)));
        var result = calculator.computeForPartner(1, FROM, TO);
        assertThat(result).singleElement().satisfies(a -> {
            assertThat(a.currency()).isNull();
            assertThat(a.base()).isEqualByComparingTo("70");
            assertThat(a.fee()).isEqualByComparingTo("3.5");
            assertThat(a.isKey()).isTrue();
            assertThat(a.reviewRequired()).isTrue();
        });
        assertReview(calculator.computeAll(FROM, TO));
    }

    @Test
    void freeCounterKeyWithoutCurrencyDoesNotBlockRoyalty() {
        when(keys.findForRevenueByPartnerIds(List.of(2, 1), FROM, TO)).thenReturn(List.of(
                freeKey(null), freeKey("USD")));
        invoice("VND", "200");
        assertThat(calculator.computeAll(FROM, TO)).hasSize(3);
        assertThat(PlatformFeeCalculator.currencyOf(calculator.computeForPartner(1, FROM, TO))).isEqualTo("VND");
    }

    @Test
    void paidKeyWithoutCurrencyStillBlocksEvenNextToFreeKey() {
        when(keys.findForRevenueByPartnerIds(List.of(2, 1), FROM, TO)).thenReturn(List.of(
                freeKey(null), key(MoovPassSource.STANDALONE_PURCHASE, null)));
        assertReview(calculator.computeAll(FROM, TO));
    }

    @Test
    void reviewFlagNamesTheComplexThatNeedsReconciling() {
        invoice(null, "10");
        assertThat(calculator.computeAll(FROM, TO)).isNotEmpty().allSatisfy(a -> {
            assertThat(a.complexId()).isEqualTo(1);
            assertThat(a.reviewRequired()).isTrue();
        });
    }

    @Test
    void differentRootsCanRetainDifferentKnownCurrencies() {
        var second = Partner.builder().id(3).type(PartnerType.COMPLEX).country("VN").build();
        when(partners.findAll()).thenReturn(List.of(root, branch(), second));
        invoice("USD", "100");
        when(invoices.findConfirmedInRange(List.of(3), InvoiceStatus.CONFIRMED, FROM, TO))
                .thenReturn(List.of(receipt("VND", "200")));
        assertThat(calculator.computeAll(FROM, TO)).extracting(PlatformFeeCalculator.FeeAccrual::currency)
                .containsExactly("USD", "VND");
    }

    @Test
    void emptyAccrualsHaveNoCurrencyOrMoney() {
        assertThat(calculator.computeAll(FROM, TO)).isEmpty();
        assertThat(PlatformFeeCalculator.currencyOf(List.of())).isNull();
    }

    private void invoice(String currency, String amount) {
        when(invoices.findConfirmedInRange(List.of(2, 1), InvoiceStatus.CONFIRMED, FROM, TO))
                .thenReturn(List.of(receipt(currency, amount)));
    }

    private Invoice receipt(String currency, String amount) {
        return Invoice.builder().confirmedAt(AT).amount(new BigDecimal(amount)).currencyCode(currency).build();
    }

    private Partner branch() {
        return Partner.builder().id(2).parentId(1).type(PartnerType.PARTNER).build();
    }

    private MoovPassKey key(MoovPassSource source, Integer guestId) {
        return MoovPassKey.builder().partnerId(2).source(source).guestOrderId(guestId)
                .issuePrice(new BigDecimal("70")).generatedAt(AT).build();
    }

    private MoovPassKey freeKey(String currency) {
        return MoovPassKey.builder().partnerId(2).source(MoovPassSource.STANDALONE_PURCHASE)
                .issuePrice(BigDecimal.ZERO).issueCurrencyCode(currency).generatedAt(AT).build();
    }

    private void assertReview(List<PlatformFeeCalculator.FeeAccrual> accruals) {
        assertThat(accruals).isNotEmpty().allSatisfy(a -> {
            assertThat(a.reviewRequired()).isTrue();
            assertThat(a.currency()).isNull();
        });
    }
}
