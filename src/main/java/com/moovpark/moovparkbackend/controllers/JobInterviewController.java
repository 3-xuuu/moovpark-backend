package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.integration.proguidepass.HybeLiveSessionClient;
import com.moovpark.moovparkbackend.integration.proguidepass.ProGuidePassTokenFactory;
import com.moovpark.moovparkbackend.models.JobInterview;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InterviewStatus;
import com.moovpark.moovparkbackend.services.JobInterviewService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Center đặt lịch + host phòng phỏng vấn video cho ứng viên.
 *
 * <p><b>Host từ trình duyệt admin</b> — mirror AdminBookingController: BE mint
 * token ProGuidePass {@code sub="moovpark:interviewer:<userId>"} cho FE connect
 * SignalR hub, FE gọi {@code CreateSession} → HybeLive sinh code → FE
 * {@code PATCH /room} ghi code về buổi phỏng vấn (set LIVE + mail ứng viên).</p>
 */
@RestController
@RequestMapping("/api/partner/job-posts/{jobPostId}")
@RequiredArgsConstructor
@Tag(name = "Job Interviews", description = "Đặt lịch & phòng phỏng vấn video (HybeLive)")
public class JobInterviewController {

    private final JobInterviewService interviewService;
    private final PartnerService partnerService;
    private final ProGuidePassTokenFactory tokenFactory;
    private final HybeLiveSessionClient hybeLiveClient;

    @Operation(summary = "[STAFF] Mọi buổi phỏng vấn của các hồ sơ thuộc tin này")
    @GetMapping("/interviews")
    public ResponseEntity<List<JobInterview>> listForJobPost(
            @PathVariable Integer jobPostId, @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(interviewService.listForJobPost(jobPostId, getPartnerId(user)));
    }

    @Operation(summary = "[STAFF] Đặt lịch phỏng vấn cho 1 hồ sơ — gửi mail mời ứng viên")
    @PostMapping("/applications/{applicationId}/interviews")
    public ResponseEntity<JobInterview> schedule(
            @PathVariable Integer jobPostId,
            @PathVariable Integer applicationId,
            @Valid @RequestBody ScheduleRequest request,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(interviewService.schedule(
                jobPostId, applicationId, getPartnerId(user),
                request.scheduledAt(), request.durationMinutes(), request.note()));
    }

    @Operation(summary = "[STAFF] Lịch phỏng vấn của 1 hồ sơ")
    @GetMapping("/applications/{applicationId}/interviews")
    public ResponseEntity<List<JobInterview>> listForApplication(
            @PathVariable Integer jobPostId,
            @PathVariable Integer applicationId,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(
                interviewService.listForApplication(jobPostId, applicationId, getPartnerId(user)));
    }

    /**
     * Token để người phỏng vấn làm HOST phòng từ trình duyệt.
     * sub namespaced {@code "moovpark:interviewer:<userId>"} — FE dùng đúng giá trị
     * {@code hostUserId} này khi invoke CreateSession để host-check nhất quán.
     */
    @Operation(summary = "[STAFF] Token ProGuidePass để host phòng phỏng vấn")
    @PostMapping("/interviews/{interviewId}/host-token")
    public ResponseEntity<HostTokenResponse> hostToken(
            @PathVariable Integer jobPostId,
            @PathVariable Integer interviewId,
            @AuthenticationPrincipal User user) {
        // Guard sở hữu trước khi mint token — KHÔNG dùng updateStatus, nó sẽ ghi đè
        // trạng thái LIVE về SCHEDULED khi người phỏng vấn mở lại phòng.
        interviewService.findOwned(interviewId, getPartnerId(user));

        String hostUserId = "moovpark:interviewer:" + user.getId();
        String name = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName() : user.getUsername();
        String token = tokenFactory.mintToken(hostUserId, name, name, user.getEmail());
        return ResponseEntity.ok(new HostTokenResponse(
                token, hybeLiveClient.getBaseUrl(), tokenFactory.getAccessTokenMinutes(),
                hostUserId, name));
    }

    @Operation(summary = "[STAFF] Ghi code phòng vừa tạo → LIVE + mail ứng viên")
    @PatchMapping("/interviews/{interviewId}/room")
    public ResponseEntity<JobInterview> setRoom(
            @PathVariable Integer jobPostId,
            @PathVariable Integer interviewId,
            @RequestBody RoomRequest request,
            @AuthenticationPrincipal User user) {
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("code is required");
        }
        return ResponseEntity.ok(interviewService.markLive(
                interviewId, getPartnerId(user), request.code().trim(), request.deepLink()));
    }

    @Operation(summary = "[STAFF] Đổi trạng thái buổi phỏng vấn")
    @PatchMapping("/interviews/{interviewId}/status")
    public ResponseEntity<JobInterview> updateStatus(
            @PathVariable Integer jobPostId,
            @PathVariable Integer interviewId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal User user) {
        String raw = body == null ? null : body.get("status");
        if (raw == null || raw.isBlank()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("Interview status is required.");
        }
        InterviewStatus status;
        try {
            status = InterviewStatus.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException("Unknown interview status: " + raw);
        }
        return ResponseEntity.ok(interviewService.updateStatus(interviewId, getPartnerId(user), status));
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }

    public record ScheduleRequest(
            @NotNull LocalDateTime scheduledAt,
            Integer durationMinutes,
            String note) {
    }

    public record RoomRequest(String code, String deepLink) {}

    public record HostTokenResponse(
            String accessToken, String hybeLiveBaseUrl, long tokenExpiresMinutes,
            String hostUserId, String hostDisplayName) {
    }
}
