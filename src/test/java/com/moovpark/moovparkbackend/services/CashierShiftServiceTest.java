package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.CashierShift;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.CashierShiftRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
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

class CashierShiftServiceTest {

    private final CashierShiftRepository shifts = mock(CashierShiftRepository.class);
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final CashierShiftService service =
            new CashierShiftService(shifts, invoices, mock(PartnerRepository.class));

    private static Invoice cash(int partnerId, String amount, String currency) {
        return Invoice.builder().partnerId(partnerId).amount(new BigDecimal(amount)).currencyCode(currency)
                .paymentMethod(InvoicePaymentMethod.CASH).status(InvoiceStatus.CONFIRMED).confirmedBy(50)
                .confirmedAt(LocalDateTime.now()).build();
    }

    /** TC-E-12: root reception takes cash for a branch order; the money is still in that drawer. */
    @Test
    void expectedCashCountsBranchOrdersTheCashierCollected() {
        CashierShift shift = new CashierShift();
        shift.setId(1L);
        shift.setPartnerId(1);
        shift.setOpenedByUserId(50);
        shift.setOpeningFloat(BigDecimal.ZERO);
        shift.setCurrencyCode("VND");
        shift.setOpenedAt(LocalDateTime.now().minusHours(1));
        when(shifts.findFirstByPartnerIdAndOpenedByUserIdAndStatusOrderByOpenedAtDesc(1, 50, "OPEN"))
                .thenReturn(Optional.of(shift));
        // foreign-currency cash never adds into a VND total
        when(invoices.findByCashier(eq(50), eq(InvoiceStatus.CONFIRMED), eq(InvoicePaymentMethod.CASH), any(), any()))
                .thenReturn(List.of(cash(14, "600000", "VND"), cash(1, "100000", null), cash(14, "20", "USD")));

        assertThat(service.current(1, 50).expectedCash()).isEqualByComparingTo("700000");
    }
}
