package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.VatInvoiceRequestResponses.VatInvoiceRequestItem;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.EventRegistration;
import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.repositories.EventRegistrationRepository;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.InvoiceLifecycleService;
import com.moovpark.moovparkbackend.services.PartnerScopeResolver;
import com.moovpark.moovparkbackend.services.VatInvoiceRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VatInvoiceRequestServiceImpl implements VatInvoiceRequestService {

    private static final String GUEST_ORDER = "GUEST_ORDER";
    private static final String EVENT_REGISTRATION = "EVENT_REGISTRATION";
    /** Hoá đơn học phí do phụ huynh xin VAT sau khi trả (UAT 6.4.2). */
    private static final String INVOICE = "INVOICE";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final GuestOrderRepository guestOrderRepository;
    private final EventRegistrationRepository eventRegistrationRepository;
    private final PartnerScopeResolver partnerScopeResolver;
    private final InvoiceRepository invoiceRepository;
    private final StudentRepository studentRepository;
    private final InvoiceLifecycleService invoiceLifecycle;

    @Override
    @Transactional(readOnly = true)
    public List<VatInvoiceRequestItem> list(Integer partnerId) {
        List<Integer> scope = partnerScopeResolver.resolve(partnerId);

        List<VatInvoiceRequestItem> items = new ArrayList<>();

        for (GuestOrder o : guestOrderRepository
                .findAllByPartnerIdInAndInvoiceRequestedTrueOrderByCreatedAtDesc(scope)) {
            items.add(VatInvoiceRequestItem.builder()
                    .sourceType(GUEST_ORDER)
                    .sourceId(o.getId())
                    .reference(o.getOrderCode())
                    .customerName(o.getGuestName())
                    .customerPhone(o.getGuestPhone())
                    .customerEmail(o.getGuestEmail())
                    .amount(o.getTotalAmount())
                    .currencyCode(o.getCurrencyCode())
                    .companyName(o.getCompanyName())
                    .taxCode(o.getTaxCode())
                    .invoiceAddress(o.getInvoiceAddress())
                    .invoiceEmail(o.getInvoiceEmail())
                    .createdAt(fmt(o.getCreatedAt()))
                    .invoiceIssued(Boolean.TRUE.equals(o.getInvoiceIssued()))
                    .invoiceIssuedAt(fmt(o.getInvoiceIssuedAt()))
                    .build());
        }

        for (EventRegistration r : eventRegistrationRepository
                .findByPartnerIdInAndInvoiceRequestedTrueOrderByCreatedAtDesc(scope)) {
            items.add(VatInvoiceRequestItem.builder()
                    .sourceType(EVENT_REGISTRATION)
                    .sourceId(r.getId())
                    .reference(r.getTicketCode() != null ? r.getTicketCode() : "EVT-REG-" + r.getId())
                    .customerName(r.getCustomerName())
                    .customerPhone(r.getCustomerPhone())
                    .customerEmail(r.getCustomerEmail())
                    .amount(r.getAmount())
                    .currencyCode(null)
                    .companyName(r.getCompanyName())
                    .taxCode(r.getTaxCode())
                    .invoiceAddress(r.getInvoiceAddress())
                    .invoiceEmail(r.getInvoiceEmail())
                    .createdAt(fmt(r.getCreatedAt()))
                    .invoiceIssued(Boolean.TRUE.equals(r.getInvoiceIssued()))
                    .invoiceIssuedAt(fmt(r.getInvoiceIssuedAt()))
                    .build());
        }

        for (var inv : invoiceRepository
                .findByPartnerIdInAndInvoiceRequestedTrueAndGuestOrderIdIsNullAndEventRegistrationIdIsNullAndPointTopupIdIsNullOrderByCreatedAtDesc(scope)) {
            String student = inv.getRegistrationRequest() == null || inv.getRegistrationRequest().getStudentId() == null ? null
                    : studentRepository.findById(inv.getRegistrationRequest().getStudentId()).map(st -> st.getFullName()).orElse(null);
            items.add(VatInvoiceRequestItem.builder()
                    .sourceType(INVOICE)
                    .sourceId(inv.getId())
                    .reference("INV-" + inv.getId())
                    .customerName(student != null ? student : inv.getCompanyName())
                    .customerEmail(inv.getInvoiceEmail())
                    .amount(inv.getAmount())
                    .currencyCode(inv.getCurrencyCode())
                    .companyName(inv.getCompanyName())
                    .taxCode(inv.getTaxCode())
                    .invoiceAddress(inv.getInvoiceAddress())
                    .invoiceEmail(inv.getInvoiceEmail())
                    .createdAt(fmt(inv.getInvoiceRequestedAt() != null ? inv.getInvoiceRequestedAt() : inv.getCreatedAt()))
                    .invoiceIssued("ISSUED".equals(inv.getEinvoiceStatus()))
                    .invoiceIssuedAt(fmt(inv.getEinvoiceIssuedAt()))
                    .build());
        }

        items.sort(Comparator.comparing(VatInvoiceRequestItem::createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return items;
    }

    @Override
    @Transactional
    public void markIssued(String sourceType, Integer sourceId, Integer partnerId, String number, Integer actorUserId) {
        List<Integer> scope = partnerScopeResolver.resolve(partnerId);

        if (GUEST_ORDER.equals(sourceType)) {
            GuestOrder order = guestOrderRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Guest order not found: " + sourceId));
            if (!scope.contains(order.getPartnerId())) {
                throw new BusinessException("You do not have permission to manage this order.");
            }
            order.setInvoiceIssued(true);
            order.setInvoiceIssuedAt(LocalDateTime.now());
            guestOrderRepository.save(order);
            return;
        }

        if (EVENT_REGISTRATION.equals(sourceType)) {
            EventRegistration reg = eventRegistrationRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Event registration not found: " + sourceId));
            if (!scope.contains(reg.getPartnerId())) {
                throw new BusinessException("You do not have permission to manage this registration.");
            }
            reg.setInvoiceIssued(true);
            reg.setInvoiceIssuedAt(LocalDateTime.now());
            eventRegistrationRepository.save(reg);
            return;
        }

        if (INVOICE.equals(sourceType)) {
            var invoice = invoiceRepository.findById(sourceId)
                    .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + sourceId));
            if (!scope.contains(invoice.getPartnerId()) || !Boolean.TRUE.equals(invoice.getInvoiceRequested())) {
                throw new BusinessException("You do not have permission to manage this invoice.");
            }
            // Đi qua vòng đời hoá đơn để có số HĐ điện tử + dòng nhật ký, giống nút duyệt VAT ở hàng đợi cũ.
            invoiceLifecycle.approveVat(invoice, number, actorUserId);
            return;
        }

        throw new BusinessException("Unknown VAT invoice request source: " + sourceType);
    }

    private static String fmt(LocalDateTime dt) {
        return dt != null ? dt.format(FMT) : null;
    }
}
