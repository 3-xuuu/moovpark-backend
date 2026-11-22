package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.InvoiceEvent;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceEventRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;

/**
 * Tuition invoice actions that need a reason and an audit trail (TC-E-03). The caller has already checked that the
 * invoice belongs to the caller's tenant; this service owns the state rules and writes one {@link InvoiceEvent} per action.
 */
@Service
@RequiredArgsConstructor
public class InvoiceLifecycleService {
    private final InvoiceRepository invoices;
    private final InvoiceEventRepository events;
    private final InvoicePdfService pdf;
    private final EmailService email;

    @Transactional
    public Invoice cancel(Invoice invoice, String reason, Integer actorUserId) {
        String why = requireReason(reason);
        if (invoice.getStatus() == InvoiceStatus.CONFIRMED || invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BusinessException("INVOICE_NOT_CANCELLABLE",
                    "A confirmed invoice must go through the refund/credit flow; a cancelled one cannot be cancelled again.");
        }
        String before = invoice.getStatus() == null ? null : invoice.getStatus().name();
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelReason(why);
        invoice.setCancelledAt(LocalDateTime.now());
        invoice.setCancelledBy(actorUserId);
        Invoice saved = invoices.save(invoice);
        record(saved, "CANCEL", actorUserId, why, before, InvoiceStatus.CANCELLED.name());
        return saved;
    }

    @Transactional
    public Invoice approveVat(Invoice invoice, String number, Integer actorUserId) {
        if (number == null || number.isBlank()) {
            throw new BusinessException("E-invoice number is required when approving.");
        }
        String newNumber = number.trim();
        if (invoice.getEinvoiceReplacesNumber() != null && invoice.getEinvoiceReplacesNumber().equalsIgnoreCase(newNumber)) {
            throw new BusinessException("EINVOICE_NUMBER_REUSED", "A replacement e-invoice needs a new number, not the replaced one.");
        }
        String before = state(invoice);
        invoice.setEinvoiceStatus("ISSUED");
        invoice.setEinvoiceNumber(newNumber);
        invoice.setEinvoiceIssuedAt(LocalDateTime.now());
        Invoice saved = invoices.save(invoice);
        record(saved, "VAT_APPROVE", actorUserId, null, before, state(saved));
        return saved;
    }

    @Transactional
    public Invoice reissueVat(Invoice invoice, String reason, Integer actorUserId) {
        String why = requireReason(reason);
        if (!"ISSUED".equals(invoice.getEinvoiceStatus())) {
            throw new BusinessException("EINVOICE_NOT_ISSUED", "Only an issued e-invoice can be reissued.");
        }
        String before = state(invoice);
        invoice.setEinvoiceReplacesNumber(invoice.getEinvoiceNumber());
        invoice.setEinvoiceStatus("PENDING");
        invoice.setEinvoiceNumber(null);
        invoice.setEinvoiceIssuedAt(null);
        Invoice saved = invoices.save(invoice);
        record(saved, "VAT_REISSUE", actorUserId, why, before, state(saved) + " replaces " + saved.getEinvoiceReplacesNumber());
        return saved;
    }

    /** Emails the payment receipt PDF to the VAT address, else to the parent of the registration. Returns the address. */
    @Transactional
    public String sendEmail(Invoice invoice, Integer actorUserId) {
        if (invoice.getStatus() != InvoiceStatus.CONFIRMED) {
            throw new BusinessException("INVOICE_NOT_SENDABLE", "Only a confirmed invoice can be emailed.");
        }
        String to = recipient(invoice);
        if (to == null) {
            throw new BusinessException("INVOICE_RECIPIENT_MISSING", "This invoice has no VAT email and no parent email on file.");
        }
        String body = EmailLayout.wrap("Your payment invoice #" + invoice.getId(),
                EmailLayout.p("Your invoice #" + invoice.getId() + " for "
                        + HtmlUtils.htmlEscape(invoice.getAmount() == null ? "" : invoice.getAmount().stripTrailingZeros().toPlainString())
                        + " " + HtmlUtils.htmlEscape(invoice.getCurrencyCode() == null ? "" : invoice.getCurrencyCode())
                        + " is attached as a PDF."));
        email.sendEmailWithPdfAttachment(to, "MoovPark invoice #" + invoice.getId(), body,
                "invoice-" + invoice.getId() + ".pdf", pdf.render(invoice));
        record(invoice, "EMAIL_SENT", actorUserId, null, null, to);
        return to;
    }

    private static String recipient(Invoice invoice) {
        if (invoice.getInvoiceEmail() != null && !invoice.getInvoiceEmail().isBlank()) return invoice.getInvoiceEmail().trim();
        var registration = invoice.getRegistrationRequest();
        var parent = registration == null ? null : registration.getParent();
        return parent == null || parent.getEmail() == null || parent.getEmail().isBlank() ? null : parent.getEmail().trim();
    }

    private static String requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessException("INVOICE_REASON_REQUIRED", "A reason is required.");
        }
        String trimmed = reason.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private static String state(Invoice invoice) {
        return invoice.getEinvoiceStatus() + (invoice.getEinvoiceNumber() == null ? "" : " #" + invoice.getEinvoiceNumber());
    }

    private void record(Invoice invoice, String action, Integer actorUserId, String reason, String before, String after) {
        events.save(InvoiceEvent.builder().invoiceId(invoice.getId()).action(action).actorUserId(actorUserId)
                .reason(reason).beforeState(before).afterState(after).build());
    }
}
