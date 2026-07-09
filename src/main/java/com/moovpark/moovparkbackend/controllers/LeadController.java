package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.LeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Lead pipeline (school-web). Staff-gated: SALES sees own leads, the school
 * owner sees the whole tenant. Path prefix {@code /api/partner/leads} → gated
 * to STAFF_ROLES in Endpoints/SecurityConfig; fine-grained scope in the service.
 */
@RestController
@RequestMapping("/api/partner/leads")
@RequiredArgsConstructor
@Tag(name = "Leads", description = "Phễu tư vấn tuyển sinh — sales lead pipeline")
public class LeadController {

    private final LeadService service;

    @Operation(summary = "[STAFF] Danh sách lead (staff: lead của mình + lead chưa gán; chủ sở hữu: cả phạm vi)")
    @GetMapping
    public ResponseEntity<List<LeadResponse>> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer branchId) {
        return ResponseEntity.ok(service.listLeads(user, branchId));
    }

    @Operation(summary = "[STAFF] Lead chưa ai nhận trong phạm vi")
    @GetMapping("/unassigned")
    public ResponseEntity<List<LeadResponse>> unassigned(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listUnassigned(user));
    }

    @Operation(summary = "[STAFF] Chi tiết lead + dòng thời gian stage")
    @GetMapping("/{id}")
    public ResponseEntity<LeadDetailResponse> detail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        return ResponseEntity.ok(service.getLead(user, id));
    }

    @Operation(summary = "[STAFF] Tạo lead nhập tay")
    @PostMapping
    public ResponseEntity<LeadResponse> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody CreateLeadRequest request) {
        return ResponseEntity.ok(service.create(user, request));
    }

    @Operation(summary = "[STAFF] Kéo-thả đổi stage")
    @PatchMapping("/{id}/stage")
    public ResponseEntity<LeadResponse> updateStage(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody UpdateStageRequest request) {
        return ResponseEntity.ok(service.updateStage(user, id, request));
    }

    @Operation(summary = "[OWNER] Gán / đổi SALES phụ trách")
    @PatchMapping("/{id}/assign")
    public ResponseEntity<LeadResponse> assign(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody AssignRequest request) {
        return ResponseEntity.ok(service.assign(user, id, request));
    }

    @Operation(summary = "[STAFF] Tự nhận một lead chưa gán")
    @PostMapping("/{id}/claim")
    public ResponseEntity<LeadResponse> claim(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        return ResponseEntity.ok(service.claim(user, id));
    }

    @Operation(summary = "[STAFF] Chốt WON — snapshot doanh thu + link học viên (tuỳ chọn)")
    @PostMapping("/{id}/convert")
    public ResponseEntity<LeadResponse> convert(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody ConvertRequest request) {
        return ResponseEntity.ok(service.convert(user, id, request));
    }
}
