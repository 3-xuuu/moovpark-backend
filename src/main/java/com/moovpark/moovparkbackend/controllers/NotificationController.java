package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.CourseRepository;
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
    private final CourseRepository courseRepository;
    private final ClassRepository classRepository;

    // ══════════════════════════════════════════════════════════════
    //                      [WEB] Web endpoints
    // ══════════════════════════════════════════════════════════════

    @Operation(summary = "[WEB] Send push notification to Teacher or Parent group")
    @PostMapping("/api/notifications/send")
    public ResponseEntity<SendResult> send(
            @Valid @RequestBody SendNotificationRequest request,
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(notificationService.send(request, partnerId));
    }

    /** @deprecated Use paginated GET /api/notifications. */
    @Deprecated
    @Operation(summary = "[WEB-LEGACY] List notifications unpaginated")
    @GetMapping("/api/notifications/all")
    public ResponseEntity<List<NotificationSummary>> listLegacy(
            @RequestParam Integer partnerId,
            @RequestParam(required = false) String type) {
        return ResponseEntity.ok(notificationService.getNotifications(partnerId, type));
    }

    @Operation(summary = "[WEB] Page notifications + search")
    @GetMapping("/api/notifications")
    @PreAuthorize("hasAnyRole('TEACHER', 'CENTER', 'COMPLEX', 'PARTNER', 'RECEPTION', 'SALES', 'ACADEMIC')")
    public ResponseEntity<Page<NotificationSummary>> page(
            @RequestParam Integer partnerId,
            @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safeSize = Math.min(Math.max(size, 1), 200);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return ResponseEntity.ok(notificationService.pageNotifications(partnerId, type, search, pageable));
    }

    /**
     * WHY tách dropdown endpoint: trả về payload gọn (id + name) cho UI select2/dropdown.
     * Course/Class controller full trả nhiều relationship không cần thiết.
     */
    @Operation(summary = "[WEB] List courses for dropdown (id + title)")
    @GetMapping("/api/notifications/courses")
    public ResponseEntity<List<Map<String, Object>>> listCourses(@RequestParam Integer partnerId) {
        List<Map<String, Object>> result = courseRepository.findByPartnerId(partnerId)
                .stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "title", c.getTitle()))
                .toList();
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "[WEB] List classes for dropdown (id + className)")
    @GetMapping("/api/notifications/classes")
    public ResponseEntity<List<Map<String, Object>>> listClasses(@RequestParam Integer partnerId) {
        List<Map<String, Object>> result = classRepository.findByPartnerId(partnerId)
                .stream()
                .map(c -> Map.<String, Object>of("id", c.getId(), "className", c.getClassName()))
                .toList();
        return ResponseEntity.ok(result);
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
    @Operation(summary = "[APP] Get notifications for parents")
    @GetMapping("/api/app/notifications/for-parent")
    public ResponseEntity<List<NotificationSummary>> getAppNotificationsForParent(
            @RequestParam Integer partnerId) {
        return ResponseEntity.ok(notificationService.getNotifications(partnerId, "parent"));
    }
}
