package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * NotificationController — Push notification management via OneSignal (web + app).
 *
 * <h3>Audience tag convention:</h3>
 * <ul>
 *   <li><b>[APP]</b>  — chỉ mobile app (Flutter) gọi</li>
 *   <li><b>[WEB]</b>  — chỉ web portal (Next.js) gọi</li>
 *   <li><b>[BOTH]</b> — cả app và web đều gọi</li>
 * </ul>
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
@Tag(name = "Notifications", description = "Push notification via OneSignal — [WEB] send/manage, [APP] list for parent")
public class NotificationController {

    private final NotificationService notificationService;
    private final ClassRepository classRepository;
    private final CallerContextService callerContextService;
    private final DelegationGuard delegationGuard;

    // ──────────────────── Helper: phạm vi từ CallerContext ────────────────────

    /**
     * Root tenant của caller. Tham số {@code partnerId} client gửi KHÔNG phải phạm vi
     * (ROLE-AUDIT H11-R2, P0-1: trước đây nhân viên rơi xuống {@code fallback} = giá trị client).
     * <ul>
     *   <li>Tenant persona / TEACHER → {@code ctx.rootId()} (teacher: Teacher.rootTenantId — khớp tag
     *       OneSignal và topic STOMP).</li>
     *   <li>PARENT → không có tenant; thông báo là broadcast theo root của CON. Client chọn
     *       tenant qua {@code partnerId}; server chỉ chấp nhận nếu đó là root của một đứa con
     *       (phụ huynh có con ở nhiều trung tâm). Không gửi → root của con đầu tiên.</li>
     * </ul>
     */
    private Integer rootTenantOf(CallerContext ctx, Integer requestedPartnerId) {
        if (!ctx.isParent()) {
            return ctx.rootId();
        }
        List<Integer> roots = callerContextService.tenantsOfChildren(ctx);
        if (roots.isEmpty()) {
            throw new ForbiddenException("The parent has no students to receive notifications.");
        }
        if (requestedPartnerId == null) return roots.get(0);
        if (!roots.contains(requestedPartnerId)) {
            throw new ForbiddenException("This center has none of your students.");
        }
        return requestedPartnerId;
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Send push notification to Teacher or Parent group")
    // WHY CENTER/COMPLEX/ACADEMIC + PARTNER (P7): root admin + học vụ gửi broadcast
    // toàn tenant như cũ. PARTNER (zone) được uỷ quyền MANAGE_NOTIFICATIONS thì gửi
    // được cho một lớp HOẶC cả chi nhánh (P4.9) — không bao giờ tràn ra ngoài chi nhánh.
    // RECEPTION/SALES không cần quyền này.
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'ACADEMIC', 'PARTNER')")
    @PostMapping("/api/notifications/send")
    public ResponseEntity<SendResult> send(
            @Valid @RequestBody SendNotificationRequest request,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        Integer branchId = ctx.branchId();

        // P4.9 (docs/ROLE_FUNCTION_MAP.md §11.11) — branchId trên thông báo = chi nhánh ĐÍCH:
        //   - Người gửi ở chi nhánh: luôn là chi nhánh của họ; classId null = cả chi nhánh.
        //   - Root: chọn gửi riêng một chi nhánh qua request.branchId (null = cả chuỗi).
        // Người nhận của cả chi nhánh do NotificationServiceImpl tự tính (push theo danh sách
        //   người, lọc in-app theo chi nhánh của người xem) — không dựa vào tag/topic của root.
        if (branchId != null) {
            delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_NOTIFICATIONS);
        } else if (request.branchId() != null) {
            if (!ctx.visibleBranchIds().contains(request.branchId())) {
                throw new ForbiddenException("The branch does not belong to this center.");
            }
            branchId = request.branchId();
        }
        if (branchId != null && request.classId() != null) {
            assertClassInZone(request.classId(), branchId);
        }

        return ResponseEntity.ok(notificationService.send(request, rootTenantId, branchId));
    }

    /**
     * Đảm bảo {@code classId} thuộc về zone {@code zoneId}.
     * WHY validate server-side: chống zone craft classId của zone khác để gửi
     * notif "mượn" audience lớp ngoài phạm vi (IDOR).
     */
    private void assertClassInZone(Integer classId, Integer zoneId) {
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("Class does not exist."));
        if (clazz.getPartnerId() != zoneId) {
            throw new BusinessException("The selected class does not belong to your branch.");
        }
    }

    /** @deprecated Use paginated GET /api/notifications. */
    @Deprecated
    @Operation(summary = "[WEB-LEGACY/APP] List notifications unpaginated")
    @GetMapping("/api/notifications/all")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<NotificationSummary>> listLegacy(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(required = false) String type,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        // WHY pass userId xuống service: client mobile + teacher-web cần biết
        // notification nào "đã đọc" để render UI dot/badge. user có thể null
        // nếu unauthenticated context — service handle gracefully.
        Integer userId = user != null ? user.getId() : null;
        return ResponseEntity.ok(notificationService.getNotifications(ctx, rootTenantId, type, userId));
    }

    @Operation(summary = "[WEB] Page notifications + search")
    @GetMapping("/api/notifications")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<Page<NotificationSummary>> page(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(notificationService.pageNotifications(ctx, rootTenantId, type, search, pageable));
    }

    /**
     * WHY tách dropdown endpoint: trả về payload gọn (id + name) cho UI select2/dropdown.
     * Course/Class controller full trả nhiều relationship không cần thiết.
     *
     * <p>WHY promote rootTenantId (V20260516): Notification UI gio o root
     * tenant (CENTER/COMPLEX admin) → cau hinh target = "course/class nao
     * trong toan Complex". CourseRepository.findByPartnerId + ClassRepository
     * .findByPartnerId da auto-expand `partnerId OR partner.parentId` →
     * pass rootTenantId se tra ve TAT CA course/class cua moi zone con +
     * root-direct. Dung ngu nghia "broadcast trong toan tenant".</p>
     */
    // NOTE: dropdown "courses" theo notification đã GỠ — gửi thông báo giờ chỉ
    // theo class. Schedule form chuyển sang GET /api/academic/courses (zone-scoped,
    // KHÔNG promote-to-root) để tránh leak course chuỗi. Xem AcademicController.

    @Operation(summary = "[WEB] List classes for dropdown (id + className)")
    @GetMapping("/api/notifications/classes")
    public ResponseEntity<List<Map<String, Object>>> listClasses(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        // P7: zone CHỈ thấy lớp của CHÍNH mình (chống chọn lớp zone khác để gửi).
        //   root vẫn thấy cả chuỗi (broadcast theo class toàn tenant như cũ).
        //   findByPartnerId(zoneId) = WHERE partnerId=zone OR partner.parentId=zone
        //   → zone leaf không có con → đúng lớp của zone; root → cascade cả chuỗi.
        CallerContext ctx = callerContextService.resolve(user);
        Integer branchId = ctx.branchId();
        Integer scopePartnerId = (branchId != null) ? branchId : rootTenantOf(ctx, partnerId);
        List<Map<String, Object>> result = classRepository.findByPartnerId(scopePartnerId)
                .stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "className", c.getClassName()))
                .toList();
        return ResponseEntity.ok(result);
    }

    // ══════════════════════════════════════════════════════════════
    //                   [BOTH] Read state — per-user
    // ══════════════════════════════════════════════════════════════

    /**
     * Số notification chưa đọc của user gọi API (lấy từ JWT). Dùng cho bell
     * badge ở header.
     *
     * <p><b>WHY tách endpoint count thay vì FE đếm từ list:</b> list endpoint
     * có thể bị cache/pagination; count luôn live. Hơn nữa, FE thường poll
     * count rất nhanh (vài giây/lần) — count query rẻ hơn fetch toàn bộ list
     * + map.</p>
     */
    @Operation(summary = "[BOTH] Get unread notification count for current user")
    @GetMapping("/api/notifications/unread-count")
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<UnreadNotificationCount> getUnreadCount(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @AuthenticationPrincipal User user) {
        if (user == null) {
            return ResponseEntity.ok(new UnreadNotificationCount(0, null));
        }
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        long count = notificationService.countUnread(ctx, rootTenantId, user.getId(), type);
        // rootTenantId trả kèm để client biết topic STOMP nào chở notification
        // của tenant này (xem UnreadNotificationCount javadoc).
        return ResponseEntity.ok(new UnreadNotificationCount(count, rootTenantId));
    }

    /**
     * Đánh dấu 1 notification là đã đọc bởi user hiện tại. Idempotent.
     *
     * <p><b>WHY POST (không PATCH):</b> action không nhận body — tạo 1 row mới
     * trong bảng notification_reads. POST diễn đạt đúng "tạo record". Trả về
     * 204 No Content vì không có resource representation cần trả.</p>
     */
    @Operation(summary = "[BOTH] Mark a single notification as read")
    @PostMapping("/api/notifications/{id}/read")
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<Void> markRead(
            @PathVariable("id") Integer notificationId,
            @AuthenticationPrincipal User user) {
        if (user == null) return ResponseEntity.status(401).build();
        CallerContext ctx = callerContextService.resolve(user);
        notificationService.markAsRead(ctx, notificationId, user.getId());
        return ResponseEntity.noContent().build();
    }

    /**
     * Đánh dấu tất cả notification trong partner (+ type filter) là đã đọc.
     * Trả về số row mới insert.
     *
     * <p><b>WHY trả về count thay vì 204:</b> FE thường refresh count badge
     * sau action; biết "có bao nhiêu thay đổi" giúp client quyết định có
     * cần re-fetch list hay không.</p>
     */
    @Operation(summary = "[BOTH] Mark all notifications as read for current user")
    @PostMapping("/api/notifications/read-all")
    @PreAuthorize("hasAnyRole('TEACHER', 'PARENT', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<Map<String, Object>> markAllRead(
            @RequestParam(required = false) Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @AuthenticationPrincipal User user) {
        if (user == null) return ResponseEntity.status(401).build();
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        int updated = notificationService.markAllAsRead(ctx, rootTenantId, user.getId(), type);
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    // ══════════════════════════════════════════════════════════════
    //                      [APP] Mobile endpoints
    // ══════════════════════════════════════════════════════════════

    /**
     * [APP - Parent] Danh sách notification dành cho phụ huynh (type = "parent").
     *
     * <p>Thay thế endpoint .NET cũ {@code /api/Kidsmoov/getNotificationsForParents}.</p>
     *
     * <p>WHY tách endpoint riêng thay vì bảo mobile gọi {@code /api/notifications?type=parent}:
     * convention {@code /api/app/*} cho tất cả endpoint mobile cụ thể — giúp devops,
     * security và swagger docs nhận biết ngay endpoint nào thuộc mobile để áp
     * rate-limit/CORS/policy khác nhau.</p>
     */
    // WHY override @PreAuthorize: class-level annotation chi cho staff/admin
    // role. Mobile app_family login voi role PARENT → endpoint /api/app/* phai
    // explicitly grant PARENT, neu khong se 403 (GlobalExceptionHandler unwrap
    // ra 500). Cung pattern voi /api/notifications/all override line 91.
    @PreAuthorize("hasRole('PARENT')")
    @Operation(summary = "[APP] Get notifications for parents")
    @GetMapping("/api/app/notifications/for-parent")
    public ResponseEntity<List<NotificationSummary>> getAppNotificationsForParent(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer rootTenantId = rootTenantOf(ctx, partnerId);
        Integer userId = user != null ? user.getId() : null;
        return ResponseEntity.ok(notificationService.getNotifications(ctx, rootTenantId, null, userId));
    }
}
