package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.InvoiceEvent;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceEventRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-E-03: cancel stores a reason, VAT reissue links the replaced number, the invoice can be emailed, all with an audit row. */
class InvoiceLifecycleServiceTest {
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final InvoiceEventRepository events = mock(InvoiceEventRepository.class);
    private final InvoicePdfService pdf = mock(InvoicePdfService.class);
    private final EmailService email = mock(EmailService.class);
    private final InvoiceLifecycleService service = new InvoiceLifecycleService(invoices, events, pdf, email);

    @BeforeEach void saves() {
        when(invoices.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));
    }

    private Invoice invoice(InvoiceStatus status) {
        return Invoice.builder().id(5).partnerId(1).amount(new BigDecimal("100")).status(status).build();
    }

    private InvoiceEvent event() {
        var captor = ArgumentCaptor.forClass(InvoiceEvent.class);
        verify(events).save(captor.capture());
        return captor.getValue();
    }

    @Test void cancelStoresReasonActorAndEvent() {
        var cancelled = service.cancel(invoice(InvoiceStatus.PENDING), "  wrong student  ", 9);

        assertThat(cancelled.getStatus()).isEqualTo(InvoiceStatus.CANCELLED);
        assertThat(cancelled.getCancelReason()).isEqualTo("wrong student");
        assertThat(cancelled.getCancelledBy()).isEqualTo(9);
        assertThat(cancelled.getCancelledAt()).isNotNull();
        assertThat(event().getAction()).isEqualTo("CANCEL");
        assertThat(event().getBeforeState()).isEqualTo("PENDING");
        assertThat(event().getAfterState()).isEqualTo("CANCELLED");
    }

    @Test void cancelWithoutReasonIsRejected() {
        assertThatThrownBy(() -> service.cancel(invoice(InvoiceStatus.PENDING), " ", 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("INVOICE_REASON_REQUIRED"));
        verify(invoices, never()).save(any());
    }

    @Test void confirmedAndCancelledInvoicesCannotBeCancelled() {
        for (var status : new InvoiceStatus[]{InvoiceStatus.CONFIRMED, InvoiceStatus.CANCELLED}) {
            assertThatThrownBy(() -> service.cancel(invoice(status), "why", 9))
                    .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("INVOICE_NOT_CANCELLABLE"));
        }
    }

    @Test void reissueKeepsTheReplacedNumberAndNeedsAReason() {
        var inv = invoice(InvoiceStatus.CONFIRMED);
        inv.setInvoiceRequested(true); inv.setEinvoiceStatus("ISSUED"); inv.setEinvoiceNumber("AA-001");

        var reissued = service.reissueVat(inv, "wrong tax code", 9);

        assertThat(reissued.getEinvoiceStatus()).isEqualTo("PENDING");
        assertThat(reissued.getEinvoiceNumber()).isNull();
        assertThat(reissued.getEinvoiceReplacesNumber()).isEqualTo("AA-001");
        assertThat(event().getAction()).isEqualTo("VAT_REISSUE");
        assertThat(event().getReason()).isEqualTo("wrong tax code");
        assertThat(event().getBeforeState()).contains("ISSUED").contains("AA-001");
    }

    @Test void reissueNeedsAnIssuedInvoiceAndAReason() {
        var pending = invoice(InvoiceStatus.CONFIRMED);
        pending.setInvoiceRequested(true); pending.setEinvoiceStatus("PENDING");
        assertThatThrownBy(() -> service.reissueVat(pending, "why", 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("EINVOICE_NOT_ISSUED"));
        var issued = invoice(InvoiceStatus.CONFIRMED);
        issued.setInvoiceRequested(true); issued.setEinvoiceStatus("ISSUED"); issued.setEinvoiceNumber("AA-001");
        assertThatThrownBy(() -> service.reissueVat(issued, "", 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("INVOICE_REASON_REQUIRED"));
    }

    @Test void approveAfterReissueMustUseANewNumber() {
        var inv = invoice(InvoiceStatus.CONFIRMED);
        inv.setInvoiceRequested(true); inv.setEinvoiceStatus("PENDING"); inv.setEinvoiceReplacesNumber("AA-001");

        assertThatThrownBy(() -> service.approveVat(inv, "aa-001", 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("EINVOICE_NUMBER_REUSED"));

        var approved = service.approveVat(inv, " AA-002 ", 9);
        assertThat(approved.getEinvoiceStatus()).isEqualTo("ISSUED");
        assertThat(approved.getEinvoiceNumber()).isEqualTo("AA-002");
        assertThat(approved.getEinvoiceReplacesNumber()).isEqualTo("AA-001");
        assertThat(event().getAction()).isEqualTo("VAT_APPROVE");
    }

    @Test void emailGoesToTheVatAddressElseTheParentWithThePdfAttached() {
        var inv = invoice(InvoiceStatus.CONFIRMED);
        inv.setInvoiceRequested(true); inv.setInvoiceEmail("accounting@school.test");
        when(pdf.render(inv)).thenReturn(new byte[]{1, 2});

        assertThat(service.sendEmail(inv, 9)).isEqualTo("accounting@school.test");

        verify(email).sendEmailWithPdfAttachment(eq("accounting@school.test"), any(), any(), eq("invoice-5.pdf"), eq(new byte[]{1, 2}));
        assertThat(event().getAction()).isEqualTo("EMAIL_SENT");
        assertThat(event().getAfterState()).isEqualTo("accounting@school.test");
    }

    @Test void emailFallsBackToTheRegistrationParent() {
        var inv = invoice(InvoiceStatus.CONFIRMED);
        var parent = new Parent(); parent.setEmail("parent@home.test");
        var registration = new RegistrationRequest(); registration.setParent(parent);
        inv.setRegistrationRequest(registration);
        when(pdf.render(inv)).thenReturn(new byte[]{3});

        assertThat(service.sendEmail(inv, 9)).isEqualTo("parent@home.test");
    }

    @Test void emailNeedsARecipientAndAPaidInvoice() {
        assertThatThrownBy(() -> service.sendEmail(invoice(InvoiceStatus.CONFIRMED), 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("INVOICE_RECIPIENT_MISSING"));
        var cancelled = invoice(InvoiceStatus.CANCELLED); cancelled.setInvoiceEmail("a@b.test");
        assertThatThrownBy(() -> service.sendEmail(cancelled, 9))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo("INVOICE_NOT_SENDABLE"));
        verify(email, never()).sendEmailWithPdfAttachment(any(), any(), any(), any(), any());
    }
}
