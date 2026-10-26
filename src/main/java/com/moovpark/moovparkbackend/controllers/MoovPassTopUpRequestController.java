package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.ApproveRequest;
import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.RejectRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpRequestSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.MoovPassTopUpService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Staff duyệt/từ chối yêu cầu nạp buổi của phụ huynh (docs/TUITION_PLAN.md Pha 3).
 *
 * <p>Route nằm trong {@code MOOVPASS_ADMIN_ROUTES} (Endpoints.java) — cùng nhóm
 * quyền với quản trị key MoovPass (owner + RECEPTION), vì đây cũng là thao tác
 * chạm tới thẻ và tiền của trung tâm.</p>
 */
@RestController
@RequestMapping("/api/partner/moovpass-topup-requests")
@RequiredArgsConstructor
@Tag(name = "Partner - MoovPass Top-up Requests", description = "Staff review of parent-initiated session top-up requests (Pha 3)")
public class MoovPassTopUpRequestController {

    private final MoovPassTopUpService topUpService;
    private final PartnerService partnerService;

    @Operation(summary = "Hàng chờ duyệt (status=PENDING) của center")
    @GetMapping("/pending")
    public ResponseEntity<List<TopUpRequestSummary>> listPending(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(topUpService.listPendingForPartner(getPartnerId(user)));
    }

    @Operation(summary = "Yêu cầu đã duyệt, còn chờ thanh toán bằng tín dụng")
    @GetMapping("/approved")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public ResponseEntity<List<TopUpRequestSummary>> listApproved(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(topUpService.listApprovedForPartner(getPartnerId(user)));
    }

    @Operation(summary = "Duyệt — chốt số buổi + giá (có thể giảm giá), mở đường phụ huynh trả tiền")
    @PostMapping("/{id}/approve")
    public ResponseEntity<TopUpRequestSummary> approve(
            @PathVariable Integer id,
            @Valid @RequestBody ApproveRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(topUpService.approve(id, getPartnerId(user), user, request));
    }

    @Operation(summary = "Từ chối — phụ huynh xin lại được")
    @PostMapping("/{id}/reject")
    public ResponseEntity<TopUpRequestSummary> reject(
            @PathVariable Integer id,
            @Valid @RequestBody RejectRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(topUpService.reject(id, getPartnerId(user), request));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
