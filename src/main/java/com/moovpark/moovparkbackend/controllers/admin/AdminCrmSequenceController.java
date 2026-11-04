package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.CreateSequence;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.EnrollContacts;
import com.moovpark.moovparkbackend.dto.request.CrmSequenceRequests.UpdateSequence;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollResult;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.EnrollmentRow;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceDetail;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceRow;
import com.moovpark.moovparkbackend.dto.response.CrmSequenceResponses.SequenceStats;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmSequenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Chuỗi chăm sóc khách (Phase 7a). Mọi nhân viên CRM xem/tạo được; sửa/archiv do người tạo hoặc admin (service kiểm).
 * Đăng ký khách chỉ sales/admin; danh sách lượt và pause/stop theo phạm vi dữ liệu của người xem.
 */
@RestController
@RequestMapping("/api/admin/crm/sequences")
@RequiredArgsConstructor
@Tag(name = "CRM sequences", description = "Chuỗi chăm sóc khách — bước MANUAL (Phase 7a)")
public class AdminCrmSequenceController {

    private final CrmSequenceService sequenceService;
    private final CrmAccessGuard guard;

    @Operation(summary = "[CRM] Danh sách chuỗi (lọc lưu trữ/q, có phân trang)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping
    public ResponseEntity<PageResult<SequenceRow>> list(@RequestParam(defaultValue = "false") boolean archived,
                                                        @RequestParam(required = false) String q,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(sequenceService.list(archived, q, page, size));
    }

    @Operation(summary = "[CRM] Tạo chuỗi MANUAL (các bước, độ trễ ngày làm việc)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping
    public ResponseEntity<SequenceDetail> create(@AuthenticationPrincipal User user,
                                                 @Valid @RequestBody CreateSequence request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sequenceService.create(request, user));
    }

    @Operation(summary = "Chi tiết chuỗi: các bước và thống kê 30 ngày")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}")
    public ResponseEntity<SequenceDetail> detail(@PathVariable Integer id) {
        return ResponseEntity.ok(sequenceService.detail(id));
    }

    @Operation(summary = "Sửa chuỗi; expectedVersion lệch trả 409 CRM_SEQUENCE_CONFLICT")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PutMapping("/{id}")
    public ResponseEntity<SequenceDetail> update(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                 @Valid @RequestBody UpdateSequence request) {
        return ResponseEntity.ok(sequenceService.update(id, request, user));
    }

    @Operation(summary = "Lưu trữ chuỗi: dừng mọi lượt đang mở, không đăng ký thêm")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/{id}/archive")
    public ResponseEntity<SequenceDetail> archive(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(sequenceService.archive(id, user));
    }

    @Operation(summary = "Nhân bản chuỗi (không chép lượt đăng ký)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/{id}/duplicate")
    public ResponseEntity<SequenceDetail> duplicate(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sequenceService.duplicate(id, user));
    }

    @Operation(summary = "[SALES] Đăng ký tối đa 100 khách, bỏ qua khách trùng/ngoài quyền kèm lý do")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/{id}/enroll")
    public ResponseEntity<EnrollResult> enroll(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                               @Valid @RequestBody EnrollContacts request) {
        return ResponseEntity.ok(sequenceService.enroll(id, request, user));
    }

    @Operation(summary = "Danh sách lượt đăng ký: lọc trạng thái/q/mine, theo phạm vi dữ liệu")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/enrollments")
    public ResponseEntity<PageResult<EnrollmentRow>> enrollments(@AuthenticationPrincipal User user,
                                                                 @PathVariable Integer id,
                                                                 @RequestParam(required = false) CrmSequenceEnrollmentStatus status,
                                                                 @RequestParam(required = false) String q,
                                                                 @RequestParam(defaultValue = "false") boolean mine,
                                                                 @RequestParam(defaultValue = "0") int page,
                                                                 @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(sequenceService.enrollments(id, status, q, mine, user, page, size));
    }

    @Operation(summary = "Thống kê chuỗi theo số ngày gần đây (1..365)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/stats")
    public ResponseEntity<SequenceStats> stats(@PathVariable Integer id,
                                               @RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(sequenceService.stats(id, days));
    }

    @Operation(summary = "Tạm dừng một lượt (owner/người đăng ký/admin)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/enrollments/{enrollmentId}/pause")
    public ResponseEntity<EnrollmentRow> pause(@AuthenticationPrincipal User user,
                                               @PathVariable Long enrollmentId) {
        return ResponseEntity.ok(sequenceService.pause(enrollmentId, user));
    }

    @Operation(summary = "Mở lại một lượt đang tạm dừng")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/enrollments/{enrollmentId}/resume")
    public ResponseEntity<EnrollmentRow> resume(@AuthenticationPrincipal User user,
                                                @PathVariable Long enrollmentId) {
        return ResponseEntity.ok(sequenceService.resume(enrollmentId, user));
    }

    @Operation(summary = "Dừng một lượt (không xoá lịch sử)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/enrollments/{enrollmentId}/stop")
    public ResponseEntity<EnrollmentRow> stop(@AuthenticationPrincipal User user,
                                              @PathVariable Long enrollmentId) {
        return ResponseEntity.ok(sequenceService.stop(enrollmentId, user));
    }
}
