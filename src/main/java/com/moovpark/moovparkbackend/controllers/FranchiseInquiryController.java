package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.CreateFranchiseInquiryRequest;
import com.moovpark.moovparkbackend.dto.request.FranchiseInquiryRequests.UpdateFranchiseInquiryStatusRequest;
import com.moovpark.moovparkbackend.dto.response.FranchiseInquiryResponses.FranchiseInquiryResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.FranchiseInquiryService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Franchise Inquiries", description = "Cơ hội nhượng quyền — lead capture")
public class FranchiseInquiryController {

    private final FranchiseInquiryService service;
    private final PartnerService partnerService;

    @Operation(summary = "[PUBLIC] Gửi đăng ký quan tâm nhượng quyền")
    @PostMapping("/api/public/tenants/{slug}/franchise-inquiries")
    public ResponseEntity<java.util.Map<String, String>> submit(
            @PathVariable String slug,
            @Valid @RequestBody CreateFranchiseInquiryRequest request) {
        String guideUrl = service.submitInquiry(slug, request);
        // guideUrl != null → mở khoá tải cẩm nang cho FE (đã bắt được lead).
        return ResponseEntity.ok(guideUrl != null
                ? java.util.Map.of("guideUrl", guideUrl)
                : java.util.Map.of());
    }

    @Operation(summary = "[ADMIN] Danh sách lead nhượng quyền của partner")
    @GetMapping("/api/admin/franchise-inquiries")
    public ResponseEntity<Page<FranchiseInquiryResponse>> list(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return ResponseEntity.ok(service.getInquiries(partnerId, page, size));
    }

    @Operation(summary = "[ADMIN] Đổi trạng thái lead nhượng quyền")
    @PutMapping("/api/admin/franchise-inquiries/{id}/status")
    public ResponseEntity<Void> updateStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateFranchiseInquiryStatusRequest request) {
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        service.updateStatus(id, partnerId, request);
        return ResponseEntity.ok().build();
    }
}
