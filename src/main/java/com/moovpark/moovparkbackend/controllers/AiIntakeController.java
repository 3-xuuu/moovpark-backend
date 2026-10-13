package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiHandoffRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiLeadResponse;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiTrialBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiTrialBookingResponse;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiPlacementBookingRequest;
import com.moovpark.moovparkbackend.dto.request.AiIntakeRequests.AiPlacementBookingResponse;
import com.moovpark.moovparkbackend.security.AiServiceKeyGuard;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.TrialService;
import com.moovpark.moovparkbackend.services.PlacementTestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AiIntakeController — moovpark-ai-service gọi NGƯỢC về BE (plan AI_SERVICE §8 B2/B3).
 *
 * WHY dưới /api/public nhưng gate service-key (không HMAC per-tenant như webhook fanpage)?
 *   → Cùng lý do {@link AiContextController}: /api/public/** permitAll, server-to-server.
 *     Đã có service-key + partnerId tường minh trong body; HMAC per-tenant thừa vì
 *     caller là service của ta, không phải bên thứ ba.
 *
 * WHY không đi qua PublicLeadController.submit (form public)?
 *   → Form public dedupe/notify/rate-limit theo slug + honeypot cho browser. Luồng AI cần
 *     dedupe 7 ngày theo SĐT + gộp note, và không có browser để honeypot. Tách để hai
 *     luồng không kéo nhau.
 *
 * <p>Chưa có rate-limit nào ở 2 endpoint này (chỉ có dedupe 7 ngày theo SĐT/email ở
 * {@code createLead}, KHÔNG có gì ở {@code handoff}) — service-key rò rỉ có thể bị lạm dụng
 * để spam lead giả / dội thông báo SALES liên tục. Ghi nhận đề xuất, CHƯA làm (Đợt E
 * MỤC 0-A việc 2, xem docs/security/ROLE-FIX-LOG.md).</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/ai")
@Tag(name = "AI Intake", description = "Server-to-server intake from moovpark-ai-service")
public class AiIntakeController {

    private final LeadService leadService;
    private final TrialService trialService;
    private final PlacementTestService placementTestService;
    private final AiServiceKeyGuard serviceKeyGuard;

    @Operation(summary = "AI tool create_lead → lead source AI_CHAT (dedupe 7 ngày theo SĐT).")
    @PostMapping("/leads")
    public ResponseEntity<AiLeadResponse> createLead(
            @Valid @RequestBody AiLeadRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(leadService.submitFromAi(request));
    }

    @Operation(summary = "AI tool book_trial → tạo / cập nhật lead của chat rồi đặt chỗ học thử vào một buổi (cùng transaction).")
    @PostMapping("/trial-bookings")
    public ResponseEntity<AiTrialBookingResponse> bookTrial(
            @Valid @RequestBody AiTrialBookingRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(trialService.bookFromAi(request));
    }

    @Operation(summary = "AI tool schedule_placement_test → tạo / cập nhật lead rồi đặt lịch kiểm tra đầu vào.")
    @PostMapping("/placement-tests")
    public ResponseEntity<AiPlacementBookingResponse> schedulePlacementTest(
            @Valid @RequestBody AiPlacementBookingRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        return ResponseEntity.ok(placementTestService.scheduleFromAi(request));
    }

    @Operation(summary = "AI tool request_handoff → notif SALES + chủ trường.")
    @PostMapping("/handoff")
    public ResponseEntity<Map<String, Object>> handoff(
            @Valid @RequestBody AiHandoffRequest request,
            @RequestHeader(value = "X-AI-Service-Key", required = false) String key) {
        serviceKeyGuard.verify(key);
        leadService.requestAiHandoff(request);
        return ResponseEntity.ok(Map.of("ok", true));
    }
}
