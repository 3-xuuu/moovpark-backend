package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.dto.response.TuitionChargeForParentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.TuitionChargeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

/**
 * AppTuitionChargeController — phụ huynh tự khởi tạo thanh toán cho khoản
 * học phí đã có giá (Pha 2, docs/TUITION_PLAN.md). Khác
 * {@code AppPaymentIntentController} (Pha 0 — chỉ ĐỌC link staff đã tạo tay):
 * đây là nguồn charge MỚI (từ TuitionPlan) mà chính phụ huynh bấm nút để
 * sinh payment-intent, amount luôn lấy từ charge phía server.
 */
@RestController
@RequestMapping("/api/app/tuition-charges")
@RequiredArgsConstructor
@Tag(name = "App - Tuition Charges", description = "Parent-initiated tuition payment (mobile app, Pha 2)")
public class AppTuitionChargeController {

    private final TuitionChargeService tuitionChargeService;
    private final AppIdentityGuard identityGuard;
    private final com.moovpark.moovparkbackend.repositories.InvoiceRepository invoiceRepository;
    private final com.moovpark.moovparkbackend.services.InvoicePdfService invoicePdfService;
    private final com.moovpark.moovparkbackend.services.TuitionInvoiceVatService vatService;

    @Operation(summary = "Khoản học phí đang chờ trả của tất cả con (parent tự khởi tạo được)")
    @GetMapping("/for-parent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<TuitionChargeForParentResponse>> listDueForParent(
            @RequestParam Integer parentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(tuitionChargeService.listDueForParent(parent.getId()));
    }

    @Operation(summary = "Các khoản học phí đã trả của tất cả con (để tải biên lai)")
    @GetMapping("/paid-for-parent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<TuitionChargeForParentResponse>> listPaidForParent(
            @RequestParam Integer parentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(tuitionChargeService.listPaidForParent(parent.getId()));
    }

    @Operation(summary = "Tải biên lai PDF của khoản đã trả (TC-C-09)")
    @GetMapping(value = "/{id}/receipt.pdf", produces = org.springframework.http.MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("hasRole('PARENT')")
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public ResponseEntity<byte[]> receiptPdf(@PathVariable Integer id, @RequestParam Integer parentId,
                                             @RequestParam(required = false) String lang,
                                             @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        Integer invoiceId = tuitionChargeService.paidInvoiceIdForParent(id, parent.getId());
        var invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Receipt not found"));
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.APPLICATION_PDF)
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment().filename("receipt-" + id + ".pdf").build().toString())
                .body(invoicePdfService.render(invoice, lang));
    }

    @Operation(summary = "Trạng thái xin hoá đơn VAT của các khoản đã trả")
    @GetMapping("/company-invoices")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<List<com.moovpark.moovparkbackend.services.TuitionInvoiceVatService.State>> companyInvoiceStates(
            @RequestParam Integer parentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(vatService.statesForParent(parent.getId()));
    }

    @Operation(summary = "Xin hoá đơn VAT (công ty) cho khoản học phí đã trả")
    @PostMapping("/{id}/company-invoice")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<com.moovpark.moovparkbackend.services.TuitionInvoiceVatService.State> requestCompanyInvoice(
            @PathVariable Integer id, @RequestParam Integer parentId,
            @Valid @RequestBody com.moovpark.moovparkbackend.services.TuitionInvoiceVatService.Request body,
            @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(vatService.request(id, parent.getId(), body));
    }

    @Operation(summary = "Trạng thái 1 khoản — app poll sau khi mở checkoutUrl (webhook mới là xác nhận thật)")
    @GetMapping("/{id}/status")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<TuitionChargeForParentResponse> getStatus(
            @PathVariable Integer id,
            @RequestParam Integer parentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(tuitionChargeService.getForParent(id, parent.getId()));
    }

    @Operation(summary = "Tự khởi tạo link thanh toán — amount lấy từ charge, KHÔNG nhận từ request")
    @PostMapping("/{id}/payment-intent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<PaymentIntentResponse> createPaymentIntent(
            @PathVariable Integer id,
            @RequestParam Integer parentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, parentId);
        return ResponseEntity.ok(tuitionChargeService.createPaymentIntentForParent(id, parent.getId()));
    }

    @Operation(summary = "Giữ CREDIT và tạo link online cho phần tiền còn lại")
    @PostMapping("/{id}/mixed-payment-intent")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<PaymentIntentResponse> createMixedPaymentIntent(
            @PathVariable Integer id,@RequestParam Integer parentId,
            @Valid @RequestBody TuitionChargeService.OnlineMixedRequest request,
            @AuthenticationPrincipal User user) {
        var parent=identityGuard.requireParent(user,parentId);
        return ResponseEntity.ok(tuitionChargeService.createMixedPaymentIntentForParent(
                id,parent.getId(),user.getId(),request));
    }
}
