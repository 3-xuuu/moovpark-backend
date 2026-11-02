package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * L3: vé website và đăng ký sự kiện phải vào sổ doanh thu, ghi cho đúng NGƯỜI BÁN,
 * và huỷ đăng ký sự kiện phải đảo dòng — để ledger luôn khớp invoice CONFIRMED.
 */
class RevenueLedgerServiceImplTest {

    private static final int ROOT_ID = 1;
    private static final int BRANCH_ID = 2;
    private static final LocalDateTime CONFIRMED_AT = LocalDateTime.of(2026, 9, 20, 9, 30);

    private RevenueLedgerRepository ledgerRepository;
    private PartnerRepository partnerRepository;
    private RevenueLedgerServiceImpl service;
    /** P3: test đổi % hoa hồng của chi nhánh này rồi kiểm dòng sổ ghi ra. */
    private Partner branch;

    @BeforeEach
    void setUp() {
        ledgerRepository = mock(RevenueLedgerRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        service = new RevenueLedgerServiceImpl(mock(RoyaltyService.class), ledgerRepository, mock(com.moovpark.moovparkbackend.repositories.SessionLedgerRepository.class), partnerRepository, mock(com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository.class));

        Partner root = Partner.builder().type(PartnerType.COMPLEX).build();
        root.setId(ROOT_ID);
        branch = Partner.builder().type(PartnerType.PARTNER).parentId(ROOT_ID).build();
        branch.setId(BRANCH_ID);
        when(partnerRepository.findById(ROOT_ID)).thenReturn(Optional.of(root));
        when(partnerRepository.findById(BRANCH_ID)).thenReturn(Optional.of(branch));
    }

    @Test
    void guestOrder_isCreditedToRoot_atInvoiceConfirmationTime() {
        service.recordGuestOrderRevenue(invoice(ROOT_ID, "200000").guestOrderId(20).build());

        RevenueLedger entry = savedEntry();
        assertThat(entry.getSourceType()).isEqualTo(RevenueSourceType.GUEST_ORDER);
        assertThat(entry.getSourceRefId()).isEqualTo(20);
        assertThat(entry.getComplexId()).isEqualTo(ROOT_ID);
        assertThat(entry.getZoneId()).isNull();
        assertThat(entry.getComplexNet()).isEqualByComparingTo("200000");
        assertThat(entry.getZoneNet()).isEqualByComparingTo("0");
        assertThat(entry.getOccurredAt()).isEqualTo(CONFIRMED_AT);
    }

    @Test
    void branchEvent_isCreditedToTheBranch_andRemembersWhoHoldsTheMoney() {
        // Chi nhánh bán, nhưng khách chuyển vào STK root (L5): người bán ≠ người giữ.
        service.recordEventTicketRevenue(invoice(BRANCH_ID, "300000").eventRegistrationId(30)
                .custodianNodeId(ROOT_ID).build());

        RevenueLedger entry = savedEntry();
        assertThat(entry.getSourceType()).isEqualTo(RevenueSourceType.EVENT_TICKET);
        assertThat(entry.getComplexId()).isEqualTo(ROOT_ID);
        assertThat(entry.getZoneId()).isEqualTo(BRANCH_ID);
        assertThat(entry.getZoneNet()).isEqualByComparingTo("300000");
        assertThat(entry.getComplexNet()).isEqualByComparingTo("0");
        assertThat(entry.getCustodianNodeId()).isEqualTo(ROOT_ID);
    }

    @Test
    void freeEvent_writesNothing() {
        service.recordEventTicketRevenue(invoice(BRANCH_ID, "0").eventRegistrationId(31).build());

        verify(ledgerRepository, never()).save(any());
    }

    @Test
    void creditPointTopupRecordsRevenueWithoutNewCash() {
        var credit = PointTopup.builder().rootPartnerId(ROOT_ID).channel(PointTopupChannel.CREDIT)
                .amount(new BigDecimal("100.00")).currencyCode("USD").build();
        credit.setId(41);
        service.recordPointTopup(credit);

        var entry = savedEntry();
        assertThat(entry.getGrossAmount()).isEqualByComparingTo("100.00");
        assertThat(entry.getCashMovementAmount()).isEqualByComparingTo("0");
    }

    @Test
    void paidPointTopupRecordsCashEqualToGross() {
        var cash = PointTopup.builder().rootPartnerId(ROOT_ID).channel(PointTopupChannel.COUNTER)
                .amount(new BigDecimal("100.00")).currencyCode("USD").build();
        cash.setId(42);
        service.recordPointTopup(cash);

        assertThat(savedEntry().getCashMovementAmount()).isEqualByComparingTo("100.00");
    }

    @Test
    void replayedConfirmation_writesNothing() {
        when(ledgerRepository.existsBySourceTypeAndSourceRefId(RevenueSourceType.GUEST_ORDER, 20)).thenReturn(true);

        service.recordGuestOrderRevenue(invoice(ROOT_ID, "200000").guestOrderId(20).build());

        verify(ledgerRepository, never()).save(any());
    }

    @Test
    void cancelledEvent_writesNegatedCopyOfTheOriginal() {
        RevenueLedger original = RevenueLedger.builder()
                .id(99).complexId(ROOT_ID).zoneId(BRANCH_ID)
                .sourceType(RevenueSourceType.EVENT_TICKET).sourceRefId(30)
                .grossAmount(new BigDecimal("300000")).commissionRate(BigDecimal.ZERO)
                .zoneNet(new BigDecimal("300000")).complexNet(BigDecimal.ZERO)
                .custodianNodeId(ROOT_ID)
                .build();
        when(ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.EVENT_TICKET, 30))
                .thenReturn(List.of(original));

        service.recordEventTicketReversal(30, "cancelled");

        RevenueLedger reversal = savedEntry();
        assertThat(reversal.getSourceType()).isEqualTo(RevenueSourceType.EVENT_TICKET_REVERSAL);
        assertThat(reversal.getSourceRefId()).isEqualTo(30);
        assertThat(reversal.getZoneId()).isEqualTo(BRANCH_ID);
        assertThat(reversal.getGrossAmount()).isEqualByComparingTo("-300000");
        assertThat(reversal.getZoneNet()).isEqualByComparingTo("-300000");
        assertThat(reversal.getCustodianNodeId()).isEqualTo(ROOT_ID);
    }

    @Test
    void custodyRow_splitsBranchSalesByWhoHoldsTheMoney() {
        var row = RevenueLedgerServiceImpl.toCustodyRow(BRANCH_ID, "Zone A", ROOT_ID, List.of(
                new Object[]{BRANCH_ID, new BigDecimal("100")},
                new Object[]{ROOT_ID, new BigDecimal("300")},
                new Object[]{null, new BigDecimal("50")},   // dữ liệu trước V7
                new Object[]{7, new BigDecimal("20")}));    // node lạ — vẫn phải cộng đủ

        assertThat(row.heldByBranch()).isEqualByComparingTo("100");
        assertThat(row.heldByRoot()).isEqualByComparingTo("300");
        assertThat(row.unknown()).isEqualByComparingTo("70");
        assertThat(row.collected()).isEqualByComparingTo("470");
    }

    @Test
    void rootCustodyIgnoresUnclassifiedSelfOperatedZone() {
        branch.setOperatedBy(OperatedBy.THIRD_PARTY);
        var root = Partner.builder().type(PartnerType.COMPLEX).build();
        root.setId(ROOT_ID);
        var selfOperated = Partner.builder().type(PartnerType.PARTNER).parentId(ROOT_ID)
                .operatedBy(OperatedBy.ROOT).name("Root zone").build();
        selfOperated.setId(3);
        when(ledgerRepository.custodyByBranchComplex(any(), any(), any(), any())).thenReturn(List.of(
                new Object[]{BRANCH_ID, ROOT_ID, new BigDecimal("25"), 0L},
                new Object[]{3, ROOT_ID, BigDecimal.ZERO, 1L}));
        when(partnerRepository.findAllById(any())).thenReturn(List.of(branch, selfOperated));

        var rows = (List<?>) ReflectionTestUtils.invokeMethod(service, "buildComplexCustody",
                root, CONFIRMED_AT, CONFIRMED_AT);

        assertThat(rows).hasSize(1);
    }

    @Test
    void cancelledFreeEvent_hasNoOriginal_writesNothing() {
        when(ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.EVENT_TICKET, 31))
                .thenReturn(List.of());

        service.recordEventTicketReversal(31, "cancelled");

        verify(ledgerRepository, never()).save(any());
    }

    // ──────────────────── P3 (§10): hoa hồng root ↔ chi nhánh ────────────────────

    @Test
    void branchSale_withCommission_splitsGrossIntoBranchShareAndRootShare() {
        branch.setCommissionPercent(new BigDecimal("7.50"));

        service.recordEventTicketRevenue(invoice(BRANCH_ID, "300000").eventRegistrationId(30).build());

        RevenueLedger entry = savedEntry();
        // 300.000 x 7,5% = 22.500 về root; phần còn lại của chi nhánh.
        assertThat(entry.getCommissionRate()).isEqualByComparingTo("0.0750");
        assertThat(entry.getComplexNet()).isEqualByComparingTo("22500");
        assertThat(entry.getZoneNet()).isEqualByComparingTo("277500");
        // Không đồng nào bốc hơi giữa 2 cột.
        assertThat(entry.getComplexNet().add(entry.getZoneNet())).isEqualByComparingTo(entry.getGrossAmount());
    }

    @Test
    void rootSale_neverPaysCommission_evenIfTheRootRowHasAPercent() {
        // Tỷ lệ chỉ có nghĩa ở chi nhánh; đặt bừa ở root không được biến thành khoản thu.
        service.recordGuestOrderRevenue(invoice(ROOT_ID, "200000").guestOrderId(21).build());

        RevenueLedger entry = savedEntry();
        assertThat(entry.getCommissionRate()).isEqualByComparingTo("0");
        assertThat(entry.getComplexNet()).isEqualByComparingTo("200000");
        assertThat(entry.getZoneNet()).isEqualByComparingTo("0");
    }

    @Test
    void branchSale_withoutCommission_keepsEverything() {
        service.recordEventTicketRevenue(invoice(BRANCH_ID, "300000").eventRegistrationId(32).build());

        RevenueLedger entry = savedEntry();
        assertThat(entry.getCommissionRate()).isEqualByComparingTo("0");
        assertThat(entry.getZoneNet()).isEqualByComparingTo("300000");
        assertThat(entry.getComplexNet()).isEqualByComparingTo("0");
    }

    @Test
    void branchIssuedPass_nowCreditsTheBranch_notTheWholeAmountToRoot() {
        // Đổi so với trước P3: MoovPass bán lẻ do chi nhánh phát hành từng ghi 100% về
        // complex_net (chi nhánh không ăn gì) — lệch với §2.2 "người bán = node phát hành".
        branch.setCommissionPercent(new BigDecimal("10.00"));
        var pass = MoovPassKey.builder().partnerId(BRANCH_ID).issuePrice(new BigDecimal("500000")).build();
        pass.setId(77);

        service.recordMoovPassStandaloneRevenue(pass);

        RevenueLedger entry = savedEntry();
        assertThat(entry.getZoneId()).isEqualTo(BRANCH_ID);
        assertThat(entry.getComplexNet()).isEqualByComparingTo("50000");
        assertThat(entry.getZoneNet()).isEqualByComparingTo("450000");
        // Người giữ tiền vẫn là node phát hành (L5) — bán tại quầy, không qua invoice.
        assertThat(entry.getCustodianNodeId()).isEqualTo(BRANCH_ID);
    }

    @Test
    void reversal_copiesTheSnapshottedRate_soCancellingAlsoCancelsTheCommission() {
        RevenueLedger original = RevenueLedger.builder()
                .id(101).complexId(ROOT_ID).zoneId(BRANCH_ID)
                .sourceType(RevenueSourceType.EVENT_TICKET).sourceRefId(33)
                .grossAmount(new BigDecimal("300000")).commissionRate(new BigDecimal("0.0750"))
                .zoneNet(new BigDecimal("277500")).complexNet(new BigDecimal("22500"))
                .custodianNodeId(ROOT_ID)
                .build();
        when(ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.EVENT_TICKET, 33))
                .thenReturn(List.of(original));
        // Root đã đổi tỷ lệ sau đó — dòng đảo vẫn phải theo tỷ lệ CŨ của dòng gốc.
        branch.setCommissionPercent(new BigDecimal("20.00"));

        service.recordEventTicketReversal(33, "cancelled");

        RevenueLedger reversal = savedEntry();
        assertThat(reversal.getCommissionRate()).isEqualByComparingTo("0.0750");
        assertThat(reversal.getComplexNet()).isEqualByComparingTo("-22500");
        assertThat(reversal.getZoneNet()).isEqualByComparingTo("-277500");
    }

    @Test
    void mixedCurrencyGroupsKeepEachCurrencyAndNullEvidenceSeparate() {
        when(ledgerRepository.currencyTotalsComplex(ROOT_ID,
                LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 23, 59, 59, 999_999_999)))
                .thenReturn(List.of(
                        new Object[]{"USD", new BigDecimal("60"), new BigDecimal("60"), 1L},
                        new Object[]{null, new BigDecimal("-5"), new BigDecimal("-5"), 1L},
                        new Object[]{"vnd", new BigDecimal("7"), new BigDecimal("7"), 1L}));

        var result = service.getCurrencyGroupsForPartner(ROOT_ID,
                java.time.LocalDate.of(2026, 9, 1), java.time.LocalDate.of(2026, 9, 30));

        assertThat(result.scope()).isEqualTo("COMPLEX");
        assertThat(result.groups()).hasSize(3);
        assertThat(result.groups().get(0).currencyCode()).isEqualTo("USD");
        assertThat(result.groups().get(0).reviewRequired()).isFalse();
        assertThat(result.groups().get(1).currencyCode()).isNull();
        assertThat(result.groups().get(1).reviewRequired()).isTrue();
        assertThat(result.groups().get(1).grossTotal()).isEqualByComparingTo("-5");
        assertThat(result.groups().get(2).currencyCode()).isEqualTo("vnd");
        assertThat(result.groups().get(2).reviewRequired()).isTrue();
    }

    @Test
    void zoneCurrencyGroupsUseZoneNetAndDoNotConvert() {
        when(ledgerRepository.currencyTotalsZone(BRANCH_ID,
                LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 23, 59, 59, 999_999_999)))
                .thenReturn(List.<Object[]>of(new Object[]{"VND", new BigDecimal("300000"), new BigDecimal("277500"), 2L}));

        var result = service.getCurrencyGroupsForPartner(BRANCH_ID,
                java.time.LocalDate.of(2026, 9, 1), java.time.LocalDate.of(2026, 9, 30));

        assertThat(result.scope()).isEqualTo("ZONE");
        assertThat(result.groups()).singleElement().satisfies(group -> {
            assertThat(group.currencyCode()).isEqualTo("VND");
            assertThat(group.grossTotal()).isEqualByComparingTo("300000");
            assertThat(group.netTotal()).isEqualByComparingTo("277500");
            assertThat(group.entryCount()).isEqualTo(2);
            assertThat(group.reviewRequired()).isFalse();
        });
    }

    private RevenueLedger savedEntry() {
        ArgumentCaptor<RevenueLedger> captor = ArgumentCaptor.forClass(RevenueLedger.class);
        verify(ledgerRepository).save(captor.capture());
        return captor.getValue();
    }

    private static Invoice.InvoiceBuilder invoice(int partnerId, String amount) {
        return Invoice.builder()
                .partnerId(partnerId)
                .amount(new BigDecimal(amount))
                .confirmedAt(CONFIRMED_AT);
    }
}
