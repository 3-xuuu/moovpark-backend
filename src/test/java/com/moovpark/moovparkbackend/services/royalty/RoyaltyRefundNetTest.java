package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.RoyaltyPeriod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.RoyaltyPeriodStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.royalty.impl.RoyaltyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * TC-M-24: refund/credit become a negative line in the CURRENT royalty period; a closed period is never rewritten and
 * the sum of all period grosses reconciles to invoices + ledger refund lines.
 */
class RoyaltyRefundNetTest {

    private static final int ROOT = 1;
    private static final LocalDateTime OCT = LocalDateTime.of(2026, 10, 1, 0, 0);
    private static final LocalDateTime NOV = LocalDateTime.of(2026, 11, 1, 0, 0);
    private static final LocalDateTime DEC = LocalDateTime.of(2026, 12, 1, 0, 0);

    private final Map<String, RoyaltyPeriod> store = new java.util.HashMap<>();
    private final List<Invoice> invoices = new ArrayList<>();
    private final List<RevenueLedger> ledger = new ArrayList<>();
    private RoyaltyServiceImpl royalty;

    @BeforeEach
    void setup() {
        var partners = mock(PartnerRepository.class);
        var invoiceRepo = mock(InvoiceRepository.class);
        var ledgerRepo = mock(RevenueLedgerRepository.class);
        var periods = mock(RoyaltyPeriodRepository.class);
        var adjustments = mock(RoyaltyAdjustmentRepository.class);
        var rates = mock(PlatformFeeRuleRepository.class);
        Partner complex = Partner.builder().type(PartnerType.COMPLEX).country("VN").name("HQ").build();
        complex.setId(ROOT);
        when(partners.findById(ROOT)).thenReturn(Optional.of(complex));
        when(partners.findIdsByParentId(ROOT)).thenReturn(List.of());
        when(rates.findActiveDefault(any())).thenReturn(Optional.empty()); // fallback 5%
        when(invoiceRepo.findConfirmedInRange(any(), any(), any(), any())).thenAnswer(c -> {
            LocalDateTime from = c.getArgument(2), to = c.getArgument(3);
            return invoices.stream().filter(i -> !i.getConfirmedAt().isBefore(from) && i.getConfirmedAt().isBefore(to)).toList();
        });
        when(ledgerRepo.findByComplexIdAndSourceTypeInAndOccurredAtBetween(any(), any(), any(), any())).thenAnswer(c -> {
            List<RevenueSourceType> types = c.getArgument(1);
            LocalDateTime from = c.getArgument(2), to = c.getArgument(3);
            return ledger.stream().filter(r -> types.contains(r.getSourceType())
                    && !r.getOccurredAt().isBefore(from) && r.getOccurredAt().isBefore(to)).toList();
        });
        AtomicLong ids = new AtomicLong(1);
        when(periods.findByPartnerIdAndPeriod(any(), any())).thenAnswer(c -> Optional.ofNullable(store.get((String) c.getArgument(1))));
        when(periods.save(any())).thenAnswer(c -> {
            RoyaltyPeriod p = c.getArgument(0);
            if (p.getId() == null) p.setId(ids.getAndIncrement());
            store.put(p.getPeriod(), p);
            return p;
        });
        when(periods.findById(any())).thenAnswer(c -> store.values().stream().filter(p -> p.getId().equals(c.getArgument(0))).findFirst());
        when(adjustments.findAllByPeriodIdOrderByCreatedAtDesc(any())).thenReturn(List.of());
        var calculator = new PlatformFeeCalculator(partners, mock(MoovPassKeyRepository.class),
                mock(CenterKeyConfigRepository.class), invoiceRepo, ledgerRepo, rates);
        royalty = new RoyaltyServiceImpl(rates, periods, adjustments, partners, mock(AffiliateService.class), calculator);
    }

    @Test
    @DisplayName("Refund/credit sau khi chốt tháng 10 -> dòng âm vào tháng 11, kỳ 10 đã chốt giữ nguyên, tổng khớp ledger")
    void refundLandsInCurrentPeriodAndClosedPeriodIsUntouched() {
        invoices.add(invoice("1000000", OCT.plusDays(9)));
        ledger.add(ledger(RevenueSourceType.REGISTRATION_FEE, "1000000", OCT.plusDays(9)));

        RoyaltyPeriod oct = royalty.getOrRefreshDraft(ROOT, "2026-10");
        royalty.closePeriod(oct.getId(), 9);
        assertThat(oct.getGrossSnapshot()).isEqualTo(1_000_000L);
        assertThat(oct.getFeeAmount()).isEqualTo(50_000L);

        // November: new paid invoice 400k, then a partial refund 210k and a credit 300k of the October purchase.
        invoices.add(invoice("400000", NOV.plusDays(2)));
        ledger.add(ledger(RevenueSourceType.REGISTRATION_FEE, "400000", NOV.plusDays(2)));
        ledger.add(ledger(RevenueSourceType.ENROLLMENT_REFUND, "-210000", NOV.plusDays(5)));
        ledger.add(ledger(RevenueSourceType.ENROLLMENT_REFUND, "-300000", NOV.plusDays(6)));

        RoyaltyPeriod nov = royalty.getOrRefreshDraft(ROOT, "2026-11");
        assertThat(nov.getRefundCreditTotal()).isEqualTo(-510_000L);
        assertThat(nov.getGrossSnapshot()).isEqualTo(400_000L - 510_000L); // negative net is allowed in the snapshot
        assertThat(nov.getFeeAmount()).isZero();                           // fee base floors at 0, never a negative fee

        // closed October is immutable even if refreshed again
        RoyaltyPeriod octAgain = royalty.getOrRefreshDraft(ROOT, "2026-10");
        assertThat(octAgain.getStatus()).isEqualTo(RoyaltyPeriodStatus.CLOSED);
        assertThat(octAgain.getGrossSnapshot()).isEqualTo(1_000_000L);
        assertThat(octAgain.getFeeAmount()).isEqualTo(50_000L);
        assertThat(octAgain.getRefundCreditTotal()).isZero();

        // Reconciliation: sum of period grosses == revenue ledger net for the same sources.
        long periodsTotal = oct.getGrossSnapshot() + nov.getGrossSnapshot();
        long ledgerNet = ledger.stream().map(RevenueLedger::getGrossAmount).reduce(BigDecimal.ZERO, BigDecimal::add).longValue();
        assertThat(periodsTotal).isEqualTo(ledgerNet).isEqualTo(890_000L);
    }

    @Test
    @DisplayName("Refund phát sinh khi kỳ còn DRAFT giảm gross/phí cùng kỳ; chạy lại không cộng trùng")
    void refundInDraftPeriodReducesFeeAndIsIdempotent() {
        invoices.add(invoice("1000000", NOV.plusDays(1)));
        ledger.add(ledger(RevenueSourceType.REGISTRATION_FEE, "1000000", NOV.plusDays(1)));
        assertThat(royalty.getOrRefreshDraft(ROOT, "2026-11").getFeeAmount()).isEqualTo(50_000L);

        ledger.add(ledger(RevenueSourceType.ENROLLMENT_REFUND, "-200000", NOV.plusDays(3)));
        RoyaltyPeriod first = royalty.getOrRefreshDraft(ROOT, "2026-11");
        long gross = first.getGrossSnapshot();
        RoyaltyPeriod second = royalty.getOrRefreshDraft(ROOT, "2026-11");
        assertThat(gross).isEqualTo(800_000L);
        assertThat(second.getGrossSnapshot()).isEqualTo(800_000L);
        assertThat(second.getFeeAmount()).isEqualTo(40_000L);
        assertThat(second.getRefundCreditTotal()).isEqualTo(-200_000L);
    }

    @Test
    @DisplayName("Refund sau khi kỳ trước đã chốt (chốt giữa tháng) được chuyển sang kỳ hiện tại, không sửa kỳ đã chốt, tổng vẫn khớp ledger")
    void refundAfterPeriodClosedCarriesToNextPeriod() {
        invoices.add(invoice("1000000", OCT.plusDays(2)));
        ledger.add(ledger(RevenueSourceType.REGISTRATION_FEE, "1000000", OCT.plusDays(2)));
        RoyaltyPeriod oct = royalty.getOrRefreshDraft(ROOT, "2026-10");
        royalty.closePeriod(oct.getId(), 9);                    // closed mid-month (closedAt = now)
        oct.setClosedAt(OCT.plusDays(10));
        // refund booked on day 20 of October: after the close, so October cannot take it
        ledger.add(ledger(RevenueSourceType.ENROLLMENT_REFUND, "-250000", OCT.plusDays(20)));
        assertThat(royalty.getOrRefreshDraft(ROOT, "2026-10").getGrossSnapshot()).isEqualTo(1_000_000L);
        // a refund booked BEFORE the close is already part of October's own total and is not carried again
        ledger.add(ledger(RevenueSourceType.ENROLLMENT_REFUND, "-50000", OCT.plusDays(5)));

        RoyaltyPeriod nov = royalty.getOrRefreshDraft(ROOT, "2026-11");
        assertThat(nov.getRefundCreditTotal()).isEqualTo(-250_000L);
        assertThat(nov.getGrossSnapshot()).isEqualTo(-250_000L);
        assertThat(oct.getGrossSnapshot()).isEqualTo(1_000_000L);
    }

    private static Invoice invoice(String amount, LocalDateTime at) {
        return Invoice.builder().partnerId(ROOT).amount(new BigDecimal(amount)).status(InvoiceStatus.CONFIRMED)
                .confirmedAt(at).currencyCode("VND").build();
    }

    private static RevenueLedger ledger(RevenueSourceType type, String gross, LocalDateTime at) {
        return RevenueLedger.builder().complexId(ROOT).sourceType(type).grossAmount(new BigDecimal(gross))
                .currencyCode("VND").occurredAt(at).build();
    }
}
