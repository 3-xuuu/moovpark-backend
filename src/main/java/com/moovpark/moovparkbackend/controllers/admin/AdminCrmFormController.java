package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmFormConfig;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService;
import com.moovpark.moovparkbackend.services.crm.CrmFormThemeService;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService.AttendanceTags;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService.CheckInResult;
import com.moovpark.moovparkbackend.services.crm.CrmFormEventService.EventSettings;
import com.moovpark.moovparkbackend.services.crm.CrmFormResponseService;
import com.moovpark.moovparkbackend.services.crm.CrmFormResponseService.FormBrief;
import com.moovpark.moovparkbackend.services.crm.CrmFormResponseService.SubmissionPage;
import com.moovpark.moovparkbackend.services.crm.CrmFormResponseService.Summary;
import com.moovpark.moovparkbackend.services.crm.CrmQrRenderer;
import com.moovpark.moovparkbackend.services.crm.CrmFormService;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.FormView;
import com.moovpark.moovparkbackend.services.crm.CrmFormService.SaveRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Form công khai của CRM (Phase F). Tạo, sửa, xuất bản, mã QR, tải CSV: admin và marketing. Xem câu trả lời: mọi nhân viên CRM,
 * nhưng sales chỉ thấy câu trả lời của khách trong phạm vi mình (xem {@link CrmFormResponseService}).
 */
@RestController
@RequestMapping("/api/admin/crm/forms")
@RequiredArgsConstructor
@Tag(name = "CRM forms", description = "Tạo và quản lý form công khai của CRM")
public class AdminCrmFormController {

    private final CrmFormService service;
    private final CrmFormResponseService responses;
    private final CrmFormConfig config;
    private final CrmQrRenderer qr;
    private final CrmFormEventService events;
    private final CrmFormThemeService themes;

    @Operation(summary = "[CRM] Danh sách form (không gồm đã lưu trữ)")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping
    public List<FormView> list() {
        return service.list();
    }

    @Operation(summary = "[CRM] Chi tiết một form")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping("/{id}")
    public FormView get(@PathVariable Integer id) {
        return service.get(id);
    }

    @Operation(summary = "[CRM] Tạo form (bản nháp)")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping
    public ResponseEntity<FormView> create(@RequestBody SaveRequest request, @AuthenticationPrincipal User user) {
        return created(service.create(request, user.getId()));
    }

    /** 201 kèm Location cho mọi POST tạo form mới (quy ước REST của dự án), thân vẫn là form như trước nên web không đổi. */
    private static ResponseEntity<FormView> created(FormView view) {
        return ResponseEntity.created(java.net.URI.create("/api/admin/crm/forms/" + view.id())).body(view);
    }

    @Operation(summary = "[CRM] Sửa form; version lệch thì 409")
    @PreAuthorize(CrmAccess.MARKETING)
    @PutMapping("/{id}")
    public FormView update(@PathVariable Integer id, @RequestBody SaveRequest request, @AuthenticationPrincipal User user) {
        return service.update(id, request, user.getId());
    }

    @Operation(summary = "[CRM] Xuất bản form")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/publish")
    public FormView publish(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return service.publish(id, user.getId());
    }

    @Operation(summary = "[CRM] Đóng nhận câu trả lời")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/close")
    public FormView close(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return service.close(id, user.getId());
    }

    @Operation(summary = "[CRM] Mở lại form đã đóng")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/reopen")
    public FormView reopen(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return service.reopen(id, user.getId());
    }

    @Operation(summary = "[CRM] Nhân bản form thành bản nháp mới")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/duplicate")
    public ResponseEntity<FormView> duplicate(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return created(service.duplicate(id, user.getId()));
    }

    @Operation(summary = "[CRM] Xoá bản nháp chưa ai điền, còn lại lưu trữ")
    @PreAuthorize(CrmAccess.MARKETING)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> archiveOrDelete(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        service.archiveOrDelete(id, user.getId());
        return ResponseEntity.noContent().build();
    }

    // ───────────────────────── sự kiện, vé (F2) ─────────────────────────

    @Operation(summary = "[MKT] Cài đặt sự kiện: giờ, địa điểm, số chỗ, danh sách chờ, mốc nhắc")
    @PreAuthorize(CrmAccess.MARKETING)
    @PutMapping("/{id}/event")
    public FormView saveEvent(@PathVariable Integer id, @RequestBody EventSettings settings, @AuthenticationPrincipal User user) {
        events.saveSettings(id, settings, user.getId());
        return service.get(id);
    }

    @Operation(summary = "[MKT] Giao diện riêng của form: logo, ảnh bìa, màu, chân trang (chuỗi rỗng = gỡ)")
    @PreAuthorize(CrmAccess.MARKETING)
    @PutMapping("/{id}/theme")
    public FormView saveTheme(@PathVariable Integer id, @RequestBody CrmFormThemeService.ThemeInput input, @AuthenticationPrincipal User user) {
        themes.save(id, input, user.getId());
        return service.get(id);
    }

    @Operation(summary = "[MKT] Tải ảnh logo hoặc ảnh bìa; trả URL công khai để lưu vào giao diện")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping(value = "/{id}/theme/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public java.util.Map<String, String> uploadThemeImage(@PathVariable Integer id, @RequestParam CrmFormThemeService.ImageKind kind,
                                                          @RequestPart("file") MultipartFile file) {
        return java.util.Map.of("url", themes.upload(id, kind, file));
    }

    @Operation(summary = "[MKT] Huỷ vé; người chờ lâu nhất được đôn lên")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/tickets/{submissionId}/cancel")
    public ResponseEntity<Void> cancelTicket(@PathVariable Integer id, @PathVariable Long submissionId, @AuthenticationPrincipal User user) {
        events.cancelByStaff(id, submissionId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[MKT] Đôn tay một người chờ lên (kể cả khi hết chỗ)")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/tickets/{submissionId}/promote")
    public ResponseEntity<Void> promoteTicket(@PathVariable Integer id, @PathVariable Long submissionId, @AuthenticationPrincipal User user) {
        events.promoteByStaff(id, submissionId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[MKT] Gửi lại thư vé (tối đa một lần mỗi 5 phút cho mỗi vé)")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/tickets/{submissionId}/resend")
    public ResponseEntity<Void> resendTicket(@PathVariable Integer id, @PathVariable Long submissionId, @AuthenticationPrincipal User user) {
        events.resend(id, submissionId, user.getId());
        return ResponseEntity.noContent().build();
    }

    /** Điều người đứng cửa cần: tên sự kiện và số đếm. Không có link online, email hay cài đặt (khác {@code FormView}). */
    public record CheckInBrief(Integer id, String title, String status, long registered, long waitlisted, long attended) {
    }

    @Operation(summary = "[CRM] Tên và số đếm của sự kiện cho màn check-in (mọi vai trò CRM)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/check-in-brief")
    public CheckInBrief checkInBrief(@PathVariable Integer id) {
        FormView f = service.get(id);
        if (f.event() == null) throw new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Form này không phải form sự kiện");
        return new CheckInBrief(f.id(), f.title(), f.status().name(), f.event().registered(), f.event().waitlisted(), f.event().attended());
    }

    /** @param code mã ngắn (gõ tay hoặc nội dung QR) hoặc token đầy đủ của vé. */
    public record CheckInRequest(String code) {
    }

    @Operation(summary = "[CRM] Check-in một vé bằng mã ngắn hoặc nội dung QR; quét lại vẫn 200")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/{id}/check-ins")
    public CheckInResult checkIn(@PathVariable Integer id, @RequestBody CheckInRequest request, @AuthenticationPrincipal User user) {
        return events.checkIn(id, request.code(), user.getId());
    }

    @Operation(summary = "[CRM] Bỏ check-in (quét nhầm)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @DeleteMapping("/{id}/check-ins/{submissionId}")
    public CheckInResult undoCheckIn(@PathVariable Integer id, @PathVariable Long submissionId, @AuthenticationPrincipal User user) {
        return events.undoCheckIn(id, submissionId, user.getId());
    }

    @Operation(summary = "[MKT] Sau sự kiện: gắn tag đã đến / vắng mặt cho khách")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/{id}/attendance-tags")
    public AttendanceTags tagAttendance(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return events.tagAttendance(id, user.getId());
    }

    // ───────────────────────── câu trả lời (F1c) ─────────────────────────

    @Operation(summary = "[CRM] Form có câu trả lời mà tôi xem được (sales: chỉ khách của mình)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/answerable")
    public List<FormBrief> answerable(@AuthenticationPrincipal User user) {
        return responses.answerableForms(user);
    }

    @Operation(summary = "[CRM] Câu trả lời của một form, mới nhất trước (sales: chỉ khách của mình)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/submissions")
    public SubmissionPage submissions(@PathVariable Integer id, @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "25") int size, @AuthenticationPrincipal User user) {
        return responses.page(id, page, size, user);
    }

    @Operation(summary = "[CRM] Tóm tắt theo câu hỏi (sales: chỉ tính khách của mình)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/{id}/summary")
    public Summary summary(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        return responses.summary(id, user);
    }

    @Operation(summary = "[MKT] Tải CSV câu trả lời; email và SĐT che trừ admin; ghi nhật ký")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping(value = "/{id}/submissions.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> csv(@PathVariable Integer id, @AuthenticationPrincipal User user) {
        String body = responses.csv(id, user);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"form-" + id + "-answers.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }

    // ───────────────────────── mã QR (F1c) ─────────────────────────

    @Operation(summary = "[MKT] Mã QR PNG của link form (128-2048 px)")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping(value = "/{id}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qrPng(@PathVariable Integer id, @RequestParam(defaultValue = "1024") int size) {
        FormView form = service.get(id);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"form-" + form.slug() + "-qr.png\"")
                .body(qr.png(config.publicUrl(form.slug()), size));
    }

    @Operation(summary = "[MKT] Mã QR SVG của link form (in khổ lớn không vỡ hạt)")
    @PreAuthorize(CrmAccess.MARKETING)
    @GetMapping(value = "/{id}/qr.svg", produces = "image/svg+xml")
    public ResponseEntity<String> qrSvg(@PathVariable Integer id) {
        FormView form = service.get(id);
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"form-" + form.slug() + "-qr.svg\"")
                .body(qr.svg(config.publicUrl(form.slug())));
    }
}
