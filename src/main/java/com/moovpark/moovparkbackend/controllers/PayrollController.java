package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PayrollRequests.AddItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.GeneratePeriodRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetCompensationRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.SetRenewalCommissionRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.UpdateItemRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.DeductionRuleRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests.PayoutRequest;
import com.moovpark.moovparkbackend.dto.request.PayrollRequests;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.DeductionRuleSuggestion;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.AuditView;
import com.moovpark.moovparkbackend.dto.response.BulkImportResult;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollOverview;
import org.springframework.web.multipart.MultipartFile;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.CompensationView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.ItemView;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodDetail;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PeriodSummary;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyPeriod;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.Payslip;
import com.moovpark.moovparkbackend.dto.response.PayrollResponses.PayrollSubject;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;
import com.moovpark.moovparkbackend.services.PayrollService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Payroll (lương cứng P1). Path prefix {@code /api/partner/payroll} → gated
 * STAFF_ROLES ở SecurityConfig; quản lý (owner/ACCOUNTANT) vs xem-mình-thôi
 * (mọi staff) enforce trong {@link PayrollService} — mirror KpiController.
 */
@RestController
@RequestMapping("/api/partner/payroll")
@RequiredArgsConstructor
@Tag(name = "Payroll", description = "Lương cứng, kỳ lương tháng, phiếu lương")
public class PayrollController {

    private final PayrollService service;

    // --- Hợp đồng lương ---

    // WHY endpoint riêng trong nhóm payroll thay vì để FE ghép danh bạ nhân viên + giáo viên:
    //   danh bạ gác theo quyền quản lý nhân sự (chủ/HR) — kế toán 403 — và không biết đơn vị
    //   nào trả lương cho ai (P4.10). Quyền ở đây là quyền quản lương, service chốt.
    @Operation(summary = "[MANAGER] Người đơn vị đang trả lương — chọn khi ký hợp đồng")
    @GetMapping("/subjects")
    public ResponseEntity<List<PayrollSubject>> payrollSubjects(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.payrollSubjects(user));
    }

    @Operation(summary = "[MANAGER] Ký/điều chỉnh hợp đồng lương cứng của 1 staff")
    @PostMapping("/compensations")
    public ResponseEntity<CompensationView> setCompensation(
            @AuthenticationPrincipal User user, @Valid @RequestBody SetCompensationRequest request) {
        return ResponseEntity.ok(service.setCompensation(user, request));
    }

    @Operation(summary = "[MANAGER] Hợp đồng đang áp dụng của mọi staff")
    @GetMapping("/compensations/current")
    public ResponseEntity<List<CompensationView>> currentCompensations(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.currentCompensations(user));
    }

    @Operation(summary = "[MANAGER] Lịch sử hợp đồng lương của 1 nhân sự/giáo viên")
    @GetMapping("/compensations/{staffId}/history")
    public ResponseEntity<List<CompensationView>> compensationHistory(
            @AuthenticationPrincipal User user, @PathVariable Integer staffId,
            @RequestParam(required = false) PayrollSubjectType subjectType) {
        return ResponseEntity.ok(service.compensationHistory(user, staffId, subjectType));
    }

    // --- Kỳ lương ---

    @Operation(summary = "[MANAGER] % hoa hồng tái tục đang áp dụng")
    @GetMapping("/renewal-commission")
    public ResponseEntity<java.math.BigDecimal> renewalCommissionPercent(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.renewalCommissionPercent(user));
    }

    @Operation(summary = "[MANAGER] Đặt % hoa hồng tái tục cho giáo viên")
    @PutMapping("/renewal-commission")
    public ResponseEntity<java.math.BigDecimal> setRenewalCommissionPercent(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SetRenewalCommissionRequest request) {
        return ResponseEntity.ok(service.setRenewalCommissionPercent(user, request.percent()));
    }

    @Operation(summary = "[MANAGER] Danh sách kỳ lương")
    @GetMapping("/periods")
    public ResponseEntity<List<PeriodSummary>> listPeriods(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listPeriods(user));
    }

    @Operation(summary = "[MANAGER] Tạo kỳ lương tháng (sinh BASE cho toàn staff active) — idempotent")
    @PostMapping("/periods/generate")
    public ResponseEntity<PeriodDetail> generatePeriod(
            @AuthenticationPrincipal User user, @Valid @RequestBody GeneratePeriodRequest request) {
        return ResponseEntity.ok(service.generatePeriod(user, request));
    }

    @Operation(summary = "[MANAGER] Chi tiết 1 kỳ lương — bảng theo staff")
    @GetMapping("/periods/{periodId}")
    public ResponseEntity<PeriodDetail> periodDetail(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @RequestParam(required = false) Integer branchId) {
        return ResponseEntity.ok(service.periodDetail(user, periodId, branchId));
    }

    @Operation(summary = "[MANAGER] Thêm dòng lương (phụ cấp/thưởng/trừ/điều chỉnh)")
    @PostMapping("/periods/{periodId}/items")
    public ResponseEntity<ItemView> addItem(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @Valid @RequestBody AddItemRequest request) {
        return ResponseEntity.ok(service.addItem(user, periodId, request));
    }

    @Operation(summary = "[MANAGER] Sửa dòng nhập tay (chỉ khi kỳ còn DRAFT)")
    @PatchMapping("/periods/{periodId}/items/{itemId}")
    public ResponseEntity<ItemView> updateItem(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId, @PathVariable Integer itemId,
            @RequestBody UpdateItemRequest request) {
        return ResponseEntity.ok(service.updateItem(user, periodId, itemId, request));
    }

    @Operation(summary = "[MANAGER] Nhập số giờ/ngày/tuần thực tế cho nhân viên part-time")
    @PutMapping("/periods/{periodId}/work-units")
    public ResponseEntity<PeriodDetail> setWorkUnits(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @Valid @RequestBody PayrollRequests.SetWorkUnitsRequest request) {
        return ResponseEntity.ok(service.setWorkUnits(user, periodId, request));
    }

    @Operation(summary = "[MANAGER] Nhập hàng loạt phụ cấp/thưởng/trừ từ xlsx — ?commit=false để preview")
    @PostMapping(value = "/periods/{periodId}/items/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BulkImportResult> importItems(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean commit) {
        return ResponseEntity.ok(service.importItems(user, periodId, file, commit));
    }

    @Operation(summary = "[MANAGER] File mẫu nhập hàng loạt")
    @GetMapping(value = "/items/import-template.xlsx")
    public ResponseEntity<byte[]> importTemplate() {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payroll-items-template.xlsx\"")
                .body(service.importTemplateXlsx());
    }

    @Operation(summary = "[MANAGER] Xuất bảng lương kỳ ra xlsx")
    @GetMapping(value = "/periods/{periodId}/export.xlsx")
    public ResponseEntity<byte[]> exportPeriod(@AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payroll-" + periodId + ".xlsx\"")
                .body(service.exportPeriodXlsx(user, periodId));
    }

    @Operation(summary = "[MANAGER] Ghi nhận đã chuyển tiền cho 1 người (kỳ APPROVED)")
    @PostMapping("/periods/{periodId}/payouts")
    public ResponseEntity<PeriodDetail> recordPayout(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId, @Valid @RequestBody PayoutRequest request) {
        return ResponseEntity.ok(service.recordPayout(user, periodId, request));
    }

    @Operation(summary = "[MANAGER] Lịch sử thao tác của kỳ")
    @GetMapping("/periods/{periodId}/audit")
    public ResponseEntity<List<AuditView>> periodAudit(@AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.periodAudit(user, periodId));
    }

    @Operation(summary = "[MANAGER] Quy tắc khấu trừ % lương cứng")
    @GetMapping("/deduction-rules")
    public ResponseEntity<List<DeductionRuleView>> listDeductionRules(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listDeductionRules(user));
    }

    @Operation(summary = "[MANAGER] Gợi ý quy tắc theo quốc gia tenant")
    @GetMapping("/deduction-rules/suggestions")
    public ResponseEntity<List<DeductionRuleSuggestion>> suggestDeductionRules(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.suggestDeductionRules(user));
    }

    @PostMapping("/deduction-rules")
    public ResponseEntity<DeductionRuleView> createDeductionRule(
            @AuthenticationPrincipal User user, @Valid @RequestBody DeductionRuleRequest request) {
        return ResponseEntity.ok(service.createDeductionRule(user, request));
    }

    @PutMapping("/deduction-rules/{ruleId}")
    public ResponseEntity<DeductionRuleView> updateDeductionRule(
            @AuthenticationPrincipal User user, @PathVariable Integer ruleId, @Valid @RequestBody DeductionRuleRequest request) {
        return ResponseEntity.ok(service.updateDeductionRule(user, ruleId, request));
    }

    @DeleteMapping("/deduction-rules/{ruleId}")
    public ResponseEntity<Void> deleteDeductionRule(@AuthenticationPrincipal User user, @PathVariable Integer ruleId) {
        service.deleteDeductionRule(user, ruleId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[MANAGER] Card dashboard: kỳ tháng này + việc đang chờ")
    @GetMapping("/branch-cost")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.PayrollResponses.BranchPayrollCost> branchCost(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.branchCost(user));
    }

    @GetMapping("/overview")
    public ResponseEntity<PayrollOverview> overview(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.overview(user));
    }

    @Operation(summary = "[MANAGER] Xoá dòng lương (chỉ khi kỳ còn DRAFT)")
    @DeleteMapping("/periods/{periodId}/items/{itemId}")
    public ResponseEntity<Void> removeItem(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId, @PathVariable Integer itemId) {
        service.removeItem(user, periodId, itemId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[MANAGER] Khoá kỳ (DRAFT → LOCKED)")
    @PostMapping("/periods/{periodId}/lock")
    public ResponseEntity<PeriodDetail> lockPeriod(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.lockPeriod(user, periodId));
    }

    @Operation(summary = "[MANAGER] Duyệt chi (LOCKED → APPROVED)")
    @PostMapping("/periods/{periodId}/approve")
    public ResponseEntity<PeriodDetail> approvePeriod(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.approvePeriod(user, periodId));
    }

    @Operation(summary = "[MANAGER] Đánh dấu đã chi (APPROVED → PAID)")
    @PostMapping("/periods/{periodId}/mark-paid")
    public ResponseEntity<PeriodDetail> markPaid(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.markPaid(user, periodId));
    }

    // --- Payslip: tự phục vụ (/me/**) ---
    //
    // WHY tách hẳn prefix "/me" thay vì để chung dưới /periods/**: nhóm này mở thêm cho
    // ROLE_TEACHER ở SecurityConfig, còn phần còn lại của payroll vẫn chỉ dành cho
    // STAFF_ROLES. Ranh giới quyền diễn đạt được bằng path — không phải bằng thứ tự
    // matcher trùng nhau, thứ đã gây lỗi ở những nhóm route khác.

    @Operation(summary = "[SELF] Các kỳ lương tôi xem được phiếu")
    @GetMapping("/me/periods")
    public ResponseEntity<List<MyPeriod>> myPeriods(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.myPeriods(user));
    }

    @Operation(summary = "[SELF] Phiếu lương của tôi trong 1 kỳ")
    @GetMapping("/me/periods/{periodId}/payslip")
    public ResponseEntity<Payslip> mySelfPayslip(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.myPayslip(user, periodId));
    }

    @Operation(summary = "[SELF] Phiếu lương của tôi — PDF")
    @GetMapping(value = "/me/periods/{periodId}/payslip.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> mySelfPayslipPdf(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @RequestParam(required = false) String lang) {
        return payslipPdfResponse(service.payslipPdf(user, periodId, null, null, lang), periodId);
    }

    @Operation(summary = "[SELF] Lương đã kiếm trong tháng và phần nhận trước được (giáo viên trả theo buổi)")
    @GetMapping("/me/advance")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyAdvance> myAdvance(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.myAdvance(user));
    }

    @Operation(summary = "[SELF] Xin nhận trước phần lương đã kiếm")
    @PostMapping("/me/advance")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.PayrollResponses.MyAdvance> requestAdvance(
            @AuthenticationPrincipal User user,
            @RequestBody(required = false) com.moovpark.moovparkbackend.dto.request.PayrollRequests.AdvanceRequest request) {
        return ResponseEntity.ok(service.requestAdvance(user, request == null ? null : request.amount()));
    }

    // --- Ứng lương theo buổi: quản lý ---

    @Operation(summary = "[MANAGER] Yêu cầu nhận lương trước của giáo viên")
    @GetMapping("/advances")
    public ResponseEntity<List<com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView>> listAdvances(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(service.listAdvances(user));
    }

    @Operation(summary = "[MANAGER] Ghi nhận đã chuyển khoản khoản ứng")
    @PostMapping("/advances/{advanceId}/paid")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView> markAdvancePaid(
            @AuthenticationPrincipal User user, @PathVariable Integer advanceId,
            @Valid @RequestBody(required = false) com.moovpark.moovparkbackend.dto.request.PayrollRequests.AdvanceDecisionRequest request) {
        return ResponseEntity.ok(service.decideAdvance(user, advanceId, true, request == null ? null : request.note()));
    }

    @Operation(summary = "[MANAGER] Từ chối yêu cầu ứng lương")
    @PostMapping("/advances/{advanceId}/reject")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.PayrollResponses.AdvanceView> rejectAdvance(
            @AuthenticationPrincipal User user, @PathVariable Integer advanceId,
            @Valid @RequestBody(required = false) com.moovpark.moovparkbackend.dto.request.PayrollRequests.AdvanceDecisionRequest request) {
        return ResponseEntity.ok(service.decideAdvance(user, advanceId, false, request == null ? null : request.note()));
    }

    // --- Payslip: quản lý ---

    @Operation(summary = "[STAFF] Phiếu lương của tôi trong 1 kỳ (đường cũ, giữ cho client đã phát hành)")
    @GetMapping("/periods/{periodId}/payslip/me")
    public ResponseEntity<Payslip> myPayslip(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId) {
        return ResponseEntity.ok(service.myPayslip(user, periodId));
    }

    @Operation(summary = "[MANAGER] Phiếu lương của 1 nhân sự/giáo viên trong 1 kỳ")
    @GetMapping("/periods/{periodId}/payslip/{staffId}")
    public ResponseEntity<Payslip> staffPayslip(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId, @PathVariable Integer staffId,
            @RequestParam(required = false) PayrollSubjectType subjectType) {
        return ResponseEntity.ok(service.staffPayslip(user, periodId, staffId, subjectType));
    }

    @Operation(summary = "[STAFF] Phiếu lương của tôi — PDF (đường cũ)")
    @GetMapping(value = "/periods/{periodId}/payslip/me.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> myPayslipPdf(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId,
            @RequestParam(required = false) String lang) {
        return payslipPdfResponse(service.payslipPdf(user, periodId, null, null, lang), periodId);
    }

    @Operation(summary = "[MANAGER] Phiếu lương của 1 nhân sự/giáo viên — PDF")
    @GetMapping(value = "/periods/{periodId}/payslip/{staffId}.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> staffPayslipPdf(
            @AuthenticationPrincipal User user, @PathVariable Integer periodId, @PathVariable Integer staffId,
            @RequestParam(required = false) PayrollSubjectType subjectType,
            @RequestParam(required = false) String lang) {
        return payslipPdfResponse(service.payslipPdf(user, periodId, staffId, subjectType, lang), periodId);
    }

    private ResponseEntity<byte[]> payslipPdfResponse(byte[] pdf, Integer periodId) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"payslip-" + periodId + ".pdf\"")
                .body(pdf);
    }
}
