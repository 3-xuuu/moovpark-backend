package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.ActivityResult;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Agenda;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Summary;
import com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.TaskRow;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmAgendaService;
import com.moovpark.moovparkbackend.services.crm.CrmInboxService;
import com.moovpark.moovparkbackend.services.crm.CrmRelatedService;
import com.moovpark.moovparkbackend.services.crm.CrmTaskService;
import com.moovpark.moovparkbackend.services.crm.CrmTaskService.LogActivity;
import com.moovpark.moovparkbackend.services.crm.CrmTaskService.NextStep;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * Việc hằng ngày của sales (Phase 2): Hôm nay, việc, log nhanh. Hộp thư và soạn thư nằm ở controller riêng.
 *
 * <p>{@code GET /tasks/search} là bản mới của {@code GET /tasks}: bản cũ giữ nguyên dạng trả về ({@code taskId}) cho màn
 * đang chạy; bản mới trả {@code id} cùng loại, nguồn và trạng thái xong.</p>
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Việc hằng ngày, Hôm nay, log nhanh")
public class AdminCrmDailyController {

    private final CrmTaskService taskService;
    private final CrmAgendaService agendaService;
    private final CrmAccessGuard guard;
    private final CrmInboxService inboxService;
    private final CrmRelatedService relatedService;
    private final com.moovpark.moovparkbackend.services.crm.CrmMessageService messageService;

    public record PatchTaskRequest(@Size(max = 255) String title, LocalDateTime dueAt, CrmTaskType type) {
    }

    public record NextStepRequest(CrmTaskType type, @Size(max = 255) String title, @NotNull LocalDateTime dueAt) {
    }

    public record LogActivityRequest(@NotNull CrmNoteType type, @NotBlank @Size(max = 5000) String content,
                                     @Size(max = 30) String outcome, @Min(0) @Max(86_400) Integer durationSeconds,
                                     LocalDateTime occurredAt, @Size(max = 64) String clientRequestId, @Valid NextStepRequest nextStep) {
    }

    @Operation(summary = "[SALES] Việc có lọc: scope=mine|country, status=open|done|all, type, khoảng hạn")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/tasks/search")
    public PageResult<TaskRow> search(@AuthenticationPrincipal User user,
                                      @RequestParam(defaultValue = "mine") String scope,
                                      @RequestParam(defaultValue = "open") String status,
                                      @RequestParam(required = false) CrmTaskType type,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueFrom,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueTo,
                                      @RequestParam(required = false) String country,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "50") int size) {
        return taskService.list(user, guard.scopeOf(user), scope, status, type, dueFrom, dueTo, country, page, size);
    }

    @Operation(summary = "[SALES] Sửa tiêu đề, hạn hoặc loại của việc")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/tasks/{taskId}")
    public TaskRow patchTask(@AuthenticationPrincipal User user, @PathVariable Integer taskId, @Valid @RequestBody PatchTaskRequest request) {
        guard.requireVisibleTask(taskId, user);
        return taskService.patch(taskId, user, guard.scopeOf(user), request.title(), request.dueAt(), request.type());
    }

    @Operation(summary = "[SALES] Mở lại việc đã xong (nút Hoàn tác)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/tasks/{taskId}/reopen")
    public TaskRow reopenTask(@AuthenticationPrincipal User user, @PathVariable Integer taskId) {
        guard.requireVisibleTask(taskId, user);
        return taskService.reopen(taskId, user, guard.scopeOf(user));
    }

    @Operation(summary = "[SALES] Xoá việc")
    @PreAuthorize(CrmAccess.SALES)
    @DeleteMapping("/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@AuthenticationPrincipal User user, @PathVariable Integer taskId) {
        guard.requireVisibleTask(taskId, user);
        taskService.delete(taskId, user, guard.scopeOf(user));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[SALES] Log nhanh: ghi cuộc gọi/Zalo/họp/ghi chú kèm bước tiếp theo trong một lần")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/activities")
    public ResponseEntity<ActivityResult> logActivity(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                      @Valid @RequestBody LogActivityRequest request) {
        guard.requireWritable(id, user);
        NextStep next = request.nextStep() == null ? null
                : new NextStep(request.nextStep().type(), request.nextStep().title(), request.nextStep().dueAt());
        LogActivity command = new LogActivity(request.type(), request.content(), request.outcome(),
                request.durationSeconds(), request.occurredAt(), request.clientRequestId(), next);
        ActivityResult result;
        try {
            result = taskService.logActivity(id, command, user);
        } catch (org.springframework.dao.DataIntegrityViolationException race) {
            // Hai yêu cầu cùng clientRequestId tới gần như cùng lúc: yêu cầu thua đụng chỉ mục duy nhất. Gọi lại một lần, lần này
            // sẽ thấy ghi chú của yêu cầu thắng và trả kết quả cũ thay vì lỗi 500.
            if (request.clientRequestId() == null) throw race;
            result = taskService.logActivity(id, command, user);
        }
        // Gửi lại cùng clientRequestId trả 200 với kết quả cũ, không phải 201: không có gì mới được tạo.
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
    }

    @Operation(summary = "[SALES] Hôm nay: quá hạn / hôm nay / sắp tới theo múi giờ của tôi, và lead chờ nhận")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/agenda")
    public Agenda agenda(@AuthenticationPrincipal User user,
                         @RequestParam(defaultValue = "mine") String scope,
                         @RequestParam(required = false) String country,
                         @RequestParam(defaultValue = "7") int days) {
        return agendaService.agenda(user, guard.scopeOf(user), scope, country, days);
    }

    @Operation(summary = "[SALES] Hộp thư: thư khách gửi tới. scope=mine|country, status=open|done|all")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/inbox")
    public PageResult<CrmInboxService.InboxRow> inbox(@AuthenticationPrincipal User user,
                                                      @RequestParam(defaultValue = "mine") String scope,
                                                      @RequestParam(required = false) String country,
                                                      @RequestParam(defaultValue = "open") String status,
                                                      @RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "30") int size) {
        return inboxService.list(user, guard.scopeOf(user), scope, country, status, page, size);
    }

    @Operation(summary = "[SALES] Đánh dấu thư đã đọc (mở xem)")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/messages/{messageId}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal User user, @PathVariable Integer messageId) {
        guard.requireVisibleMessage(messageId, user);
        inboxService.markRead(messageId, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[SALES] Đánh dấu thư đã xử lý xong (đóng cả việc Trả lời khách)")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/messages/{messageId}/done")
    public ResponseEntity<Void> markDone(@AuthenticationPrincipal User user, @PathVariable Integer messageId) {
        guard.requireVisibleMessage(messageId, user);
        inboxService.markDone(messageId, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[SALES] Hoàn tác 'xong': thư về lại cần xử lý")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/messages/{messageId}/reopen")
    public ResponseEntity<Void> reopenMessage(@AuthenticationPrincipal User user, @PathVariable Integer messageId) {
        guard.requireVisibleMessage(messageId, user);
        inboxService.reopen(messageId, user);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Việc mở, ghi chú và thư gần đây của một khách")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}/related")
    public com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.Related related(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        return relatedService.related(id);
    }

    @Operation(summary = "[CRM] Khách trùng theo email hoặc SĐT (chỉ khách tôi xem được)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/duplicates")
    public java.util.List<com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.DuplicateMatch> duplicates(
            @AuthenticationPrincipal User user, @RequestParam(required = false) String email,
            @RequestParam(required = false) String phone, @RequestParam(required = false) String country) {
        return relatedService.duplicates(guard.scopeOf(user), email, phone, country);
    }

    @Operation(summary = "[CRM] Thư 1-1 của tôi đang chờ gửi (hoàn tác, hẹn giờ), kèm nút huỷ")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/messages/scheduled")
    public java.util.List<com.moovpark.moovparkbackend.services.crm.CrmMessageService.ScheduledMail> scheduledMail(@AuthenticationPrincipal User user) {
        return messageService.scheduled(user.getId());
    }

    @Operation(summary = "[CRM] Số liệu cho badge menu và thanh đầu trang (một câu SQL)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/summary")
    public Summary summary(@AuthenticationPrincipal User user) {
        return agendaService.summary(user, guard.scopeOf(user));
    }
}
