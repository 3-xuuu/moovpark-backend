package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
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
    private final PartnerRepository partnerRepository;
    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final StudentRepository studentRepository;
    private final DelegationGuard delegationGuard;

    // ──────────────────── Helper: resolve effective rootTenantId ────────────────────

    /**
     * Resolve rootTenantId tu JWT user, KHONG trust query param tu client.
     *
     * <p>WHY (V20260516 — root tenant model): Notification = thong bao chung
     * toan khu (Complex/Center), khong chia theo zone. Vi du admin login la
     * PARTNER (zone admin) → JWT.partnerId = zone.id, NHUNG notification phai
     * save voi root_tenant_id = zone.parentId de moi teacher trong cung
     * Complex deu nhan duoc. Teacher mobile cung tag OneSignal `partnerId =
     * teacher.rootTenantId` → can match cung 1 value moi push duoc.</p>
     *
     * <p>WHY ignore client param: server-authoritative resolve = 1 place;
     * de cho client sua = N place de drift.</p>
     */
    private Integer resolveRootTenantId(User user, Integer fallback) {
        if (user == null) return fallback;
        // Admin/partner (CENTER/COMPLEX/zone) → leo parentId lên root.
        var partner = partnerRepository.findByUserId(user.getId());
        if (partner.isPresent()) {
            return partner.get().getParentId() != null
                    ? partner.get().getParentId()
                    : partner.get().getId();
        }
        // Teacher KHÔNG có Partner record → dùng Teacher.rootTenantId. WHY: teacher-web
        // gắn tag OneSignal partnerId = giá trị này (qua channelRoot=/unread-count).
        // Nếu fallback về partnerId thô của client, teacher thuộc partner CON (zone /
        // center con của root) sẽ tag = id con, trong khi admin gửi lọc theo ROOT →
        // lệch → teacher KHÔNG nhận push. Resolve về rootTenantId mới khớp 1 audience.
        var teacher = teacherRepository.findByUserId(user.getId());
        if (teacher.isPresent() && teacher.get().getRootTenantId() != null) {
            return teacher.get().getRootTenantId();
        }
        // Parent cũng KHÔNG có Partner record + Parent KHÔNG có cột rootTenantId →
        // suy root qua Student.rootTenantId (mỗi student mang sẵn rootTenantId). Cùng
        // lý do với teacher: family-web tag partnerId = giá trị này; parent thuộc
        // partner con phải resolve lên root mới khớp broadcast nhóm Phụ huynh.
        var parent = parentRepository.findByUserId(user.getId());
        if (parent.isPresent()) {
            return studentRepository.findByParentId(parent.get().getId()).stream()
                    .map(Student::getRootTenantId)
                    .filter(rt -> rt != null)
                    .findFirst()
                    .orElse(fallback);
        }
        return fallback;
    }

    /**
     * Resolve branchId = zoneId NẾU caller là chi nhánh con (zone/sub-partner),
     * else null (root CENTER/COMPLEX). Mirror pattern data-isolation-fix nhóm B.
     *
     * <p>WHY (P7): notif của zone phải tách khỏi list root + zone anh em. branchId
     * = zone đánh dấu chủ sở hữu notif; null = root broadcast. Dùng cho cả send
     * (gắn branch) lẫn page (lọc list) — server-authoritative, KHÔNG tin client.</p>
     */
    private Integer resolveBranchId(User user) {
        if (user == null) return null;
        return partnerRepository.findByUserId(user.getId())
                .filter(p -> p.getParentId() != null && !p.isCenter() && !p.isComplex())
                .map(Partner::getId)
                .orElse(null);
    }

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Send push notification to Teacher or Parent group")
    // WHY CENTER/COMPLEX/ACADEMIC + PARTNER (P7): root admin + học vụ gửi broadcast
    // toàn tenant như cũ. PARTNER (zone) được uỷ quyền MANAGE_NOTIFICATIONS thì gửi
    // được NHƯNG BẮT BUỘC nhắm theo LỚP của zone (enforce bên dưới) — tránh tràn
    // notif sang teacher/parent ngoài zone. RECEPTION/SALES không cần quyền này.
    @PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'ACADEMIC', 'PARTNER')")
    @PostMapping("/api/notifications/send")
    public ResponseEntity<SendResult> send(
            @Valid @RequestBody SendNotificationRequest request,
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        Integer branchId = resolveBranchId(user);

        // Zone caller (P7): phải có quyền + BẮT BUỘC target 1 lớp THUỘC zone.
        // WHY ép classId: zone-broadcast (classId null) sẽ tràn qua cả tenant
        //   (topic STOMP + OneSignal tag đều key theo root, chưa có tag zone ở
        //   2 app mobile). Targeting theo class tự cô lập đúng audience ở cả
        //   in-app (resolveAudienceClassIds) lẫn push (include_external_user_ids).
        if (branchId != null) {
            delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_NOTIFICATIONS);
            assertClassInZone(request.classId(), branchId);
        }

        return ResponseEntity.ok(notificationService.send(request, rootTenantId, branchId));
    }

    /**
     * Đảm bảo {@code classId} không null VÀ thuộc về zone {@code zoneId}.
     * WHY validate server-side: chống zone craft classId của zone khác để gửi
     * notif "mượn" audience lớp ngoài phạm vi (IDOR).
     */
    private void assertClassInZone(Integer classId, Integer zoneId) {
        if (classId == null) {
            throw new BusinessException("Chi nhánh phải chọn một lớp cụ thể để gửi thông báo.");
        }
        ClassEntity clazz = classRepository.findById(classId)
                .orElseThrow(() -> new BusinessException("Lớp không tồn tại."));
        if (clazz.getPartnerId() != zoneId) {
            throw new BusinessException("Lớp được chọn không thuộc chi nhánh của bạn.");
        }
    }

    /** @deprecated Use paginated GET /api/notifications. */
    @Deprecated
    @Operation(summary = "[WEB-LEGACY/APP] List notifications unpaginated")
    @GetMapping("/api/notifications/all")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<List<NotificationSummary>> listLegacy(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String type,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        // WHY pass userId xuống service: client mobile + teacher-web cần biết
        // notification nào "đã đọc" để render UI dot/badge. user có thể null
        // nếu unauthenticated context — service handle gracefully.
        Integer userId = user != null ? user.getId() : null;
        return ResponseEntity.ok(notificationService.getNotifications(rootTenantId, type, userId));
    }

    @Operation(summary = "[WEB] Page notifications + search")
    @GetMapping("/api/notifications")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<Page<NotificationSummary>> page(
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        // branchId != null = zone → chỉ thấy notif của zone; null = root → thấy hết.
        Integer branchId = resolveBranchId(user);
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(notificationService.pageNotifications(rootTenantId, branchId, type, search, pageable));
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
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        // P7: zone CHỈ thấy lớp của CHÍNH mình (chống chọn lớp zone khác để gửi).
        //   root vẫn thấy cả chuỗi (broadcast theo class toàn tenant như cũ).
        //   findByPartnerId(zoneId) = WHERE partnerId=zone OR partner.parentId=zone
        //   → zone leaf không có con → đúng lớp của zone; root → cascade cả chuỗi.
        Integer branchId = resolveBranchId(user);
        Integer scopePartnerId = (branchId != null) ? branchId : resolveRootTenantId(user, partnerId);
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
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @AuthenticationPrincipal User user) {
        if (user == null) {
            return ResponseEntity.ok(new UnreadNotificationCount(0, null));
        }
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        long count = notificationService.countUnread(rootTenantId, user.getId(), type);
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
        notificationService.markAsRead(notificationId, user.getId());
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
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @AuthenticationPrincipal User user) {
        if (user == null) return ResponseEntity.status(401).build();
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        int updated = notificationService.markAllAsRead(rootTenantId, user.getId(), type);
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
            @RequestParam Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer rootTenantId = resolveRootTenantId(user, partnerId);
        Integer userId = user != null ? user.getId() : null;
        return ResponseEntity.ok(notificationService.getNotifications(rootTenantId, "parent", userId));
    }
}
