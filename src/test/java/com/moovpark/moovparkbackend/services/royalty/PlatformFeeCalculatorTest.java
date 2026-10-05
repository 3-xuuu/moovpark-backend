package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassSource;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PlatformFeeRuleRepository;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator.FeeAccrual;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Khoá luật L1: giao dịch nào có Invoice thì phí nền tảng CHỈ đếm qua Invoice.
 *
 * <p>Mỗi test dựng đúng dữ liệu mà luồng thật để lại trong DB — ví dụ duyệt
 * đăng ký sự kiện để lại cả {@code EventRegistration} lẫn Invoice, xác nhận vé
 * website để lại cả key lẫn Invoice — rồi kiểm tra tổng doanh thu chịu phí
 * bằng đúng số tiền khách trả, không gấp đôi.</p>
 */
class PlatformFeeCalculatorTest {

    private com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository ledgerRepository;
    private static final int ROOT_ID = 1;
    private static final int BRANCH_ID = 2;
    private static final LocalDateTime FROM = LocalDateTime.of(2026, 9, 1, 0, 0);
    private static final LocalDateTime TO = LocalDateTime.of(2026, 9, 30, 23, 59);
    private static final LocalDateTime AT = LocalDateTime.of(2026, 9, 15, 10, 0);

    private PartnerRepository partnerRepository;
    private MoovPassKeyRepository keyRepository;
    private CenterKeyConfigRepository keyConfigRepository;
    private InvoiceRepository invoiceRepository;
    private PlatformFeeCalculator calculator;

    @BeforeEach
    void setUp() {
        partnerRepository = mock(PartnerRepository.class);
        keyRepository = mock(MoovPassKeyRepository.class);
        keyConfigRepository = mock(CenterKeyConfigRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        PlatformFeeRuleRepository feeRuleRepository = mock(PlatformFeeRuleRepository.class);
        ledgerRepository = mock(com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository.class);
        calculator = new PlatformFeeCalculator(partnerRepository, keyRepository, keyConfigRepository,
                invoiceRepository, ledgerRepository, feeRuleRepository);

        Partner complex = Partner.builder().type(PartnerType.COMPLEX).country("VN").name("Park").build();
        complex.setId(ROOT_ID);
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(complex));
        when(partnerRepository.findIdsByParentId(ROOT_ID)).thenReturn(List.of(BRANCH_ID));
        // Có config giá thật: key nào lọt bộ lọc sẽ ra số tiền > 0 và làm test đỏ.
        CenterKeyConfig cfg = new CenterKeyConfig();
        cfg.setCenterId(ROOT_ID);
        cfg.setPassType(3);
        cfg.setPricePerSession(new BigDecimal("50000"));
        when(keyConfigRepository.findByEffectiveToIsNull()).thenReturn(List.of(cfg));
        when(feeRuleRepository.findActiveOverride(any(), any())).thenReturn(Optional.empty());
        when(feeRuleRepository.findActiveDefault(any())).thenReturn(Optional.empty());
        stubInvoices();
        stubKeys();
    }

    /** Q6 (ví điểm W3): royalty tính lúc tiêu điểm, huỷ đơn tự đảo phí. */
    @Test
    void pointRedemptions_areChargedWhenSpent_andVoidsReverseTheFee() {
        var spend = com.moovpark.moovparkbackend.models.RevenueLedger.builder()
                .occurredAt(AT).grossAmount(new BigDecimal("100000")).build();
        var voided = com.moovpark.moovparkbackend.models.RevenueLedger.builder()
                .occurredAt(AT).grossAmount(new BigDecimal("-40000")).build();
        when(ledgerRepository.findByComplexIdAndSourceTypeInAndOccurredAtBetween(eq(ROOT_ID), any(), eq(FROM), eq(TO)))
                .thenReturn(List.of(spend, voided));

        assertThat(totalBase()).isEqualByComparingTo("60000");
    }

    @Test
    void eventRegistration_isChargedOnceThroughItsInvoice() {
        stubInvoices(invoice(BRANCH_ID, "300000").eventRegistrationId(10).build());

        assertThat(totalBase()).isEqualByComparingTo("300000");
    }

    @Test
    void websiteTicket_isChargedThroughInvoice_notAgainThroughItsKeys() {
        stubInvoices(invoice(ROOT_ID, "200000").guestOrderId(20).build());
        stubKeys(key(ROOT_ID, MoovPassSource.STANDALONE_PURCHASE, null, 20),
                key(ROOT_ID, MoovPassSource.STANDALONE_PURCHASE, null, 20));

        assertThat(totalBase()).isEqualByComparingTo("200000");
    }

    @Test
    void bundledPass_isAlreadyInTuitionInvoice() {
        stubInvoices(invoice(ROOT_ID, "1500000").registrationRequestId(30).build());
        stubKeys(key(ROOT_ID, MoovPassSource.BUNDLED_REGISTRATION, BigDecimal.ZERO, null));

        assertThat(totalBase()).isEqualByComparingTo("1500000");
    }

    @Test
    void topUp_isChargedThroughInvoice_andDoesNotInflateTheOriginalKey() {
        // Key bán 10 buổi giá 500k, sau đó nạp thêm 10 buổi (totalSessions = 20) giá 450k.
        MoovPassKey topped = key(ROOT_ID, MoovPassSource.STANDALONE_PURCHASE, new BigDecimal("500000"), null);
        topped.setTotalSessions(20);
        stubInvoices(invoice(ROOT_ID, "450000").moovPassKeyId(40).build());
        stubKeys(topped);

        assertThat(totalBase()).isEqualByComparingTo("950000");
    }

    @Test
    void counterSale_withoutInvoice_isCharged_includingBranchIssuedKeys() {
        stubKeys(key(ROOT_ID, MoovPassSource.STANDALONE_PURCHASE, new BigDecimal("100000"), null),
                key(BRANCH_ID, MoovPassSource.STANDALONE_PURCHASE, new BigDecimal("80000"), null));

        List<FeeAccrual> accruals = calculator.computeForPartner(ROOT_ID, FROM, TO);

        assertThat(sum(accruals)).isEqualByComparingTo("180000");
        assertThat(accruals).allMatch(FeeAccrual::isKey);
    }

    @Test
    void legacyCounterKey_withoutPriceSnapshot_fallsBackToConfig() {
        MoovPassKey legacy = key(ROOT_ID, MoovPassSource.STANDALONE_PURCHASE, null, null);
        stubKeys(legacy);

        assertThat(totalBase()).isEqualByComparingTo("500000");
    }

    // ─────────────────── helpers ───────────────────

    private BigDecimal totalBase() {
        return sum(calculator.computeForPartner(ROOT_ID, FROM, TO));
    }

    private static BigDecimal sum(List<FeeAccrual> accruals) {
        return accruals.stream().map(FeeAccrual::base).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void stubInvoices(Invoice... invoices) {
        when(invoiceRepository.findConfirmedInRange(eq(List.of(BRANCH_ID, ROOT_ID)),
                eq(InvoiceStatus.CONFIRMED), eq(FROM), eq(TO))).thenReturn(List.of(invoices));
    }

    private void stubKeys(MoovPassKey... keys) {
        when(keyRepository.findForRevenueByPartnerIds(List.of(BRANCH_ID, ROOT_ID), FROM, TO))
                .thenReturn(List.of(keys));
    }

    private static Invoice.InvoiceBuilder invoice(int partnerId, String amount) {
        return Invoice.builder()
                .partnerId(partnerId)
                .amount(new BigDecimal(amount))
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(AT);
    }

    private static MoovPassKey key(int partnerId, MoovPassSource source, BigDecimal issuePrice, Integer guestOrderId) {
        MoovPassKey k = new MoovPassKey();
        k.setPartnerId(partnerId);
        k.setSource(source);
        k.setIssuePrice(issuePrice);
        k.setGuestOrderId(guestOrderId);
        k.setPassType(3);
        k.setTotalSessions(10);
        k.setGeneratedAt(AT);
        return k;
    }
}
