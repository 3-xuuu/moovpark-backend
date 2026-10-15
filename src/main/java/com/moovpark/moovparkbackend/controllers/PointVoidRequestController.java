package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PointRequests.VoidRequestCreate;
import com.moovpark.moovparkbackend.dto.request.PointRequests.VoidRequestDecision;
import com.moovpark.moovparkbackend.dto.response.PointResponses.VoidRequestView;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PointVoidRequestStatus;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.points.PointVoidRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Yêu cầu huỷ đơn điểm quá 15 phút (Đợt E): thu ngân gửi, chủ / kế toán / chủ khu duyệt. */
@RestController
@RequestMapping("/api/partner/points")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPLEX','CENTER','PARTNER','RECEPTION','ACCOUNTANT','CASHIER')")
@Tag(name = "Partner - Points void requests")
public class PointVoidRequestController {

    private final CallerContextService callerContextService;
    private final PointVoidRequestService service;

    @Operation(summary = "Ask to void an order older than 15 minutes (the cashier/reception who took it, or its zone owner)")
    @PostMapping("/pos/orders/{orderId}/void-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public VoidRequestView create(@PathVariable Integer orderId, @Valid @RequestBody VoidRequestCreate request,
                                  @AuthenticationPrincipal User user) {
        return service.create(callerContextService.resolve(user), user.getId(), orderId, request.reason());
    }

    @Operation(summary = "Void requests the caller sent (latest 50) — the POS shows their status on the order")
    @GetMapping("/pos/void-requests/mine")
    public List<VoidRequestView> mine(@AuthenticationPrincipal User user) {
        return service.mine(callerContextService.resolve(user), user.getId());
    }

    @Operation(summary = "Void requests to review: owner/accountant see all, a zone owner sees their zone")
    @GetMapping("/void-requests")
    public List<VoidRequestView> list(@RequestParam(required = false) PointVoidRequestStatus status,
                                      @AuthenticationPrincipal User user) {
        return service.list(callerContextService.resolve(user), status);
    }

    @Operation(summary = "Approve: voids the order (points and stock come back)")
    @PostMapping("/void-requests/{id}/approve")
    public VoidRequestView approve(@PathVariable Integer id, @Valid @RequestBody(required = false) VoidRequestDecision body,
                                   @AuthenticationPrincipal User user) {
        return service.approve(callerContextService.resolve(user), user.getId(), id, body != null ? body.note() : null);
    }

    @Operation(summary = "Reject (a note is required)")
    @PostMapping("/void-requests/{id}/reject")
    public VoidRequestView reject(@PathVariable Integer id, @Valid @RequestBody(required = false) VoidRequestDecision body,
                                  @AuthenticationPrincipal User user) {
        return service.reject(callerContextService.resolve(user), user.getId(), id, body != null ? body.note() : null);
    }
}
