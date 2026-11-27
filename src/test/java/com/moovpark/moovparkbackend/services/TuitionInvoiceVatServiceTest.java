package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TuitionInvoiceVatServiceTest {

    private TuitionChargeService charges;
    private TuitionChargeRepository chargeRepository;
    private InvoiceRepository invoices;
    private TuitionInvoiceVatService service;

    private static final TuitionInvoiceVatService.Request REQUEST =
            new TuitionInvoiceVatService.Request("  ACME Ltd ", " 0312345678 ", "12 Le Loi", "ketoan@acme.vn");

    @BeforeEach
    void setUp() {
        charges = mock(TuitionChargeService.class);
        chargeRepository = mock(TuitionChargeRepository.class);
        invoices = mock(InvoiceRepository.class);
        service = new TuitionInvoiceVatService(charges, chargeRepository, invoices);
    }

    @Test
    void requestStoresTrimmedBuyerInfoAndMarksTheInvoicePending() {
        Invoice invoice = Invoice.builder().id(9).einvoiceStatus("NONE").build();
        when(charges.paidInvoiceIdForParent(4, 7)).thenReturn(9);
        when(invoices.findById(9)).thenReturn(Optional.of(invoice));

        var state = service.request(4, 7, REQUEST);

        assertThat(invoice.getInvoiceRequested()).isTrue();
        assertThat(invoice.getCompanyName()).isEqualTo("ACME Ltd");
        assertThat(invoice.getTaxCode()).isEqualTo("0312345678");
        assertThat(invoice.getEinvoiceStatus()).isEqualTo("PENDING");
        assertThat(invoice.getInvoiceRequestedAt()).isNotNull();
        assertThat(state).isEqualTo(new TuitionInvoiceVatService.State(4, true, "PENDING", null));
        verify(invoices).save(invoice);
    }

    @Test
    void requestAfterTheEInvoiceWasIssuedIsRejectedAndChangesNothing() {
        Invoice invoice = Invoice.builder().id(9).einvoiceStatus("ISSUED").companyName("Old Co").build();
        when(charges.paidInvoiceIdForParent(4, 7)).thenReturn(9);
        when(invoices.findById(9)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> service.request(4, 7, REQUEST)).isInstanceOf(BusinessException.class);

        assertThat(invoice.getCompanyName()).isEqualTo("Old Co");
        verify(invoices, never()).save(any());
    }

    @Test
    void statesListEveryPaidChargeWithItsVatProgress() {
        TuitionCharge requested = TuitionCharge.builder().id(1).invoiceId(11).status(TuitionChargeStatus.PAID).build();
        TuitionCharge plain = TuitionCharge.builder().id(2).invoiceId(12).status(TuitionChargeStatus.PAID).build();
        when(chargeRepository.findByParentIdAndStatusOrderByCreatedAtDesc(7, TuitionChargeStatus.PAID))
                .thenReturn(List.of(requested, plain));
        when(invoices.findById(11)).thenReturn(Optional.of(Invoice.builder().id(11).invoiceRequested(true)
                .einvoiceStatus("ISSUED").einvoiceNumber("C26TAA-5").build()));
        when(invoices.findById(12)).thenReturn(Optional.of(Invoice.builder().id(12).einvoiceStatus("NONE").build()));

        assertThat(service.statesForParent(7)).containsExactly(
                new TuitionInvoiceVatService.State(1, true, "ISSUED", "C26TAA-5"),
                new TuitionInvoiceVatService.State(2, false, "NONE", null));
    }
}
