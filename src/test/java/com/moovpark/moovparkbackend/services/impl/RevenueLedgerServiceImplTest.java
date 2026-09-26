package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RevenueLedger;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.RevenueSourceType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.services.royalty.RoyaltyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
    private RevenueLedgerServiceImpl service;

    @BeforeEach
    void setUp() {
        ledgerRepository = mock(RevenueLedgerRepository.class);
        PartnerRepository partnerRepository = mock(PartnerRepository.class);
        service = new RevenueLedgerServiceImpl(mock(RoyaltyService.class), ledgerRepository, partnerRepository);

        Partner root = Partner.builder().type(PartnerType.COMPLEX).build();
        root.setId(ROOT_ID);
        Partner branch = Partner.builder().type(PartnerType.PARTNER).parentId(ROOT_ID).build();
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
    void cancelledFreeEvent_hasNoOriginal_writesNothing() {
        when(ledgerRepository.findBySourceTypeAndSourceRefIdOrderByOccurredAtAsc(RevenueSourceType.EVENT_TICKET, 31))
                .thenReturn(List.of());

        service.recordEventTicketReversal(31, "cancelled");

        verify(ledgerRepository, never()).save(any());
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
