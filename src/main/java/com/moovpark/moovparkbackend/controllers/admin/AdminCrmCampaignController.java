package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.PreviewCampaign;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ResumeSending;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmCampaignReportResponses.RecipientPage;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignPreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.DeliverabilityHealth;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmCampaignReportService;
import com.moovpark.moovparkbackend.services.crm.CrmCampaignService;
import com.moovpark.moovparkbackend.services.crm.CrmDeliverabilityGuard;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Chiến dịch gửi thư hàng loạt. Mọi nhân viên CRM xem được kết quả; chỉ marketing và admin tạo và huỷ
 * (gửi hàng loạt là việc của MKT, đồng thời là thao tác ảnh hưởng uy tín domain nên giữ hẹp).
 */
@RestController
@RequestMapping("/api/admin/crm/campaigns")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Chiến dịch gửi thư hàng loạt")
public class AdminCrmCampaignController {


    private final CrmCampaignService campaignService;
    private final CrmDeliverabilityGuard deliverabilityGuard;
    private final CrmCampaignReportService reportService;
    private final CrmAccessGuard guard;

    @Operation(summary = "[CRM] Danh sách chiến dịch gần đây kèm số liệu")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping
    public ResponseEntity<List<CampaignView>> list() {
        return ResponseEntity.ok(campaignService.list());
    }

    @Operation(summary = "[CRM] Tỷ lệ bounce/khiếu nại 7 ngày và chiến dịch có đang bị tạm dừng không")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/health")
    public ResponseEntity<DeliverabilityHealth> health() {
        return ResponseEntity.ok(deliverabilityGuard.health());
    }

    @Operation(summary = "[ADMIN] Mở lại gửi chiến dịch sau khi cầu dao tạm dừng; bắt buộc ghi lý do (vào nhật ký CRM)")
    @PreAuthorize(CrmAccess.ADMIN)
    @PostMapping("/health/resume")
    public ResponseEntity<DeliverabilityHealth> resume(@AuthenticationPrincipal User user, @Valid @RequestBody ResumeSending request) {
        return ResponseEntity.ok(deliverabilityGuard.resume(user.getId(), request.reason()));
    }

    @Operation(summary = "[CRM] Chi tiết và số liệu một chiến dịch")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}")
    public ResponseEntity<CampaignView> get(@PathVariable Integer id) {
        return ResponseEntity.ok(campaignService.get(id));
    }

    @Operation(summary = "[CRM] Báo cáo một chiến dịch: nhận, chưa nhận và vì sao, theo domain, theo giờ, theo link")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/report")
    public ResponseEntity<CampaignReport> report(@PathVariable Integer id) {
        return ResponseEntity.ok(reportService.report(id));
    }

    @Operation(summary = "[CRM] Người nhận của chiến dịch: lọc theo trạng thái, lý do, domain, tên; gồm cả khách bị loại (EXCLUDED)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/recipients")
    public ResponseEntity<RecipientPage> recipients(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestParam(defaultValue = "ALL") CrmCampaignReportService.RecipientStatus status,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(reportService.recipients(id, status, reason, domain, q, page, size, guard.scopeOf(user)));
    }

    @Operation(summary = "[MKT] Tải CSV người nhận (email đã che), ghi nhật ký CONTACTS_EXPORT")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping(value = "/{id}/recipients.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> recipientsCsv(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestParam(defaultValue = "ALL") CrmCampaignReportService.RecipientStatus status,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String q) {
        String csv = reportService.exportCsv(id, status, reason, domain, q, user.getId(), guard.scopeOf(user));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"campaign-" + id + "-recipients.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(csv);
    }

    @Operation(summary = "[MKT] Xem trước người nhận: bao nhiêu khách đủ điều kiện, bao nhiêu bị loại và vì sao")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/preview")
    public ResponseEntity<CampaignPreview> preview(@AuthenticationPrincipal User user, @Valid @RequestBody PreviewCampaign request) {
        return ResponseEntity.ok(campaignService.preview(request, user.getId(), guard.scopeOf(user)));
    }

    @Operation(summary = "[MKT] Tạo chiến dịch và xếp hàng thư (job nền gửi dần)")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping
    public ResponseEntity<CampaignView> create(@AuthenticationPrincipal User user, @Valid @RequestBody CreateCampaign request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(campaignService.create(request, user.getId(), guard.scopeOf(user)));
    }

    @Operation(summary = "[MKT] Huỷ các thư chưa gửi của chiến dịch")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/cancel")
    public ResponseEntity<CampaignView> cancel(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(campaignService.cancel(id, user.getId()));
    }
}
