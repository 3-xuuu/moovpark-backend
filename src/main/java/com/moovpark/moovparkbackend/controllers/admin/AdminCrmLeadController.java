package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmAssignmentService;
import com.moovpark.moovparkbackend.services.crm.CrmAssignmentService.LeadState;
import com.moovpark.moovparkbackend.services.crm.CrmLeadBoardService;
import com.moovpark.moovparkbackend.services.crm.CrmNotificationService;
import com.moovpark.moovparkbackend.services.crm.CrmUserSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

/**
 * Phase L: nhận / từ chối / chuyển lead, Điều phối lead, thông báo và cài đặt vắng mặt.
 *
 * <p>Nhận và từ chối KHÔNG qua {@code guard.requireWritable}: người được giao là người duy nhất làm được, và service tự
 * trả 404 cho người khác. Chuyển, giao, thu hồi kiểm quyền ở service (người phụ trách hoặc giám đốc của nước khách).</p>
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Nhận / từ chối / chuyển lead, điều phối lead, thông báo")
public class AdminCrmLeadController {

    private final CrmAssignmentService assignmentService;
    private final CrmLeadBoardService boardService;
    private final CrmNotificationService notificationService;
    private final CrmUserSettingsService settingsService;
    private final CrmAccessGuard guard;

    public record DeclineRequest(@NotBlank String reasonCode, String reasonText) {
    }

    public record TransferRequest(Integer toUserId, String note) {
    }

    public record AssignRequest(@NotNull Integer toUserId) {
    }

    public record ReadRequest(List<Long> ids) {
    }

    public record BulkAssignRequest(@jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max = 100) List<Integer> contactIds,
                                    @NotNull Integer toUserId) {
    }

    @Operation(summary = "[SALES] Nhận lead được giao")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/accept")
    public ResponseEntity<LeadState> accept(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        return ResponseEntity.ok(assignmentService.accept(id, user));
    }

    @Operation(summary = "[SALES] Từ chối lead được giao (kèm lý do)")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/decline")
    public ResponseEntity<LeadState> decline(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                             @Valid @RequestBody DeclineRequest request) {
        return ResponseEntity.ok(assignmentService.decline(id, user, request.reasonCode(), request.reasonText()));
    }

    @Operation(summary = "[SALES] Chuyển lead cho sales cùng nước; toUserId trống = trả về để chia lại")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/transfer")
    public ResponseEntity<LeadState> transfer(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                              @RequestBody TransferRequest request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(assignmentService.transfer(id, user, guard.scopeOf(user), request.toUserId(), request.note()));
    }

    @Operation(summary = "[GĐ] Giao lead cho một sales")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/assign")
    public ResponseEntity<LeadState> assign(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                            @Valid @RequestBody AssignRequest request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(assignmentService.assign(id, user, guard.scopeOf(user), request.toUserId()));
    }

    @Operation(summary = "[GĐ] Giao nhiều lead (tối đa 100) cho một sales; một lead sai quyền thì cả lô không đổi")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/leads/assign-bulk")
    public ResponseEntity<List<LeadState>> assignBulk(@AuthenticationPrincipal User user, @Valid @RequestBody BulkAssignRequest request) {
        guard.requireAllVisible(request.contactIds(), user);
        return ResponseEntity.ok(assignmentService.assignAll(request.contactIds(), user, guard.scopeOf(user), request.toUserId()));
    }

    @Operation(summary = "[GĐ] Thu hồi lead về kho chưa gán của nước")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/reclaim")
    public ResponseEntity<LeadState> reclaim(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(assignmentService.reclaim(id, user, guard.scopeOf(user)));
    }

    @Operation(summary = "[SALES] Sales có thể nhận lead này (số việc mở, vắng mặt, ngôn ngữ)")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/contacts/{id}/transfer-candidates")
    public List<CrmLeadBoardService.Candidate> candidates(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireWritable(id, user);
        return boardService.candidates(id, user, guard.scopeOf(user));
    }

    @Operation(summary = "[SALES] Nhật ký gán/chuyển lead (giám đốc thấy cả nước, sales thấy phần của mình)")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/assignments")
    public Page<CrmLeadBoardService.AssignmentRow> assignments(@AuthenticationPrincipal User user,
                                                                @RequestParam(required = false) Integer contactId,
                                                                @RequestParam(required = false) String country,
                                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        if (contactId != null) {
            guard.requireVisible(contactId, user);
        }
        return boardService.assignments(user.getId(), guard.scopeOf(user), contactId, country, from, to, page, size);
    }

    @Operation(summary = "[GĐ] Điều phối lead: số liệu, bảng theo sales, hàng chờ")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/leads/board")
    public CrmLeadBoardService.Board board(@AuthenticationPrincipal User user,
                                           @RequestParam(required = false) String country,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return boardService.board(guard.scopeOf(user), country, from, to);
    }

    @Operation(summary = "[CRM] Thông báo của tôi (kèm số chưa đọc)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/notifications")
    public CrmNotificationService.Page notifications(@AuthenticationPrincipal User user,
                                                     @RequestParam(defaultValue = "0") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return notificationService.list(user.getId(), page, size);
    }

    @Operation(summary = "[CRM] Đánh dấu đã đọc (ids trống = đọc hết)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/notifications/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal User user, @RequestBody(required = false) ReadRequest request) {
        notificationService.markRead(user.getId(), request == null ? null : request.ids());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Cài đặt của tôi: vắng mặt, ngôn ngữ")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/settings/me")
    public CrmUserSettingsService.View mySettings(@AuthenticationPrincipal User user) {
        return settingsService.get(user.getId());
    }

    @Operation(summary = "[CRM] Lưu cài đặt của tôi (ghi đè toàn bộ)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PutMapping("/settings/me")
    public CrmUserSettingsService.View saveMySettings(@AuthenticationPrincipal User user,
                                                      @RequestBody CrmUserSettingsService.Update request) {
        return settingsService.update(user.getId(), request);
    }

    @Operation(summary = "[CRM] Xem trước chữ ký thư từ giá trị đang gõ (chưa lưu)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/settings/me/signature-preview")
    public CrmUserSettingsService.SignaturePreview previewSignature(@AuthenticationPrincipal User user,
                                                                    @RequestBody CrmUserSettingsService.SignatureDraft draft) {
        return settingsService.signaturePreview(user.getId(), draft);
    }
}
