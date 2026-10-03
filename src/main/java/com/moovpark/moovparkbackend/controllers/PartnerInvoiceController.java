package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PartnerInvoiceResponses.*;
import com.moovpark.moovparkbackend.dto.response.PaymentSenderResponse;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * PartnerInvoiceController — trang /admin/invoices cấp center/partner.
 *
 * Khác với AdminInvoiceController (/admin/system/invoices):
 *   - AdminInvoiceController = subscription invoices (partner mua gói) → SYSTEM_ADMIN quản.
 *   - PartnerInvoiceController = invoices học phí + top-up MoovPass → center/partner quản.
 *
 * Center-awareness: CENTER/COMPLEX thấy invoices của tất cả children.
 *   PARTNER/RECEPTION chỉ thấy invoices của mình. Logic giống InvoiceRepository.findWithDetailsByPartnerId.
 */
@RestController
@RequestMapping("/api/partner/invoices")
@RequiredArgsConstructor
// Tài chính tenant: chỉ admin tenant (CENTER/COMPLEX/PARTNER) + kế toán (ACCOUNTANT)
// được xem. Các staff role khác (RECEPTION/ACADEMIC/SALES) KHÔNG thấy số liệu tài chính.
// Phân quyền gom về SecurityConfig (Endpoints.INVOICE_VIEW_ROUTES).
@Tag(name = "Partner - Invoices", description = "Tuition + MoovPass top-up invoice management")
public class PartnerInvoiceController {

    private final InvoiceRepository invoiceRepository;
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.GuestOrderRepository guestOrderRepository;
    private final com.moovpark.moovparkbackend.repositories.EventRegistrationRepository eventRegistrationRepository;
    private final com.moovpark.moovparkbackend.repositories.EventRepository eventRepository;
    /** Đợt A: tên staff xác nhận — batch theo trang, không tra từng dòng. */
    private final com.moovpark.moovparkbackend.repositories.UserRepository userRepository;

    private static final Set<String> ALLOWED_EINVOICE_STATUS =
            Set.of("PENDING", "ISSUED", "FAILED");

    /**
     * List invoices — center-aware, filter theo sourceType + invoiceRequested.
     *
     * WHY dùng findWithDetailsByPartnerId rồi filter in-memory?
     *   Số invoice per center/complex thường < vài nghìn. Filter đơn giản
     *   không justify native query phức tạp thêm. Nếu scale cần thêm @Query sau.
     */
    @Operation(summary = "List partner invoices (học phí + MoovPass top-up) — center-aware")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<PartnerInvoicePage> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String sourceType,
            @RequestParam(required = false) Boolean invoiceRequested,
            @RequestParam(required = false) java.time.LocalDate fromDate,
            @RequestParam(required = false) java.time.LocalDate toDate,
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        var ctx = callerContextService.resolve(user);
        Integer scopePartnerId = ctx.partnerId();
        if (partnerId != null) {
            if (!callerContextService.ownsNode(ctx, partnerId)) {
                throw new ForbiddenException("Selected branch is outside your tenant scope.");
            }
            scopePartnerId = partnerId;
        }

        // Null selection = caller scope (root sees cross-branch); selected branch = exact
        // branch scope. Repository also supports root owner accounts with no staff row.
        List<Invoice> all = invoiceRepository.findWithDetailsByPartnerId(scopePartnerId);

        // Filter in-memory — sourceType + invoiceRequested toggle.
        List<Invoice> filtered = all.stream()
                .filter(inv -> {
                    if (sourceType != null && !sourceType.isBlank()) {
                        boolean isRegistration = inv.getRegistrationRequestId() != null;
                        boolean isTopUp = inv.getMoovPassKeyId() != null;
                        boolean isGuestOrder = inv.getGuestOrderId() != null;
                        boolean isEventRegistration = inv.getEventRegistrationId() != null;
                        boolean isPointTopup = inv.getPointTopupId() != null;
                        if ("REGISTRATION".equals(sourceType) && !isRegistration) return false;
                        if ("POINT_TOPUP".equals(sourceType) && !isPointTopup) return false;
                        if ("MOOVPASS_TOPUP".equals(sourceType) && !isTopUp) return false;
                        if ("GUEST_ORDER".equals(sourceType) && !isGuestOrder) return false;
                        if ("EVENT_REGISTRATION".equals(sourceType) && !isEventRegistration) return false;
                    }
                    if (invoiceRequested != null && !invoiceRequested.equals(inv.getInvoiceRequested())) {
                        return false;
                    }
                    if ((fromDate != null || toDate != null)) {
                        if (inv.getCreatedAt() == null) return false;
                        java.time.LocalDate createdDate = inv.getCreatedAt().toLocalDate();
                        if (fromDate != null && createdDate.isBefore(fromDate)) return false;
                        if (toDate != null && createdDate.isAfter(toDate)) return false;
                    }
                    return true;
                })
                // Sort createdAt DESC
                .sorted((a, b) -> {
                    if (a.getCreatedAt() == null) return 1;
                    if (b.getCreatedAt() == null) return -1;
                    return b.getCreatedAt().compareTo(a.getCreatedAt());
                })
                .toList();

        long total = filtered.size();
        int totalPages = (int) Math.ceil((double) total / safeSize);

        String currency = resolveCurrencyCode(scopePartnerId);
        List<Invoice> pageSlice = filtered.stream()
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .toList();
        Map<Integer, String> confirmerNames = resolveConfirmerNames(pageSlice);
        List<PartnerInvoiceItem> items = pageSlice.stream()
                .map(inv -> toItem(inv, currency, confirmerNames))
                .toList();

        return ResponseEntity.ok(new PartnerInvoicePage(items, safePage, safeSize, total, totalPages));
    }

    /** Tenant accountant/owner marks the result after issuing on the e-invoice provider. */
    @PatchMapping("/{invoiceId}/einvoice")
    @Transactional
    public ResponseEntity<PartnerInvoiceItem> updateEinvoiceStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer invoiceId,
            @RequestParam String status) {
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        if (!ALLOWED_EINVOICE_STATUS.contains(normalizedStatus)) {
            throw new BusinessException("Invalid e-invoice status: " + status);
        }

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        var ctx = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(ctx, invoice.getPartnerId())) {
            throw new ForbiddenException("Invoice is outside your tenant scope.");
        }
        if (!Boolean.TRUE.equals(invoice.getInvoiceRequested())) {
            throw new BusinessException("Cannot update e-invoice status when no VAT invoice was requested.");
        }

        invoice.setEinvoiceStatus(normalizedStatus);
        Invoice saved = invoiceRepository.save(invoice);
        return ResponseEntity.ok(toItem(saved, resolveCurrencyCode(ctx.partnerId()),
                resolveConfirmerNames(List.of(saved))));
    }

    /** users.id → tên hiển thị (fullName, fallback username) cho cột "người xác nhận". */
    private Map<Integer, String> resolveConfirmerNames(List<Invoice> invoices) {
        var ids = invoices.stream()
                .map(Invoice::getConfirmedBy)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) return Map.of();
        return userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId,
                        u -> u.getFullName() != null && !u.getFullName().isBlank() ? u.getFullName() : u.getUsername(),
                        (a, b) -> a));
    }

    private PartnerInvoiceItem toItem(Invoice inv, String currency, Map<Integer, String> confirmerNames) {
        boolean isRegistration = inv.getRegistrationRequestId() != null;
        boolean isTopUp = inv.getMoovPassKeyId() != null;
        boolean isGuestOrder = inv.getGuestOrderId() != null;
        // Hoá đơn nạp điểm (W2) không có id nguồn nào khác — trước khi có nhánh này nó rơi
        // xuống EVENT_REGISTRATION với srcId null. Người trả nằm trong note của hoá đơn.
        boolean isPointTopup = inv.getPointTopupId() != null;
        String srcType = isRegistration ? "REGISTRATION"
                : isTopUp ? "MOOVPASS_TOPUP"
                : isGuestOrder ? "GUEST_ORDER"
                : isPointTopup ? "POINT_TOPUP" : "EVENT_REGISTRATION";
        Integer srcId = isRegistration ? inv.getRegistrationRequestId()
                : isTopUp ? inv.getMoovPassKeyId()
                : isGuestOrder ? inv.getGuestOrderId()
                : isPointTopup ? inv.getPointTopupId() : inv.getEventRegistrationId();

        String studentName = null;
        String className = null;
        String keyCode = null;
        String parentName = null;

        if (isRegistration && inv.getRegistrationRequest() != null) {
            var reg = inv.getRegistrationRequest();
            if (reg.getStudent() != null) studentName = reg.getStudent().getFullName();
            if (reg.getClassEntity() != null) className = reg.getClassEntity().getClassName();
            if (reg.getParent() != null) parentName = reg.getParent().getFullName();
        } else if (!isRegistration && inv.getMoovPassKey() != null) {
            var key = inv.getMoovPassKey();
            keyCode = key.getKeyCode();
            if (key.getStudent() != null) studentName = key.getStudent().getFullName();
            if (key.getClassEntity() != null) className = key.getClassEntity().getClassName();
        } else if (isGuestOrder) {
            var order = guestOrderRepository.findById(inv.getGuestOrderId()).orElse(null);
            if (order != null) {
                studentName = order.getGuestName();
                keyCode = order.getOrderCode();
            }
        } else if (inv.getEventRegistrationId() != null) {
            var registration = eventRegistrationRepository.findById(inv.getEventRegistrationId()).orElse(null);
            if (registration != null) {
                studentName = registration.getCustomerName();
                keyCode = registration.getTicketCode();
                className = eventRepository.findById(registration.getEventId())
                        .map(com.moovpark.moovparkbackend.models.Event::getTitle).orElse(null);
            }
        }

        var bank = inv.getBankInfoSnapshot();
        return new PartnerInvoiceItem(
                inv.getId(),
                srcType,
                srcId,
                inv.getPartnerId(),
                inv.getAmount(),
                inv.getNote(),
                inv.getStatus() != null ? inv.getStatus().name() : null,
                inv.getConfirmedAt(),
                inv.getCreatedAt(),
                Boolean.TRUE.equals(inv.getInvoiceRequested()),
                inv.getCompanyName(),
                inv.getTaxCode(),
                inv.getInvoiceAddress(),
                inv.getInvoiceEmail(),
                inv.getEinvoiceStatus(),
                studentName,
                className,
                keyCode,
                currency,
                parentName,
                inv.getPaymentMethod() != null ? inv.getPaymentMethod().name() : null,
                inv.getPaymentProvider(),
                inv.getPaymentReference(),
                inv.getPaymentProofUrl(),
                bank != null ? bank.bankName() : null,
                bank != null ? bank.bankAccountNumber() : null,
                bank != null ? bank.accountHolder() : null,
                PaymentSenderResponse.from(inv.getSender()),
                inv.getConfirmedBy(),
                inv.getConfirmedBy() != null ? confirmerNames.get(inv.getConfirmedBy()) : null
        );
    }

    private String resolveCurrencyCode(Integer partnerId) {
        com.moovpark.moovparkbackend.models.Partner partner = partnerRepository.findById(partnerId).orElse(null);
        if (partner == null) return "SGD";
        com.moovpark.moovparkbackend.models.Partner currencyRoot = partner;
        if (partner.getType() != com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER 
                && partner.getType() != com.moovpark.moovparkbackend.models.enums.PartnerType.COMPLEX 
                && partner.getParentId() != null) {
            currencyRoot = partnerRepository.findById(partner.getParentId()).orElse(partner);
        }
        return com.moovpark.moovparkbackend.utils.CurrencyResolver.fromCountry(currencyRoot.getCountry());
    }
}
