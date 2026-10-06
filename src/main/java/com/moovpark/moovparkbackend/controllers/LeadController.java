package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.AssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.ConvertRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.CreateLeadRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.LogActivityRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.RouteRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.SetFollowUpRequest;
import com.moovpark.moovparkbackend.dto.request.LeadRequests.UpdateStageRequest;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenSecret;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.IntakeTokenStatus;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadDetailResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.LeadResponse;
import com.moovpark.moovparkbackend.dto.response.LeadResponses.WorkloadResponse;
import com.moovpark.moovparkbackend.dto.response.ParentProfileResponses.ParentProfileResponse;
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
import java.util.Map;
import com.fasterxml.jackson.databind.JsonNode;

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

    /**
     * Đặt TRƯỚC {@code /{id}} một cách có chủ đích: Spring ưu tiên path literal hơn
     * template, nhưng để cạnh nhau thì người đọc mới thấy được vì sao "follow-ups"
     * không bị nuốt vào {@code @PathVariable Integer id}.
     */
    @Operation(summary = "[STAFF] Lead đến hạn liên hệ (gồm cả quá hạn) trong N ngày tới")
    @GetMapping("/follow-ups")
    public ResponseEntity<List<LeadResponse>> followUps(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int days) {
        return ResponseEntity.ok(service.listFollowUps(user, days));
    }

    @Operation(summary = "[STAFF] Lead nguội — còn sống, chưa ai hẹn, im lặng quá N ngày")
    @GetMapping("/stale")
    public ResponseEntity<List<LeadResponse>> stale(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "7") int days) {
        return ResponseEntity.ok(service.listStaleLeads(user, days));
    }

    /** Literal đứng trước {@code /{id}} để không bị nuốt vào {@code @PathVariable}. */
    @Operation(summary = "[OWNER] Tải lead hiện tại của từng SALES + pool chưa gán — màn phân bổ")
    @GetMapping("/workload")
    public ResponseEntity<WorkloadResponse> workload(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.workload(user));
    }

    /**
     * Ba endpoint webhook đứng TRƯỚC {@code /{id}} cùng lý do với "follow-ups":
     * để người đọc thấy vì sao "intake-token" không bị nuốt vào {@code @PathVariable}.
     */
    @Operation(summary = "[ROOT OWNER] Webhook intake đã bật chưa + đường dẫn dán vào fanpage/Zalo")
    @GetMapping("/intake-token")
    public ResponseEntity<IntakeTokenStatus> getIntakeToken(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.getIntakeToken(user));
    }

    /**
     * Trả token PLAINTEXT — lần duy nhất nó rời khỏi server. Không có endpoint đọc lại:
     * token là khoá ký HMAC, một đường đọc nghĩa là bất kỳ session staff nào bị chiếm
     * cũng giả mạo được lead từ fanpage. Mất token thì gọi lại endpoint này.
     */
    @Operation(summary = "[ROOT OWNER] Sinh / xoay token webhook — trả bí mật ĐÚNG MỘT LẦN")
    @PostMapping("/intake-token")
    public ResponseEntity<IntakeTokenSecret> rotateIntakeToken(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.rotateIntakeToken(user));
    }

    @Operation(summary = "[ROOT OWNER] Tắt webhook intake")
    @DeleteMapping("/intake-token")
    public ResponseEntity<Void> revokeIntakeToken(@AuthenticationPrincipal User user) {
        service.revokeIntakeToken(user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[STAFF] Chi tiết lead + dòng thời gian stage + nhật ký chăm sóc")
    @GetMapping("/{id}")
    public ResponseEntity<LeadDetailResponse> detail(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        return ResponseEntity.ok(service.getLead(user, id));
    }

    @Operation(summary = "[STAFF] Draft an editable outreach message for an AI HOT/WARM lead")
    @PostMapping("/{id}/ai-message-draft")
    public ResponseEntity<JsonNode> draftMessage(@AuthenticationPrincipal User user,
                                                  @PathVariable Integer id,
                                                  @RequestBody(required = false) Map<String, String> body) {
        return ResponseEntity.ok(service.draftSalesMessage(user, id,
                body == null ? null : body.get("channel")));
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

    @Operation(summary = "[ROOT OWNER] Chuyển lead sang pool của Center/Partner khác")
    @PatchMapping("/{id}/route")
    public ResponseEntity<LeadResponse> route(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody RouteRequest request) {
        return ResponseEntity.ok(service.route(user, id, request));
    }

    @Operation(summary = "[OWNER] Dời nhiều lead sang một SALES (hoặc trả về pool) trong một lượt")
    @PatchMapping("/assign-bulk")
    public ResponseEntity<List<LeadResponse>> assignBulk(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody BulkAssignRequest request) {
        return ResponseEntity.ok(service.bulkAssign(user, request));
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

    /**
     * Trả về cả chi tiết lead: ghi một lần liên hệ có thể tự đẩy stage NEW→CONTACTED
     * và đặt hẹn mới, nên client cần trạng thái mới chứ không chỉ dòng vừa tạo.
     */
    @Operation(summary = "[STAFF] Ghi nhật ký chăm sóc (gọi/Zalo/gặp/ghi chú) + hẹn liên hệ lại")
    @PostMapping("/{id}/activities")
    public ResponseEntity<LeadDetailResponse> logActivity(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @Valid @RequestBody LogActivityRequest request) {
        return ResponseEntity.ok(service.logActivity(user, id, request));
    }

    @Operation(summary = "[STAFF] Đặt / xoá hẹn liên hệ lại (at = null để xoá)")
    @PatchMapping("/{id}/follow-up")
    public ResponseEntity<LeadResponse> setFollowUp(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestBody SetFollowUpRequest request) {
        return ResponseEntity.ok(service.setFollowUp(user, id, request));
    }

    @Operation(summary = "[STAFF] Hồ sơ 360° phụ huynh: học viên, lớp, hoá đơn, lần hỏi trước")
    @GetMapping("/{id}/parent-profile")
    public ResponseEntity<ParentProfileResponse> parentProfile(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id) {
        return ResponseEntity.ok(service.parentProfile(user, id));
    }
}
