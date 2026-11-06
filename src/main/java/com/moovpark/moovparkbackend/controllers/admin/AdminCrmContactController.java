package com.moovpark.moovparkbackend.controllers.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AddNote;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.AssignOwner;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.BulkTags;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeStage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateContact;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.CreateTask;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SendMessage;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.SetTags;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ChangeConsent;
import com.moovpark.moovparkbackend.dto.request.CrmRequests.ContactFilter;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.BulkTagResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactCounts;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactDetail;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessagePreview;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.RevealedContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TestSent;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.ContactSummary;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.MessageQueued;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.NoteView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.SyncResult;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TaskView;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TaskWithContact;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineItem;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.models.enums.CrmSource;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.services.crm.CrmAccessGuard;
import com.moovpark.moovparkbackend.services.crm.CrmActivityService;
import com.moovpark.moovparkbackend.services.crm.CrmTaskService;
import com.moovpark.moovparkbackend.services.crm.CrmGdprService;
import com.moovpark.moovparkbackend.services.crm.CrmMarkets;
import com.moovpark.moovparkbackend.services.crm.CrmRoutingService;
import com.moovpark.moovparkbackend.services.crm.CrmContactService;
import com.moovpark.moovparkbackend.services.crm.CrmContactSyncService;
import com.moovpark.moovparkbackend.services.crm.CrmMessageService;
import com.moovpark.moovparkbackend.services.crm.CrmRevealService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * CRM email nội bộ — khách, giai đoạn bán, ghi chú, việc, gửi thư 1-1.
 *
 * <p>Cổng URL ({@code Endpoints.CRM_ROUTES}) chỉ cho 3 role hệ thống; ở đây {@code @PreAuthorize} phân nhỏ theo việc:
 * MKT gửi/sửa thông tin, sales mới được đổi giai đoạn bán và giao việc. Phạm vi dữ liệu theo vùng (Phase A):
 * mọi route có id khách đi qua {@link CrmAccessGuard}, ngoài phạm vi trả 404; danh sách và số đếm nhận {@code CrmScope}.</p>
 */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "Khách, giai đoạn bán, ghi chú, gửi thư — nội bộ Moov")
public class AdminCrmContactController {


    private final CrmContactService contactService;
    private final CrmActivityService activityService;
    private final com.moovpark.moovparkbackend.services.crm.CrmProfileService profileService;
    private final CrmTaskService taskService;
    private final CrmMessageService messageService;
    private final CrmRevealService revealService;
    private final CrmContactSyncService syncService;
    private final CrmAccessGuard guard;
    private final CrmRoutingService routingService;
    private final CrmGdprService gdprService;
    private final CrmMarkets markets;

    @Operation(summary = "[CRM] Danh sách khách có lọc, phân trang")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts")
    public ResponseEntity<PageResult<ContactSummary>> list(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) CrmStage stage,
            @RequestParam(required = false) CrmSource source,
            @RequestParam(required = false) Integer ownerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean unassigned,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) Integer minScore,
            @RequestParam(required = false) Integer silentDays,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer createdWithinDays,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String sla,
            @RequestParam(required = false) Boolean inSequence,
            @RequestParam(required = false) Integer sequenceId,
            @RequestParam(defaultValue = "UPDATED") CrmContactService.ContactSort sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction dir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        // "mine" là đường tắt của ownerId = chính mình, để FE khỏi phải biết id người dùng.
        var filter = new ContactFilter(q, stage, source, ownerId, mine, unassigned, province, minScore, silentDays, tag,
                createdWithinDays, countriesOf(country, region), sla, inSequence, sequenceId);
        return ResponseEntity.ok(contactService.search(filter, user.getId(), guard.scopeOf(user), page, size, sort, dir));
    }

    /** Nước chọn trực tiếp, hoặc các nước của một khu vực (APAC, EU...); null khi không lọc. */
    private java.util.Set<String> countriesOf(String country, String region) {
        if (country != null && !country.isBlank()) {
            return java.util.Set.of(country.trim().toUpperCase(java.util.Locale.ROOT));
        }
        if (region != null && !region.isBlank()) {
            var countries = markets.countriesOfRegion(region);
            // Khu vực không tồn tại: trả tập rỗng-không-khớp thay vì bỏ lọc (bỏ lọc sẽ hiện mọi khách khi gõ sai tên khu vực).
            return countries.isEmpty() ? java.util.Set.of("--") : new java.util.HashSet<>(countries);
        }
        return null;
    }

    @Operation(summary = "[CRM] Số khách ở từng tab của danh sách (Mới, Chưa gán, Của tôi, Tất cả)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/counts")
    public ResponseEntity<ContactCounts> counts(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "30") int newWithinDays) {
        return ResponseEntity.ok(contactService.counts(user.getId(), guard.scopeOf(user), Math.max(newWithinDays, 0)));
    }

    @Operation(summary = "[CRM] Khách đến hạn liên hệ lại (mine = chỉ khách của tôi)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/follow-ups")
    public ResponseEntity<PageResult<ContactSummary>> followUps(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "true") boolean mine,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return ResponseEntity.ok(contactService.followUps(mine ? user.getId() : null, guard.scopeOf(user), page, size));
    }

    @Operation(summary = "[SALES] Việc chưa xong của tôi")
    @PreAuthorize(CrmAccess.SALES)
    @GetMapping("/tasks")
    public ResponseEntity<PageResult<TaskWithContact>> myTasks(
            @AuthenticationPrincipal User user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(activityService.openTasks(user.getId(), page, size));
    }

    @Operation(summary = "[CRM] Thêm khách thủ công")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts")
    public ResponseEntity<ContactDetail> create(@Valid @RequestBody CreateContact request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contactService.create(request));
    }

    @Operation(summary = "[GĐ] Chia lại khách chưa có người phụ trách trong phạm vi của mình (tối đa 1.000)")
    // ALL_CRM vì giám đốc marketing cũng dùng nút "Re-route" ở màn Quy tắc vùng; rerouteUnassigned tự chặn người không phải giám đốc/admin.
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/route")
    public ResponseEntity<CrmRoutingService.RouteResult> route(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(routingService.rerouteUnassigned(user, guard.scopeOf(user)));
    }

    /** Lý do xoá do admin nhập; ghi vào nhật ký (không chứa dữ liệu cá nhân của khách). */
    public record EraseRequest(@jakarta.validation.constraints.NotBlank String reason) {
    }

    @Operation(summary = "[ADMIN] Xoá dữ liệu cá nhân của một khách theo yêu cầu GDPR (ẩn danh, giữ khoá chặn nhập lại)")
    @PreAuthorize(CrmAccess.ADMIN)
    @PostMapping("/contacts/{id}/erase")
    public ResponseEntity<CrmGdprService.ErasureResult> erase(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                              @Valid @RequestBody EraseRequest request) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(gdprService.erase(id, request.reason(), user.getId()));
    }

    @Operation(summary = "[ADMIN] Xuất toàn bộ dữ liệu của một khách (JSON, có email/SĐT đầy đủ; ghi nhật ký)")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/contacts/{id}/export.json")
    public ResponseEntity<java.util.Map<String, Object>> exportData(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(gdprService.export(id, user.getId()));
    }

    @Operation(summary = "[CRM] Chi tiết khách")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}")
    public ResponseEntity<ContactDetail> detail(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(contactService.detail(id));
    }

    @Operation(summary = "[CRM] Sửa thông tin liên hệ (JSON merge patch: trường vắng = giữ, null = xoá)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PatchMapping("/contacts/{id}")
    public ResponseEntity<ContactDetail> update(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                @RequestBody JsonNode body) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.patch(id, body));
    }

    @Operation(summary = "[CRM] Đổi trạng thái đồng ý nhận thư marketing (ghi GRANTED chỉ marketing/admin, cần căn cứ)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PatchMapping("/contacts/{id}/consent")
    public ResponseEntity<ContactDetail> changeConsent(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                        @Valid @RequestBody ChangeConsent request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.changeConsent(id, request, user.getId(), CrmAccess.canGrantConsent(user)));
    }

    @Operation(summary = "[CRM] Hiện email và số điện thoại đầy đủ (ghi nhật ký, giới hạn mỗi ngày)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/{id}/reveal")
    public ResponseEntity<RevealedContact> reveal(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        // no-store: thông tin liên hệ đầy đủ không được nằm trong cache của trình duyệt hay proxy.
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(revealService.reveal(id, user.getId()));
    }

    @Operation(summary = "[CRM] Đặt lại toàn bộ tag của khách")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PutMapping("/contacts/{id}/tags")
    public ResponseEntity<ContactDetail> setTags(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                 @Valid @RequestBody SetTags request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.setTags(id, request.tags()));
    }

    @Operation(summary = "[CRM] Thêm hoặc gỡ tag cho nhiều khách đã chọn (tối đa 100)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/bulk-tags")
    public ResponseEntity<BulkTagResult> bulkTags(@AuthenticationPrincipal User user, @Valid @RequestBody BulkTags request) {
        guard.requireAllVisible(request.contactIds(), user);
        return ResponseEntity.ok(new BulkTagResult(
                contactService.bulkTags(request.contactIds(), request.add(), request.remove())));
    }

    @Operation(summary = "[SALES] Đổi giai đoạn bán (LOST bắt buộc có lý do)")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/contacts/{id}/stage")
    public ResponseEntity<ContactDetail> changeStage(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                     @Valid @RequestBody ChangeStage request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.changeStage(id, request, user.getId()));
    }

    @Operation(summary = "[SALES] Gán hoặc bỏ gán người phụ trách")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/contacts/{id}/owner")
    public ResponseEntity<ContactDetail> assignOwner(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                     @RequestBody AssignOwner request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(contactService.assignOwner(id, request, user, guard.scopeOf(user)));
    }

    @Operation(summary = "[CRM] Dòng thời gian: thư, ghi chú, đổi giai đoạn, việc")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}/timeline")
    public ResponseEntity<PageResult<TimelineItem>> timeline(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) java.util.Set<String> kinds) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(activityService.timeline(id, page, size, kinds));
    }

    @Operation(summary = "[CRM] Dòng thời gian theo con trỏ (before = nextBefore của lát trước); mỗi dòng có id, trường cấu trúc, isSystem")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}/timeline/v2")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.CrmResponses.TimelineSlice> timelineV2(
            @AuthenticationPrincipal User user,
            @PathVariable Integer id,
            @RequestParam(required = false) String before,
            @RequestParam(defaultValue = "30") int limit,
            @RequestParam(required = false) java.util.Set<String> kinds) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(activityService.timelineBefore(id, before, limit, kinds));
    }

    @Operation(summary = "[CRM] Khối Focus: việc đáng làm tiếp với khách này")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}/focus")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.CrmResponses.FocusView> focus(
            @AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(profileService.focus(id));
    }

    @Operation(summary = "[CRM] Chiến dịch khách đã nhận")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/contacts/{id}/campaigns")
    public ResponseEntity<java.util.List<com.moovpark.moovparkbackend.dto.response.CrmResponses.CampaignReceived>> campaignsOf(
            @AuthenticationPrincipal User user, @PathVariable Integer id) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(profileService.campaigns(id));
    }

    @Operation(summary = "[CRM] Gợi ý tag theo tiền tố")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping("/tags")
    public ResponseEntity<java.util.List<String>> tags(@RequestParam(required = false, name = "q") String q) {
        return ResponseEntity.ok(profileService.tags(q));
    }

    /**
     * Nguyên văn HTML một thư. CSP {@code sandbox} + {@code default-src 'none'} chặn script, ảnh, font và form kể cả khi
     * bộ lọc HTML sót; web còn đặt trong iframe sandbox. Cache bị tắt vì nội dung thư là dữ liệu khách.
     */
    @Operation(summary = "[CRM] Xem nguyên văn một thư (HTML đã lọc, kèm CSP chặt)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @GetMapping(value = "/messages/{messageId}/html", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> messageHtml(@AuthenticationPrincipal User user, @PathVariable Integer messageId) {
        guard.requireVisibleMessage(messageId, user);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .cacheControl(CacheControl.noStore())
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox")
                .header("X-Content-Type-Options", "nosniff")
                .body(activityService.messageHtml(messageId));
    }

    @Operation(summary = "[CRM] Ghi chú, gồm cuộc gọi/Zalo/họp ghi tay")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/{id}/notes")
    public ResponseEntity<NoteView> addNote(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                            @Valid @RequestBody AddNote request) {
        guard.requireWritable(id, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(activityService.addNote(id, request, user.getId()));
    }

    @Operation(summary = "[SALES] Tạo việc cần làm cho khách")
    @PreAuthorize(CrmAccess.SALES)
    @PostMapping("/contacts/{id}/tasks")
    public ResponseEntity<TaskView> createTask(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                               @Valid @RequestBody CreateTask request) {
        guard.requireWritable(id, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(activityService.createTask(id, request, user.getId()));
    }

    @Operation(summary = "[SALES] Đánh dấu việc đã xong")
    @PreAuthorize(CrmAccess.SALES)
    @PatchMapping("/tasks/{taskId}/done")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.CrmDailyResponses.TaskRow> completeTask(@AuthenticationPrincipal User user, @PathVariable Integer taskId) {
        guard.requireVisibleTask(taskId, user);
        // Phase 2: đi qua CrmTaskService để ghi người hoàn thành và dọn lịch hẹn của khách; trả về dạng TaskRow (đủ trường cũ).
        return ResponseEntity.ok(taskService.done(taskId, user, guard.scopeOf(user)));
    }

    @Operation(summary = "[CRM] Xếp hàng một thư 1-1 (job nền gửi qua Resend)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/{id}/messages")
    public ResponseEntity<MessageQueued> sendMessage(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                     @Valid @RequestBody SendMessage request) {
        guard.requireWritable(id, user);
        // 202: thư mới được xếp hàng, chưa gửi. Trạng thái thật theo dõi qua dòng thời gian.
        try {
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(messageService.queueOneToOne(id, request, user.getId()));
        } catch (org.springframework.dao.DataIntegrityViolationException race) {
            // Hai yêu cầu cùng clientRequestId tới gần như cùng lúc: yêu cầu thua đụng chỉ mục duy nhất; gọi lại để nhận thư cũ.
            if (request.clientRequestId() == null) throw race;
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(messageService.queueOneToOne(id, request, user.getId()));
        }
    }

    @Operation(summary = "[CRM] Huỷ thư 1-1 đang chờ gửi (Hoàn tác 10 giây, thư hẹn giờ); 409 nếu thư đã được giành để gửi")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/messages/{messageId}/cancel")
    public ResponseEntity<Void> cancelMessage(@AuthenticationPrincipal User user, @PathVariable Integer messageId) {
        guard.requireVisibleMessage(messageId, user);
        messageService.cancel(messageId, user.getId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "[CRM] Xem trước thư 1-1 với dữ liệu của khách này (không gửi, không ghi)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/{id}/messages/preview")
    public ResponseEntity<MessagePreview> previewMessage(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                         @Valid @RequestBody SendMessage request) {
        guard.requireVisible(id, user);
        return ResponseEntity.ok(messageService.preview(id, request, user.getId()));
    }

    @Operation(summary = "[CRM] Gửi thử thư 1-1 tới email của chính người bấm (tối đa 20 lần/ngày)")
    @PreAuthorize(CrmAccess.ALL_CRM)
    @PostMapping("/contacts/{id}/messages/test")
    public ResponseEntity<TestSent> sendTestMessage(@AuthenticationPrincipal User user, @PathVariable Integer id,
                                                    @Valid @RequestBody SendMessage request) {
        guard.requireWritable(id, user);
        return ResponseEntity.ok(messageService.sendTest(id, request, user.getId(), user.getEmail()));
    }

    @Operation(summary = "[MKT] Đồng bộ khách từ trung tâm có sẵn và đăng ký tuyển dụng Talent")
    @PreAuthorize(CrmAccess.MARKETING)
    @PostMapping("/sync")
    public ResponseEntity<SyncResult> sync() {
        return ResponseEntity.ok(syncService.syncAll());
    }
}
