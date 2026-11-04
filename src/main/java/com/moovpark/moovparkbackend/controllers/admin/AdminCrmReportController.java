package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostReasonsReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ResponseTimeReport;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Báo cáo 3 tầng: cùng một endpoint cho sales, giám đốc nước và HQ; khác nhau ở {@code CrmScope} do guard tính. Controller
 * chỉ nhận tham số và gọi service — không tự ghép SQL hay tự quyết định phạm vi.
 */
@RestController
@RequestMapping("/api/admin/crm/reports")
@RequiredArgsConstructor
@Tag(name = "CRM reports", description = "Báo cáo phễu, hoạt động, thời gian phản hồi — nội bộ Moov")
public class AdminCrmReportController {

    private final CrmReportService reportService;
    private final CrmAccessGuard guard;

    @Operation(summary = "Báo cáo phễu: ảnh chụp deal đang mở theo giai đoạn, deal tạo/WON/LOST trong kỳ, tỷ lệ chốt")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/pipeline")
    public ResponseEntity<PipelineReport> pipeline(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country) {
        return ResponseEntity.ok(reportService.pipeline(user, guard.scopeOf(user), from, to, ownerId, country));
    }

    @Operation(summary = "Báo cáo phễu chuyển đổi: cohort deal tạo trong kỳ chạm từng giai đoạn, vòng đời khách hiện tại")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/funnel")
    public ResponseEntity<FunnelReport> funnel(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country) {
        return ResponseEntity.ok(reportService.funnel(user, guard.scopeOf(user), from, to, ownerId, country));
    }

    @Operation(summary = "Báo cáo hoạt động: khách mới, lead, thư, ghi chú, việc, deal; theo sales và theo ngày/tuần/tháng")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/activity")
    public ResponseEntity<ActivityReport> activity(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country,
            @RequestParam(defaultValue = "DAY") String granularity) {
        return ResponseEntity.ok(reportService.activity(user, guard.scopeOf(user), from, to, ownerId, country, granularity));
    }

    @Operation(summary = "Thời gian phản hồi: SLA đạt/vượt hạn, p50/p90 phút, đang chạy/quá hạn, theo sales và nước")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/response-time")
    public ResponseEntity<ResponseTimeReport> responseTime(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country) {
        return ResponseEntity.ok(reportService.responseTime(user, guard.scopeOf(user), from, to, ownerId, country));
    }

    @Operation(summary = "Chiến dịch: gửi/nhận/mở/bấm/trả lời/bounce/khiếu nại/huỷ, theo nước, top và chuỗi kỳ")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/campaigns")
    public ResponseEntity<CampaignReport> campaigns(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) Integer limit,
            @RequestParam(defaultValue = "DAY") String granularity) {
        return ResponseEntity.ok(reportService.campaigns(user, guard.scopeOf(user), from, to, ownerId, country, limit,
                granularity));
    }

    @Operation(summary = "Lý do mất deal: số deal/giá trị/ngày mở trung bình theo lý do, nước và sales; so kỳ trước")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/lost-reasons")
    public ResponseEntity<LostReasonsReport> lostReasons(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(required = false) String country) {
        return ResponseEntity.ok(reportService.lostReasons(user, guard.scopeOf(user), from, to, ownerId, country));
    }
}
