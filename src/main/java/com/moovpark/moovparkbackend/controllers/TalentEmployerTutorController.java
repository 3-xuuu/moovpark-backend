package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.ContactStatus;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.ContactView;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.InviteResult;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.talent.TalentTutorOutreachService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Nhà tuyển dụng Lite với gia sư công khai (role TALENT_EMPLOYER, chain /api/talent/employer/**). partnerId lấy từ token.
 */
@RestController
@RequestMapping("/api/talent/employer/tutors")
@RequiredArgsConstructor
@Validated
@Tag(name = "Talent Employer Tutors", description = "Talent Lite: mở liên hệ và mời ứng tuyển gia sư công khai")
public class TalentEmployerTutorController {

    private final TalentTutorOutreachService outreach;

    public record UnlockRequest(Boolean confirmCharge) {}

    public record InviteRequest(@NotNull Integer jobPostId) {}

    @Operation(summary = "Lời mời tổ chức đã gửi cho gia sư, mới nhất trước")
    @GetMapping("/invites")
    public ResponseEntity<org.springframework.data.domain.Page<com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.SentInvite>> sent(
            @AuthenticationPrincipal TalentEmployerPrincipal principal, org.springframework.data.domain.Pageable pageable) {
        return ResponseEntity.ok(outreach.sentInvites(principal.partnerId(), pageable));
    }

    @Operation(summary = "Trạng thái mở liên hệ của một gia sư với tổ chức này; có liên hệ nếu đã mở")
    @GetMapping("/{slug}/contact")
    public ResponseEntity<ContactStatus> status(@PathVariable @Size(max = 80) String slug,
                                                @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(outreach.status(principal.partnerId(), slug));
    }

    @Operation(summary = "Mở liên hệ: 20 Credits một lần cho mỗi gia sư (miễn phí nếu gia sư đã ứng tuyển). Gọi lại không trừ thêm")
    @PostMapping("/{slug}/unlock")
    public ResponseEntity<ContactView> unlock(@PathVariable @Size(max = 80) String slug,
                                              @RequestBody(required = false) UnlockRequest request,
                                              @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        boolean confirm = request != null && Boolean.TRUE.equals(request.confirmCharge());
        return ResponseEntity.ok(outreach.unlock(principal.partnerId(), slug, confirm));
    }

    @Operation(summary = "Mời gia sư ứng tuyển một tin PUBLISHED của tổ chức (miễn phí, có giới hạn mỗi ngày)")
    @PostMapping("/{slug}/invite")
    public ResponseEntity<InviteResult> invite(@PathVariable @Size(max = 80) String slug,
                                               @Valid @RequestBody InviteRequest request,
                                               @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(outreach.invite(principal.partnerId(), slug, request.jobPostId()));
    }
}
