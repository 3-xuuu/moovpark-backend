package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationEvent;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationSummary;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.SendResult;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.NotificationRead;
import com.moovpark.moovparkbackend.repositories.NotificationReadRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.quota.PlanFeature;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationReadRepository notificationReadRepository;
    private final RestTemplate restTemplate;
    private final PlanQuotaValidator quotaValidator;
    private final SimpMessagingTemplate messagingTemplate;

    @Value("${onesignal.app-id:}")
    private String oneSignalAppId;

    @Value("${onesignal.rest-key:}")
    private String oneSignalRestKey;

    private static final String ONESIGNAL_URL = "https://onesignal.com/api/v1/notifications";

    @Override
    @Transactional
    public SendResult send(SendNotificationRequest request, Integer partnerId) {
        // Feature gate: Trial không được gửi thông báo (tính năng trả phí).
        // partnerId ở đây = rootTenantId → validator tự resolve root, an toàn.
        quotaValidator.assertFeatureAllowed(PlanFeature.NOTIFICATIONS, partnerId);

        String type = "teacher".equalsIgnoreCase(request.type()) ? "teacher" : "parent";
        String url = request.url() != null ? request.url() : "";

        // 1. Persist to DB
        Notification notif = Notification.builder()
                .partnerId(partnerId)
                .title(request.title())
                .message(request.message())
                .url(request.url())
                .type(type)
                .courseId(request.courseId())
                .classId(request.classId())
                .build();
        notificationRepository.save(notif);

        // 2. Broadcast in-app realtime qua STOMP (web đang mở app → badge/list
        //    tự cập nhật + toast, không phải đợi user bấm chuông).
        broadcastInApp(notif, type, partnerId);

        // 3. Push OS-level qua OneSignal (mobile native + web push nếu đăng ký).
        pushToOneSignal(request.title(), request.message(), url, type, partnerId,
                request.courseId(), request.classId());

        return new SendResult(true, url);
    }

    /**
     * Broadcast notification vừa tạo tới topic STOMP của tenant.
     *
     * <p><b>WHY topic = {@code /topic/notifications/{rootTenantId}/{type}}:</b>
     * khớp đúng read-model — list/unread-count đều scope theo (rootTenantId, type).
     * Teacher của Complex subscribe {@code .../{root}/teacher}, parent subscribe
     * {@code .../{root}/parent}. {@code partnerId} truyền vào đây đã là rootTenantId
     * (controller resolve trước khi gọi {@code send}).</p>
     *
     * <p><b>WHY tách method + swallow exception:</b> giống OneSignal — lỗi
     * broadcast (broker chưa sẵn sàng, không có subscriber) KHÔNG được rollback
     * việc save DB. Persistence là source-of-truth; realtime chỉ là lớp tiện ích.</p>
     *
     * <p><b>Lưu ý bảo mật (MVP):</b> {@code SimpleBroker} không authorize theo
     * destination → về lý thuyết client có thể subscribe topic tenant khác nếu
     * đoán được rootTenantId. Payload chỉ chứa nội dung vốn đã broadcast cho cả
     * group, nên rủi ro thấp và đồng nhất với chat hiện tại. Siết bằng
     * {@code ChannelInterceptor} kiểm tra quyền là việc của giai đoạn sau.</p>
     */
    private void broadcastInApp(Notification notif, String type, Integer rootTenantId) {
        try {
            NotificationEvent event = new NotificationEvent(
                    notif.getId(), notif.getTitle(), notif.getMessage(),
                    notif.getUrl(), type, notif.getCreatedAt());
            messagingTemplate.convertAndSend(
                    "/topic/notifications/" + rootTenantId + "/" + type, event);
        } catch (Exception ex) {
            log.error("STOMP notification broadcast failed for rootTenantId={}: {}",
                    rootTenantId, ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type) {
        return getNotifications(partnerId, type, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type, Integer userId) {
        List<Notification> notifications = (type != null && !type.isBlank())
                ? notificationRepository.findByPartnerIdAndTypeOrderByCreatedAtDesc(partnerId, type)
                : notificationRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        // WHY load read-set 1 phát (KHÔNG query per-row): N+1 sẽ kill latency
        //   khi user mở sheet có 50+ notifications. Lấy hết notificationId →
        //   query 1 lần để biết id nào đã read, build Set<Integer> để O(1) check.
        Set<Integer> readIds;
        if (userId != null && !notifications.isEmpty()) {
            List<Integer> ids = notifications.stream().map(Notification::getId).toList();
            readIds = new HashSet<>(notificationReadRepository.findReadIdsByUser(userId, ids));
        } else {
            readIds = Set.of();
        }

        return notifications.stream()
                .map(n -> toSummary(n, readIds.contains(n.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationSummary> pageNotifications(Integer partnerId, String type, String search, Pageable pageable) {
        String normalizedType = (type == null) ? "" : type.trim();
        String normalizedSearch = (search == null) ? "" : search.trim();
        // Admin paginated endpoint không quan tâm read state per-user → isRead=false.
        return notificationRepository.pageByPartner(partnerId, normalizedType, normalizedSearch, pageable)
                .map(n -> toSummary(n, false));
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(Integer partnerId, Integer userId, String type) {
        // Empty string = no type filter — convention match với JPQL query.
        String normalizedType = (type == null) ? "" : type.trim();
        return notificationReadRepository.countUnread(partnerId, userId, normalizedType);
    }

    @Override
    @Transactional
    public void markAsRead(Integer notificationId, Integer userId) {
        NotificationRead.PK pk = new NotificationRead.PK(notificationId, userId);
        // existsById tránh INSERT + unique violation exception khi user click
        // notification đã đọc (vd. race condition giữa 2 tab). Cheap với
        // composite PK index.
        if (notificationReadRepository.existsById(pk)) return;
        notificationReadRepository.save(NotificationRead.builder()
                .notificationId(notificationId)
                .userId(userId)
                .readAt(LocalDateTime.now())
                .build());
    }

    @Override
    @Transactional
    public int markAllAsRead(Integer partnerId, Integer userId, String type) {
        String normalizedType = (type == null) ? "" : type.trim();
        return notificationReadRepository.markAllAsRead(partnerId, userId, normalizedType);
    }

    private NotificationSummary toSummary(Notification n, boolean isRead) {
        return new NotificationSummary(
                n.getId(), n.getTitle(), n.getMessage(),
                n.getUrl(), n.getType(),
                n.getCourseId(),
                n.getCourse() != null ? n.getCourse().getTitle() : null,
                n.getClassId(),
                n.getClassEntity() != null ? n.getClassEntity().getClassName() : null,
                n.getCreatedAt(),
                isRead);
    }

    // ──────────────────── OneSignal Integration ────────────────────

    /**
     * WHY: Tách riêng OneSignal call để send() đọc như story.
     * Nếu push fail, vẫn log error nhưng KHÔNG rollback DB persistence.
     */
    private void pushToOneSignal(String title, String message, String url,
                                  String type, Integer partnerId,
                                  Integer courseId, Integer classId) {
        try {
            Map<String, Object> payload = Map.of(
                    "app_id", oneSignalAppId,
                    "filters", buildFilters(type, partnerId, courseId, classId),
                    "headings", Map.of("en", title),
                    "contents", Map.of("en", message),
                    "android_channel_id", "df7ac559-bbbd-49b8-b089-252d03cb2c27",
                    "ios_sound", "default",
                    "content_available", true,
                    "data", Map.of("url", url)
            );

            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Basic " + oneSignalRestKey);
            headers.set("Content-Type", "application/json");

            var response = restTemplate.postForEntity(ONESIGNAL_URL, new HttpEntity<>(payload, headers), String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                log.warn("OneSignal returned non-2xx: {}", response.getStatusCode());
            }
        } catch (Exception ex) {
            // WHY: Push failure should NOT break the notification save flow
            log.error("OneSignal push failed for partnerId={}: {}", partnerId, ex.getMessage());
        }
    }

    /**
     * Build OneSignal filter list.
     * Base filters: role + partnerId (always required).
     * Optional filters: courseId, classId — narrow down audience.
     *
     * WHY courseId/classId as OneSignal tags?
     * -> Mobile apps set tags on each user device:
     *    tag "courseId" = enrolled course IDs (comma-separated or per-tag).
     *    tag "classId" = enrolled class IDs.
     *    This lets OneSignal target only users in a specific course/class.
     */
    private List<Map<String, Object>> buildFilters(String role, Integer partnerId,
                                                    Integer courseId, Integer classId) {
        List<Map<String, Object>> filters = new ArrayList<>();

        filters.add(Map.of("field", "tag", "key", "role", "relation", "=", "value", role));
        filters.add(Map.of("operator", "AND"));
        filters.add(Map.of("field", "tag", "key", "partnerId", "relation", "=", "value", partnerId.toString()));

        if (courseId != null) {
            filters.add(Map.of("operator", "AND"));
            filters.add(Map.of("field", "tag", "key", "courseId", "relation", "=", "value", courseId.toString()));
        }

        if (classId != null) {
            filters.add(Map.of("operator", "AND"));
            filters.add(Map.of("field", "tag", "key", "classId", "relation", "=", "value", classId.toString()));
        }

        return filters;
    }
}
