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
    private final com.moovpark.moovparkbackend.repositories.EnrollmentTransferRepository transferRepository;
    private final com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.repositories.ClassRepository classRepository;
    private final CallerContextService callerContextService;
    private final com.moovpark.moovparkbackend.services.InvoicePdfService invoicePdfService;
    private final com.moovpark.moovparkbackend.repositories.PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.GuestOrderRepository guestOrderRepository;
    private final com.moovpark.moovparkbackend.repositories.EventRegistrationRepository eventRegistrationRepository;
    private final com.moovpark.moovparkbackend.repositories.EventRepository eventRepository;
    /** Đợt A: tên staff xác nhận — batch theo trang, không tra từng dòng. */
    private final com.moovpark.moovparkbackend.repositories.UserRepository userRepository;
    /** Hoá đơn nạp điểm: lệnh nạp → ví → chủ ví (phụ huynh / giáo viên) để hiện tên người nạp. */
    private final com.moovpark.moovparkbackend.repositories.PointTopupRepository pointTopupRepository;
    private final com.moovpark.moovparkbackend.repositories.PointWalletRepository pointWalletRepository;
    private final com.moovpark.moovparkbackend.services.points.PointOwnerResolver pointOwnerResolver;
    private final com.moovpark.moovparkbackend.services.InvoiceLifecycleService lifecycle;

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
        // Lọc + sắp xếp + phân trang trong SQL (trước: nạp MỌI hoá đơn của tenant rồi làm bằng Java —
        // docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.12). Luật lọc giữ y như bản cũ, xem invoiceFilter().
        // Thứ tự (createdAt giảm dần, NULL cuối) đặt trong invoiceFilter — Criteria của Spring Data chưa có nullsLast.
        var pageable = org.springframework.data.domain.PageRequest.of(safePage, safeSize);
        var result = invoiceRepository.findAll(
                invoiceFilter(scopePartnerId, sourceType, invoiceRequested, fromDate, toDate), pageable);

        long total = result.getTotalElements();
        int totalPages = (int) Math.ceil((double) total / safeSize);

        String currency = resolveCurrencyCode(scopePartnerId);
        List<Invoice> pageSlice = result.getContent();
        // Nguồn của từng dòng trên trang: nạp theo lô, toItem() tra findById sau đó trúng cache cấp 1.
        guestOrderRepository.findAllById(pageSlice.stream().map(Invoice::getGuestOrderId)
                .filter(java.util.Objects::nonNull).distinct().toList());
        var eventRegs = eventRegistrationRepository.findAllById(pageSlice.stream().map(Invoice::getEventRegistrationId)
                .filter(java.util.Objects::nonNull).distinct().toList());
        eventRepository.findAllById(eventRegs.stream().map(r -> r.getEventId())
                .filter(java.util.Objects::nonNull).distinct().toList());
        var transferRows=transferRepository.findAllById(pageSlice.stream().map(Invoice::getEnrollmentTransferId)
                .filter(java.util.Objects::nonNull).distinct().toList());
        studentRepository.findAllById(transferRows.stream().map(com.moovpark.moovparkbackend.models.EnrollmentTransfer::getStudentId).distinct().toList());
        classRepository.findAllById(transferRows.stream().map(com.moovpark.moovparkbackend.models.EnrollmentTransfer::getToClassId).distinct().toList());
        Map<Integer, String> confirmerNames = resolveConfirmerNames(pageSlice);
        Map<Integer, String> topupOwnerNames = resolvePointTopupOwnerNames(pageSlice);
        List<PartnerInvoiceItem> items = pageSlice.stream()
                .map(inv -> toItem(inv, currency, confirmerNames, topupOwnerNames))
                .toList();

        return ResponseEntity.ok(new PartnerInvoicePage(items, safePage, safeSize, total, totalPages));
    }

    /** Tenant accountant/owner marks the result after issuing on the e-invoice provider. */
    /** TC-H-03: tải PDF chứng từ thu tiền của một hoá đơn trong phạm vi tenant của người gọi. */
    @Operation(summary = "Download the payment receipt PDF of an invoice")
    @GetMapping(value = "/{invoiceId}/pdf", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal User user, @PathVariable Integer invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        var ctx = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(ctx, invoice.getPartnerId())) {
            throw new ForbiddenException("Invoice is outside your tenant scope.");
        }
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment().filename("invoice-" + invoiceId + ".pdf").build().toString())
                .body(invoicePdfService.render(invoice));
    }

    /** TC-E-03: VAT queue for tuition invoices requested by parents. */
    @Operation(summary = "Tuition invoices waiting for the e-invoice provider")
    @GetMapping("/vat-queue")
    @Transactional(readOnly = true)
    public ResponseEntity<List<PartnerInvoiceItem>> vatQueue(@AuthenticationPrincipal User user) {
        var ctx = callerContextService.resolve(user);
        var page = invoiceRepository.findAll(invoiceFilter(ctx.partnerId(), null, true, null, null),
                PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "createdAt")));
        String currency = resolveCurrencyCode(ctx.partnerId());
        var items = page.getContent().stream()
                .filter(i -> i.getEinvoiceStatus() == null || !"ISSUED".equals(i.getEinvoiceStatus()))
                .map(i -> toItem(i, currency, resolveConfirmerNames(List.of(i)), resolvePointTopupOwnerNames(List.of(i))))
                .toList();
        return ResponseEntity.ok(items);
    }

    @Operation(summary = "Mark a tuition VAT invoice as issued / reissue it")
    @PostMapping("/{invoiceId}/vat/{action}")
    @Transactional
    public ResponseEntity<PartnerInvoiceItem> vatAction(@AuthenticationPrincipal User user,
                                                        @PathVariable Integer invoiceId,
                                                        @PathVariable String action,
                                                        @RequestParam(required = false) String number,
                                                        @RequestParam(required = false) String reason) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        var ctx = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(ctx, invoice.getPartnerId())) {
            throw new ForbiddenException("Invoice is outside your tenant scope.");
        }
        if (!Boolean.TRUE.equals(invoice.getInvoiceRequested())) {
            throw new BusinessException("Cannot update e-invoice status when no VAT invoice was requested.");
        }
        Invoice saved;
        if ("approve".equalsIgnoreCase(action)) {
            saved = lifecycle.approveVat(invoice, number, user.getId());
        } else if ("reissue".equalsIgnoreCase(action)) {
            // TC-E-03: reissue needs a reason, keeps the replaced number and leaves an audit row.
            saved = lifecycle.reissueVat(invoice, reason, user.getId());
        } else {
            throw new BusinessException("Unknown VAT action: " + action);
        }
        return ResponseEntity.ok(toItem(saved, resolveCurrencyCode(ctx.partnerId()),
                resolveConfirmerNames(List.of(saved)), resolvePointTopupOwnerNames(List.of(saved))));
    }

    /** TC-E-03: cancel an invoice that has not been paid yet. */
    @Operation(summary = "Cancel an unpaid invoice")
    @org.springframework.web.bind.annotation.PostMapping("/{invoiceId}/cancel")
    @Transactional
    public ResponseEntity<PartnerInvoiceItem> cancel(@AuthenticationPrincipal User user,
                                                     @PathVariable Integer invoiceId,
                                                     @RequestParam(required = false) String reason) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        var ctx = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(ctx, invoice.getPartnerId())) {
            throw new ForbiddenException("Invoice is outside your tenant scope.");
        }
        Invoice saved = lifecycle.cancel(invoice, reason, user.getId());
        return ResponseEntity.ok(toItem(saved, resolveCurrencyCode(ctx.partnerId()),
                resolveConfirmerNames(List.of(saved)), resolvePointTopupOwnerNames(List.of(saved))));
    }

    /** TC-E-03: email the invoice PDF to the VAT address or the parent. */
    @Operation(summary = "Email an invoice PDF to the parent (or the VAT email)")
    @PostMapping("/{invoiceId}/send-email")
    @Transactional
    public ResponseEntity<Map<String, String>> sendEmail(@AuthenticationPrincipal User user,
                                                         @PathVariable Integer invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        var ctx = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(ctx, invoice.getPartnerId())) {
            throw new ForbiddenException("Invoice is outside your tenant scope.");
        }
        return ResponseEntity.ok(Map.of("sentTo", lifecycle.sendEmail(invoice, user.getId())));
    }

    @PatchMapping("/{invoiceId}/einvoice")
    @Transactional
    public ResponseEntity<PartnerInvoiceItem> updateEinvoiceStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer invoiceId,
            @RequestParam String status,
            @RequestParam(required = false) String number) {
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
        if ("ISSUED".equals(normalizedStatus)) {
            if (number == null || number.isBlank()) {
                throw new BusinessException("E-invoice number is required when status is ISSUED.");
            }
            invoice.setEinvoiceNumber(number.trim());
            invoice.setEinvoiceIssuedAt(java.time.LocalDateTime.now());
        }
        Invoice saved = invoiceRepository.save(invoice);
        return ResponseEntity.ok(toItem(saved, resolveCurrencyCode(ctx.partnerId()),
                resolveConfirmerNames(List.of(saved)), resolvePointTopupOwnerNames(List.of(saved))));
    }

    /**
     * Điều kiện lọc danh sách hoá đơn — tương đương bộ lọc in-memory cũ:
     * <ul>
     *   <li>phạm vi: hoá đơn của node hoặc của chi nhánh con trực tiếp;</li>
     *   <li>{@code sourceType}: REGISTRATION / POINT_TOPUP / MOOVPASS_TOPUP / GUEST_ORDER / EVENT_REGISTRATION
     *       = cột id nguồn tương ứng khác null; giá trị khác hoặc rỗng = không lọc;</li>
     *   <li>{@code invoiceRequested}: bằng đúng giá trị (NULL không khớp);</li>
     *   <li>khoảng ngày theo ngày của {@code createdAt}, hai đầu tính cả; có lọc ngày thì {@code createdAt} NULL bị loại.</li>
     * </ul>
     * Kèm thứ tự như comparator cũ: {@code createdAt} giảm dần, NULL xuống cuối ({@code id} giảm dần phá hoà).
     * Câu đếm của Spring Data tự bỏ ORDER BY.
     */
    static org.springframework.data.jpa.domain.Specification<Invoice> invoiceFilter(
            Integer scopePartnerId, String sourceType, Boolean invoiceRequested,
            java.time.LocalDate fromDate, java.time.LocalDate toDate) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> where = new java.util.ArrayList<>();
            var children = query.subquery(Integer.class);
            var partner = children.from(com.moovpark.moovparkbackend.models.Partner.class);
            children.select(partner.get("id")).where(cb.equal(partner.get("parentId"), scopePartnerId));
            where.add(cb.or(cb.equal(root.get("partnerId"), scopePartnerId), root.get("partnerId").in(children)));

            String sourceColumn = sourceType == null || sourceType.isBlank() ? null : switch (sourceType) {
                case "REGISTRATION" -> "registrationRequestId";
                case "ENROLLMENT_TRANSFER" -> "enrollmentTransferId";
                case "POINT_TOPUP" -> "pointTopupId";
                case "MOOVPASS_TOPUP" -> "moovPassKeyId";
                case "GUEST_ORDER" -> "guestOrderId";
                case "EVENT_REGISTRATION" -> "eventRegistrationId";
                default -> null;
            };
            if (sourceColumn != null) where.add(cb.isNotNull(root.get(sourceColumn)));
            if (invoiceRequested != null) where.add(cb.equal(root.get("invoiceRequested"), invoiceRequested));
            if (fromDate != null || toDate != null) {
                where.add(cb.isNotNull(root.get("createdAt")));
                if (fromDate != null) {
                    where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay()));
                }
                if (toDate != null) {
                    where.add(cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay()));
                }
            }
            if (!Long.class.equals(query.getResultType()) && !long.class.equals(query.getResultType())) {
                query.orderBy(
                        cb.asc(cb.selectCase().when(cb.isNull(root.get("createdAt")), 1).otherwise(0)),
                        cb.desc(root.get("createdAt")),
                        cb.desc(root.get("id")));
            }
            return cb.and(where.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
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

    /**
     * point_topups.id → tên chủ ví (phụ huynh hoặc giáo viên). Ví điểm là ví cả nhà, không gắn học sinh,
     * nên hoá đơn nạp điểm chỉ có tên người nạp. Nạp theo lô: lệnh nạp, ví, rồi hồ sơ chủ ví
     * (prefetchOwners) — nameOf() sau đó trúng cache cấp 1, không 1 câu mỗi dòng.
     */
    private Map<Integer, String> resolvePointTopupOwnerNames(List<Invoice> invoices) {
        var topupIds = invoices.stream()
                .map(Invoice::getPointTopupId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (topupIds.isEmpty()) return Map.of();
        var topups = pointTopupRepository.findAllById(topupIds);
        var wallets = pointWalletRepository.findAllById(topups.stream()
                        .map(com.moovpark.moovparkbackend.models.PointTopup::getWalletId)
                        .filter(java.util.Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(com.moovpark.moovparkbackend.models.PointWallet::getId, w -> w));
        pointOwnerResolver.prefetchOwners(wallets.values());
        Map<Integer, String> names = new java.util.HashMap<>();
        for (var topup : topups) {
            var wallet = wallets.get(topup.getWalletId());
            if (wallet == null || wallet.getOwnerType() == null || wallet.getOwnerId() == null) continue;
            String name = pointOwnerResolver.nameOf(wallet.getOwnerType(), wallet.getOwnerId());
            if (name != null && !name.isBlank()) names.put(topup.getId(), name);
        }
        return names;
    }

    private PartnerInvoiceItem toItem(Invoice inv, String currency, Map<Integer, String> confirmerNames,
                                      Map<Integer, String> topupOwnerNames) {
        // TC-E-18: an invoice keeps the currency it was issued in (e.g. USD plan);
        // falling back to the tenant currency made a USD invoice read as VND.
        if (inv.getCurrencyCode() != null && !inv.getCurrencyCode().isBlank()) {
            currency = inv.getCurrencyCode();
        }
        boolean isRegistration = inv.getRegistrationRequestId() != null;
        boolean isTransfer = inv.getEnrollmentTransferId()!=null;
        boolean isTopUp = inv.getMoovPassKeyId() != null;
        boolean isGuestOrder = inv.getGuestOrderId() != null;
        // Hoá đơn nạp điểm (W2) không có id nguồn nào khác — trước khi có nhánh này nó rơi
        // xuống EVENT_REGISTRATION với srcId null. Người trả nằm trong note của hoá đơn.
        boolean isPointTopup = inv.getPointTopupId() != null;
        String srcType = isTransfer ? "ENROLLMENT_TRANSFER" : isRegistration ? "REGISTRATION"
                : isTopUp ? "MOOVPASS_TOPUP"
                : isGuestOrder ? "GUEST_ORDER"
                : isPointTopup ? "POINT_TOPUP" : "EVENT_REGISTRATION";
        Integer srcId = isTransfer ? inv.getEnrollmentTransferId() : isRegistration ? inv.getRegistrationRequestId()
                : isTopUp ? inv.getMoovPassKeyId()
                : isGuestOrder ? inv.getGuestOrderId()
                : isPointTopup ? inv.getPointTopupId() : inv.getEventRegistrationId();

        String studentName = null;
        String className = null;
        String keyCode = null;
        String parentName = null;

        if (isTransfer) {
            var transfer=transferRepository.findById(inv.getEnrollmentTransferId()).orElse(null);
            if (transfer!=null) {
                studentName=studentRepository.findById(transfer.getStudentId()).map(s -> s.getFullName()).orElse(null);
                className=classRepository.findById(transfer.getToClassId()).map(c -> c.getClassName()).orElse(null);
                if (inv.getCurrencyCode() == null || inv.getCurrencyCode().isBlank()) {
                    currency=transfer.getCurrencyCode();
                }
            }
        } else if (isRegistration && inv.getRegistrationRequest() != null) {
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
        } else if (isPointTopup) {
            parentName = topupOwnerNames.get(inv.getPointTopupId());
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
                inv.getEinvoiceNumber(),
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
                inv.getConfirmedBy() != null ? confirmerNames.get(inv.getConfirmedBy()) : null,
                inv.getCancelReason(),
                inv.getEinvoiceReplacesNumber()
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
