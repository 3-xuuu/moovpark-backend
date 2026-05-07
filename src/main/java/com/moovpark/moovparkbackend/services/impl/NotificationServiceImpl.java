package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.NotificationSummary;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.SendResult;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.services.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final RestTemplate restTemplate;

    @Value("${onesignal.app-id:}")
    private String oneSignalAppId;

    @Value("${onesignal.rest-key:}")
    private String oneSignalRestKey;

    private static final String ONESIGNAL_URL = "https://onesignal.com/api/v1/notifications";

    @Override
    @Transactional
    public SendResult send(SendNotificationRequest request, Integer partnerId) {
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

        // 2. Push via OneSignal
        pushToOneSignal(request.title(), request.message(), url, type, partnerId,
                request.courseId(), request.classId());

        return new SendResult(true, url);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type) {
        List<Notification> notifications = (type != null && !type.isBlank())
                ? notificationRepository.findByPartnerIdAndTypeOrderByCreatedAtDesc(partnerId, type)
                : notificationRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        return notifications.stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<NotificationSummary> pageNotifications(Integer partnerId, String type, String search, Pageable pageable) {
        String normalizedType = (type == null) ? "" : type.trim();
        String normalizedSearch = (search == null) ? "" : search.trim();
        return notificationRepository.pageByPartner(partnerId, normalizedType, normalizedSearch, pageable)
                .map(this::toSummary);
    }

    private NotificationSummary toSummary(Notification n) {
        return new NotificationSummary(
                n.getId(), n.getTitle(), n.getMessage(),
                n.getUrl(), n.getType(),
                n.getCourseId(),
                n.getCourse() != null ? n.getCourse().getTitle() : null,
                n.getClassId(),
                n.getClassEntity() != null ? n.getClassEntity().getClassName() : null,
                n.getCreatedAt());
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
