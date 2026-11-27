package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.VatInvoiceRequestResponses.VatInvoiceRequestItem;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.VatInvoiceRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Kế toán xem + xử lý yêu cầu xuất VAT invoice từ Guest Order / Event
 * Registration. Gate role riêng — xem SecurityConfig (ACCOUNTANT + chủ trường,
 * KHÔNG dùng chung gate với /api/admin/guest-orders hay /api/event-registrations
 * vì đó là vận hành của RECEPTION, khác phạm vi).
 *
 * <p>partnerId LUÔN tự resolve từ JWT (mirror GuestOrderController), KHÔNG
 * nhận từ client — tránh IDOR cho phép xem/đánh dấu yêu cầu của tenant khác.</p>
 */
@RestController
@RequestMapping("/api/admin/vat-invoice-requests")
@RequiredArgsConstructor
@Tag(name = "VAT Invoice Requests", description = "Ke toan xu ly yeu cau xuat hoa don VAT tu guest order / event registration")
public class VatInvoiceRequestController {

    private final VatInvoiceRequestService service;
    private final PartnerService partnerService;

    @Operation(summary = "[ACCOUNTANT/OWNER] Danh sach yeu cau xuat VAT, gom ca cay (root + branch)")
    @GetMapping
    public ResponseEntity<List<VatInvoiceRequestItem>> list(@AuthenticationPrincipal User user) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(service.list(partnerId));
    }

    @Operation(summary = "[ACCOUNTANT/OWNER] Danh dau da xuat hoa don that (thu cong, ngoai he thong)")
    @PatchMapping("/{sourceType}/{sourceId}/issue")
    public ResponseEntity<Void> markIssued(
            @AuthenticationPrincipal User user,
            @PathVariable String sourceType,
            @PathVariable Integer sourceId,
            @RequestParam(required = false) String number) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        service.markIssued(sourceType, sourceId, partnerId, number, user.getId());
        return ResponseEntity.noContent().build();
    }
}
