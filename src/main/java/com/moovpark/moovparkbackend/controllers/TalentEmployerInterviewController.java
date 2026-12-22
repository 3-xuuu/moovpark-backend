package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.InterviewRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.InterviewRoomRequest;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.EmployerInterview;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.InterviewHostToken;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerInterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Phỏng vấn video của Talent Lite. Phân quyền theo chain {@code /api/talent/employer/**}; partnerId lấy từ token, không bao
 * giờ từ request.
 */
@RestController
@RequestMapping("/api/talent/employer")
@RequiredArgsConstructor
@Tag(name = "Talent Employer Interviews", description = "Talent Lite: hẹn, dời, hủy và mở phòng phỏng vấn video")
public class TalentEmployerInterviewController {

    private final TalentEmployerInterviewService interviews;

    @Operation(summary = "Lịch phỏng vấn của tổ chức (90 ngày gần đây và các buổi sắp tới)")
    @GetMapping("/interviews")
    public ResponseEntity<List<EmployerInterview>> list(@AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.list(principal.partnerId()));
    }

    @Operation(summary = "Hẹn phỏng vấn, gửi thư mời ứng viên",
            description = "Lỗi: TALENT_INTERVIEW_TIME_INVALID, TALENT_INTERVIEW_EXISTS, TALENT_APPLICATION_CLOSED.")
    @PostMapping("/applications/{applicationId}/interviews")
    public ResponseEntity<EmployerInterview> schedule(@PathVariable Integer applicationId,
                                                      @Valid @RequestBody InterviewRequest request,
                                                      @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.schedule(applicationId, principal.partnerId(), request));
    }

    @Operation(summary = "Dời lịch, báo ứng viên giờ mới")
    @PutMapping("/interviews/{id}")
    public ResponseEntity<EmployerInterview> reschedule(@PathVariable Integer id, @Valid @RequestBody InterviewRequest request,
                                                        @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.reschedule(id, principal.partnerId(), request));
    }

    @Operation(summary = "Hủy buổi phỏng vấn, báo ứng viên")
    @PostMapping("/interviews/{id}/cancel")
    public ResponseEntity<EmployerInterview> cancel(@PathVariable Integer id,
                                                    @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.cancel(id, principal.partnerId()));
    }

    @Operation(summary = "Kết thúc buổi phỏng vấn")
    @PostMapping("/interviews/{id}/complete")
    public ResponseEntity<EmployerInterview> complete(@PathVariable Integer id,
                                                      @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.complete(id, principal.partnerId()));
    }

    @Operation(summary = "Token để làm chủ phòng phỏng vấn")
    @PostMapping("/interviews/{id}/host-token")
    public ResponseEntity<InterviewHostToken> hostToken(@PathVariable Integer id,
                                                        @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.hostToken(id, principal.partnerId()));
    }

    @Operation(summary = "Ghi mã phòng vừa tạo, chuyển LIVE và gửi email mời ứng viên vào phòng")
    @PatchMapping("/interviews/{id}/room")
    public ResponseEntity<EmployerInterview> openRoom(@PathVariable Integer id, @Valid @RequestBody InterviewRoomRequest request,
                                                      @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(interviews.openRoom(id, principal.partnerId(), request.code()));
    }
}
