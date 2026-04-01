package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * NotificationController — quản lý thông báo push qua OneSignal.
 *
 * Tương đương C# NotificationsController:
 *   POST /api/notifications/send  → POST /api/notifications/send
 *
 * WHY dùng RestTemplate thay vì IHttpClientFactory của C#:
 *   Spring Boot RestTemplate/WebClient là equivalent của IHttpClientFactory.
 *   Cho production nên dùng WebClient (reactive), nhưng RestTemplate đủ đơn giản hơn.
 *
 * WHY @Value cho OneSignal creds:
 *   C# nhúng hard-coded string vào source — vi phạm security best practices.
 *   Spring dùng application.yml → không lộ credentials trong code.
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Notifications", description = "Push notification management")
public class NotificationController {

    private final NotificationRepository notificationRepository;
    private final RestTemplate restTemplate;

    @Value("${onesignal.app-id:}")
    private String oneSignalAppId;

    @Value("${onesignal.rest-key:}")
    private String oneSignalRestKey;

    private static final String ONESIGNAL_URL = "https://onesignal.com/api/v1/notifications";

    /**
     * POST /api/notifications/send
     * Tương đương NotificationsController.SendToTeachers()
     *
     * Flow:
     *  1. Lưu Notification vào DB
     *  2. Tạo payload với AND filter (role + partnerId)
     *  3. Gửi lên OneSignal REST API
     */
    @Operation(summary = "Send push notification to Teacher or Parent group")
    @PostMapping("/send")
    public ResponseEntity<?> send(
            @Valid @RequestBody SendNotificationRequest request,
            @RequestParam Integer partnerId) {

        String type = "teacher".equalsIgnoreCase(request.type()) ? "teacher" : "parent";

        // 1. Lưu vào DB
        Notification notif = Notification.builder()
                .partnerId(partnerId)
                .title(request.title())
//                .content(request.message())
                .url(request.url())
                .type(type)
//                .isRead(false)
                .createdAt(LocalDateTime.now())
                .build();
        notificationRepository.save(notif);

        // 2. Build OneSignal payload — giữ đúng structure từ C#
        Map<String, Object> payload = Map.of(
                "app_id", oneSignalAppId,
                "filters", buildOneSignalFilters(type, partnerId),
                "headings", Map.of("en", request.title()),
                "contents", Map.of("en", request.message()),
                "android_channel_id", "df7ac559-bbbd-49b8-b089-252d03cb2c27",
                "ios_sound", "default",
                "content_available", true,
                "data", Map.of("url", request.url() != null ? request.url() : "")
        );

        // 3. Gửi tới OneSignal
        try {
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.set("Authorization", "Basic " + oneSignalRestKey);
            headers.set("Content-Type", "application/json");

            var entity = new org.springframework.http.HttpEntity<>(payload, headers);
            var response = restTemplate.postForEntity(ONESIGNAL_URL, entity, String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                return ResponseEntity.ok(Map.of("success", true, "url", request.url() != null ? request.url() : ""));
            } else {
                log.warn("OneSignal returned: {}", response.getStatusCode());
                return ResponseEntity.status(response.getStatusCode())
                        .body(Map.of("success", false, "error", response.getBody()));
            }
        } catch (Exception ex) {
            log.error("OneSignal send failed: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    /**
     * GET /api/notifications?partnerId=&type=
     * Lấy danh sách notification của partner
     */
    @Operation(summary = "Get notifications for partner")
    @GetMapping
    public ResponseEntity<?> getNotifications(@RequestParam Integer partnerId,
                                               @RequestParam(required = false) String type) {
        List<Notification> notifications = type != null
                ? notificationRepository.findByPartnerIdAndTypeOrderByCreatedAtDesc(partnerId, type)
                : notificationRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        return ResponseEntity.ok(Map.of("success", true, "data", notifications));
    }

    // ──────────────────── Helper ────────────────────

    /** 
     * Build OneSignal AND filter: role == type AND partnerId == id
     * Giữ nguyên structure từ C# anonymous object array
     */
    private List<Map<String, Object>> buildOneSignalFilters(String role, Integer partnerId) {
        return List.of(
                Map.of("field", "tag", "key", "role", "relation", "=", "value", role),
                Map.of("operator", "AND"),
                Map.of("field", "tag", "key", "partnerId", "relation", "=", "value", partnerId.toString())
        );
    }
}
