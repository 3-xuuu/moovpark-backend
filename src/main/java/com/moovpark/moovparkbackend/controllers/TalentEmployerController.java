package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.MoveStageRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.SubmitJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.TalentEmployerRequests.UpgradeRequest;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.EmployerProfile;
import com.moovpark.moovparkbackend.dto.response.TalentEmployerResponses.UpgradeResult;
import com.moovpark.moovparkbackend.security.TalentEmployerPrincipal;
import com.moovpark.moovparkbackend.services.JobApplicationService;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerService;
import com.moovpark.moovparkbackend.services.talent.TalentEmployerUpgradeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Khu nhà tuyển dụng Talent Lite (role TALENT_EMPLOYER, chain riêng trong SecurityConfig).
 *
 * <p>Tin tuyển và hồ sơ đi qua đúng JobPostService / JobApplicationService của MoovOS; luật riêng của Lite (gửi duyệt,
 * hạn mức 3 tin, hiện liên hệ từ NEW, tuyển không tạo tài khoản) nằm trong service theo tenant kind của tổ chức.
 * partnerId lấy từ token, không bao giờ từ request.</p>
 */
@RestController
@RequestMapping("/api/talent/employer")
@RequiredArgsConstructor
@Tag(name = "Talent Employer", description = "Talent Lite: tin tuyển và ứng viên của tổ chức")
public class TalentEmployerController {

    private final TalentEmployerService employerService;
    private final TalentEmployerUpgradeService upgradeService;
    private final JobPostService jobPostService;
    private final com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService metricsService;
    private final com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService homeSlotService;
    private final JobApplicationService jobApplicationService;
    private final com.moovpark.moovparkbackend.services.talent.TalentCenterService parentRequestService;
    private final com.moovpark.moovparkbackend.services.talent.TalentEmployerInterviewService interviewService;

    @Operation(summary = "Hồ sơ tổ chức + hạn mức tin miễn phí")
    @GetMapping("/me")
    public ResponseEntity<EmployerProfile> me(@AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(employerService.me(principal.partnerId()));
    }

    @Operation(summary = "Nâng cấp lên MoovOS giữ nguyên dữ liệu (cùng partner id). Gọi lại trả cùng kết quả",
            description = "Tạo chủ sở hữu MoovOS bằng email của tổ chức, gói Trial chuẩn, gửi mật khẩu tạm qua email. "
                    + "Lỗi TALENT_UPGRADE_EMAIL_IN_USE nếu email đã thuộc một tài khoản MoovOS.")
    @PostMapping("/upgrade")
    public ResponseEntity<UpgradeResult> upgrade(@Valid @RequestBody UpgradeRequest request,
                                                 @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(upgradeService.upgrade(principal.partnerId(), request.ownerName()));
    }

    // ───────────────────────────── Tin tuyển ─────────────────────────────

    @Operation(summary = "Tạo tin (DRAFT)")
    @PostMapping("/job-posts")
    public ResponseEntity<JobPostSummary> create(@Valid @RequestBody CreateJobPostRequest request,
                                                 @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.createJobPost(request, principal.partnerId()));
    }

    @Operation(summary = "Sửa tin. Tin đang chạy / chờ duyệt mà đổi nội dung thì được duyệt lại")
    @PutMapping("/job-posts/{id}")
    public ResponseEntity<JobPostDetail> update(@PathVariable Integer id, @Valid @RequestBody UpdateJobPostRequest request,
                                                @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.updateJobPost(id, request, principal.partnerId()));
    }

    @GetMapping("/job-posts")
    public ResponseEntity<Page<JobPostSummary>> list(Pageable pageable,
                                                     @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.listJobPosts(principal.partnerId(), pageable));
    }

    @GetMapping("/job-posts/{id}")
    public ResponseEntity<JobPostDetail> get(@PathVariable Integer id,
                                             @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.getJobPost(id, principal.partnerId()));
    }

    @Operation(summary = "Gửi tin: vào PENDING_REVIEW, hoặc PUBLISHED ngay nếu đã xác minh và không bị gắn cờ")
    @PostMapping("/job-posts/{id}/submit")
    public ResponseEntity<JobPostDetail> submit(@PathVariable Integer id,
                                                @RequestBody(required = false) SubmitJobPostRequest request,
                                                @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        // Body tuỳ chọn: không gửi hoặc confirmCharge null/false = chưa đồng ý trả Credits cho tin thứ 4 trở đi.
        boolean confirmCharge = request != null && Boolean.TRUE.equals(request.confirmCharge());
        return ResponseEntity.ok(jobPostService.submitJobPost(id, principal.partnerId(), confirmCharge));
    }

    @Operation(summary = "Đẩy tin 7 ngày (100 Credits): tin PUBLISHED lên đầu danh sách công khai, đang đẩy thì cộng nối")
    @PostMapping("/job-posts/{id}/boost")
    public ResponseEntity<JobPostDetail> boost(@PathVariable Integer id,
                                               @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.boostJobPost(id, principal.partnerId()));
    }

    @Operation(summary = "Lượt hiển thị và lượt bấm của các tin trong N ngày gần nhất (mặc định 30)")
    @GetMapping("/job-posts/metrics")
    public ResponseEntity<java.util.List<com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService.PostMetrics>> jobMetrics(
            @RequestParam(defaultValue = "30") int days, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(metricsService.forPartner(principal.partnerId(), days));
    }

    @Operation(summary = "Làm mới tin (20 Credits, 1 lần mỗi ngày): kéo tin tự nhiên lên đầu danh sách")
    @PostMapping("/job-posts/{id}/bump")
    public ResponseEntity<JobPostDetail> bump(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobPostService.bumpJobPost(id, principal.partnerId()));
    }

    @Operation(summary = "Lên trang chủ 7 ngày (300 Credits, đã gồm Đẩy top): còn suất thì chạy ngay, hết suất thì xếp hàng")
    @PostMapping("/job-posts/{id}/home-slot")
    public ResponseEntity<com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService.SlotView> buyHomeSlot(
            @PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(homeSlotService.buy(id, principal.partnerId()));
    }

    @Operation(summary = "Huỷ suất trang chủ đang chờ (chưa trừ Credits)")
    @DeleteMapping("/job-posts/{id}/home-slot")
    public ResponseEntity<Void> cancelHomeSlot(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        homeSlotService.cancelWaiting(id, principal.partnerId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Suất trang chủ của đơn vị: đang chạy, đang chờ (kèm vị trí), số suất còn trống và giá")
    @GetMapping("/home-slots")
    public ResponseEntity<com.moovpark.moovparkbackend.services.talent.TalentHomeSlotService.Overview> homeSlots(
            @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(homeSlotService.overview(principal.partnerId()));
    }

    @PostMapping("/job-posts/{id}/close")
    public ResponseEntity<Void> close(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        jobPostService.closeJobPost(id, principal.partnerId());
        return ResponseEntity.noContent().build();
    }

    // ───────────────────────────── Ứng viên ─────────────────────────────

    @Operation(summary = "Hồ sơ ứng tuyển của một tin — Lite thấy SĐT/email/CV từ vòng NEW")
    @GetMapping("/job-posts/{id}/applications")
    public ResponseEntity<Page<JobApplicationSummary>> applications(@PathVariable Integer id, Pageable pageable,
                                                                    @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(jobApplicationService.listApplications(id, principal.partnerId(), pageable));
    }

    @Operation(summary = "Chuyển vòng (không nhận HIRED — dùng /hire)")
    @PatchMapping("/applications/{id}/stage")
    public ResponseEntity<Void> moveStage(@PathVariable Integer id, @Valid @RequestBody MoveStageRequest request,
                                          @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        Integer jobPostId = jobApplicationService.jobPostIdOf(id);
        jobApplicationService.moveStage(jobPostId, id, principal.partnerId(), request.stage(), request.note());
        interviewService.closeAfterDecision(id, principal.partnerId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Đánh dấu đã tuyển (Lite: không tạo tài khoản, không phí, không ví)")
    @PostMapping("/applications/{id}/hire")
    public ResponseEntity<Void> hire(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        jobApplicationService.markHiredLite(id, principal.partnerId());
        interviewService.closeAfterDecision(id, principal.partnerId());
        return ResponseEntity.noContent().build();
    }

    // ───────────────────────────── Yêu cầu phụ huynh ─────────────────────────────

    @Operation(summary = "Yêu cầu tìm gia sư phụ huynh gửi tới trung tâm (SĐT phụ huynh chỉ hiện cho chủ trung tâm)")
    @GetMapping("/parent-requests")
    public ResponseEntity<?> parentRequests(@RequestParam(defaultValue = "0") @jakarta.validation.constraints.Min(0) int page,
                                            @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(parentRequestService.list(principal.partnerId(), page));
    }

    @Operation(summary = "Nhận yêu cầu: tạo tin nháp điền sẵn từ yêu cầu (body = tin nháp)")
    @PostMapping("/parent-requests/{id}/accept")
    public ResponseEntity<JobPostSummary> acceptParentRequest(@PathVariable Integer id, @Valid @RequestBody CreateJobPostRequest request,
                                                              @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        return ResponseEntity.ok(parentRequestService.accept(id, principal.partnerId(), request));
    }

    @Operation(summary = "Từ chối yêu cầu phụ huynh")
    @PostMapping("/parent-requests/{id}/reject")
    public ResponseEntity<Void> rejectParentRequest(@PathVariable Integer id, @AuthenticationPrincipal TalentEmployerPrincipal principal) {
        parentRequestService.reject(id, principal.partnerId());
        return ResponseEntity.noContent().build();
    }
}
