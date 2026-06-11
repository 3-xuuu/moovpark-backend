package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.AdminInvoiceResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import java.time.ZoneOffset;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * AdminInvoiceController — quan ly invoice subscription cho SYSTEM_ADMIN.
 *
 * WHY tach khoi AdminPricingController?
 *   AdminPricingController = CRUD catalog (plans + pricing rows). Invoice =
 *   transactional record (history giao dich, KHONG sua duoc). Hai concern khac
 *   nhau, audit log path khac → tach controller cho ro permission boundary.
 *
 * WHY @PreAuthorize class-level?
 *   Toan bo endpoints o day chi SYSTEM_ADMIN dung. Annotate 1 lan tai class →
 *   tranh sprinkle @PreAuthorize khap nai, giam risk quen check tren method moi.
 *
 * Endpoints:
 *   GET  /api/admin/subscription/invoices              — list + filter + pagination
 *   GET  /api/admin/subscription/invoices/stats        — counts cho dashboard widget
 *   PATCH /api/admin/subscription/invoices/{orderId}/einvoice — mark ISSUED/FAILED/PENDING
 */
@RestController
@RequestMapping("/api/admin/subscription/invoices")
@RequiredArgsConstructor
@Slf4j
@Validated
// SYSTEM_ACCOUNTANT = kế toán hệ thống, cùng quyền quản lý hóa đơn subscription
// (xem + đánh dấu đã xuất HĐ) như SYSTEM_ADMIN nhưng KHÔNG đụng các phần admin khác.
@PreAuthorize("hasAnyRole('SYSTEM_ADMIN','SYSTEM_ACCOUNTANT')")
@Tag(name = "Admin · Invoices", description = "Subscription invoice management (SYSTEM_ADMIN + SYSTEM_ACCOUNTANT)")
public class AdminInvoiceController {

    private final InvoiceSubscriptionRepository invoiceRepository;

    // Allow-list status values — defense in depth voi CHECK constraint o DB.
    // Tranh round-trip DB neu client gui status la.
    private static final Set<String> ALLOWED_EINVOICE_STATUS =
            Set.of("NONE", "PENDING", "ISSUED", "FAILED");

    @Operation(summary = "List invoices voi filter — phuc vu /admin/system/invoices")
    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<AdminInvoicePage> list(
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String einvoiceStatus,
            @RequestParam(required = false) Boolean invoiceRequested,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        // WHY clamp size max 100?
        //   Tranh DoS-by-mistake: FE gui size=10000 se load 10k row vao memory.
        //   100 row du cho UX (admin scroll/filter), force su dung pagination cho
        //   dataset lon.
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        // Sort by createdAt DESC — admin luon care invoice moi nhat truoc.
        // Hardcoded thay vi nhan tu client de tranh SQL injection qua sort field
        // va de don gian (chua co use case can sort khac).
        var pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        // Normalize empty string → null de @Query NULL-check pattern hoat dong.
        // WHY o controller chu khong service?
        //   Quy uoc REST: client gui "" thuong nghia la "khong loc". Convert
        //   som de service nhan input chuan, khong phai biet ve "blank logic".
        String normalizedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        String normalizedPaymentStatus = blankToNull(paymentStatus);
        String normalizedEinvoiceStatus = blankToNull(einvoiceStatus);

        Page<InvoiceSubscription> pageResult = invoiceRepository.searchForAdmin(
                normalizedPaymentStatus, normalizedEinvoiceStatus,
                invoiceRequested, normalizedSearch, pageable);

        var items = pageResult.getContent().stream().map(this::toItem).toList();

        return ResponseEntity.ok(new AdminInvoicePage(
                items, safePage, safeSize,
                pageResult.getTotalElements(),
                pageResult.getTotalPages()));
    }

    @Operation(summary = "Stats widget: dem cac invoice can xuat / da xuat / loi")
    @GetMapping("/stats")
    @Transactional(readOnly = true)
    public ResponseEntity<InvoiceStats> stats() {
        return ResponseEntity.ok(new InvoiceStats(
                invoiceRepository.countByInvoiceRequestedTrueAndEinvoiceStatus("PENDING"),
                invoiceRepository.countByInvoiceRequestedTrueAndEinvoiceStatus("ISSUED"),
                invoiceRepository.countByInvoiceRequestedTrueAndEinvoiceStatus("FAILED")
        ));
    }

    /**
     * Update einvoice_status thu cong — admin tick sau khi xuat tren portal MISA/VNPT.
     *
     * WHY PATCH thay vi POST?
     *   Sua 1 field cua resource → PATCH (RFC 5789). POST se goi nham "tao moi".
     *
     * WHY orderId trong path thay vi id?
     *   Admin nhin bang co cot Order ID, click row → orderId quen thuoc hon
     *   internal numeric id. Bonus: orderId la unique → tuong duong identity.
     */
    @Operation(summary = "Cap nhat einvoice status thu cong (admin tick sau khi xuat)")
    @PatchMapping("/{orderId}/einvoice")
    @Transactional
    public ResponseEntity<AdminInvoiceItem> updateEinvoiceStatus(
            @PathVariable String orderId,
            @RequestParam String status) {

        if (!ALLOWED_EINVOICE_STATUS.contains(status)) {
            throw new BusinessException("Invalid einvoice status: " + status
                    + ". Allowed: " + ALLOWED_EINVOICE_STATUS);
        }

        InvoiceSubscription invoice = invoiceRepository.findByOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + orderId));

        // WHY chan NONE neu invoiceRequested=true?
        //   Quay ve NONE = "khong yeu cau xuat" — nhung user da yeu cau. Nguy
        //   hiem vi se mat audit trail. Neu admin muon huy → dat FAILED voi reason.
        if ("NONE".equals(status) && Boolean.TRUE.equals(invoice.getInvoiceRequested())) {
            throw new BusinessException(
                    "Khong the dat NONE khi user da yeu cau xuat hoa don. "
                  + "Dung FAILED neu can huy.");
        }

        invoice.setEinvoiceStatus(status);
        invoiceRepository.save(invoice);

        log.info("Einvoice status updated: orderId={}, status={}", orderId, status);
        return ResponseEntity.ok(toItem(invoice));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ─────────────────────────────────────────────────────────────────────────

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    /**
     * Map entity → DTO.
     *
     * WHY truy cap partner.getName() trong transaction (readOnly)?
     *   Partner la @ManyToOne LAZY. Goi getName() trigger SELECT trong session.
     *   List endpoint da @Transactional(readOnly = true) o controller method
     *   → session con mo, lazy load OK. Neu method khong @Transactional → se
     *   throw LazyInitializationException.
     */
    private AdminInvoiceItem toItem(InvoiceSubscription i) {
        Partner partner = i.getPartner();
        String partnerName = partner != null ? partner.getName() : null;
        String country = partner != null ? partner.getCountry() : null;

        return new AdminInvoiceItem(
                i.getId(),
                i.getOrderId(),
                i.getPaymentStatus(),
                i.getPurchaseType(),
                i.getPlanName(),
                i.getBillingPeriod() != null ? i.getBillingPeriod().name() : null,
                i.getTotalAmount(),
                i.getCurrency(),
                i.getCreatedAt() != null ? i.getCreatedAt().toInstant(ZoneOffset.UTC) : null,
                i.getPaymentDate() != null ? i.getPaymentDate().toInstant(ZoneOffset.UTC) : null,
                i.getTransactionId(),
                i.getPartnerId(),
                partnerName,
                i.getEmail(),
                country,
                i.getInvoiceRequested(),
                i.getCompanyName(),
                i.getTaxCode(),
                i.getInvoiceEmail(),
                i.getBillingAddress(),
                i.getEinvoiceStatus()
        );
    }
}
