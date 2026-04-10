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
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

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
                .build();
        notificationRepository.save(notif);

        // 2. Push via OneSignal
        pushToOneSignal(request.title(), request.message(), url, type, partnerId);

        return new SendResult(true, url);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationSummary> getNotifications(Integer partnerId, String type) {
        List<Notification> notifications = (type != null && !type.isBlank())
                ? notificationRepository.findByPartnerIdAndTypeOrderByCreatedAtDesc(partnerId, type)
                : notificationRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId);

        return notifications.stream()
                .map(n -> new NotificationSummary(
                        n.getId(), n.getTitle(), n.getMessage(),
                        n.getUrl(), n.getType(), n.getCreatedAt()))
                .toList();
    }

    // ──────────────────── OneSignal Integration ────────────────────

    /**
     * WHY: Tách riêng OneSignal call để send() đọc như story.
     * Nếu push fail, vẫn log error nhưng KHÔNG rollback DB persistence.
     */
    private void pushToOneSignal(String title, String message, String url, String type, Integer partnerId) {
        try {
            Map<String, Object> payload = Map.of(
                    "app_id", oneSignalAppId,
                    "filters", buildFilters(type, partnerId),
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

    private List<Map<String, Object>> buildFilters(String role, Integer partnerId) {
        return List.of(
                Map.of("field", "tag", "key", "role", "relation", "=", "value", role),
                Map.of("operator", "AND"),
                Map.of("field", "tag", "key", "partnerId", "relation", "=", "value", partnerId.toString())
        );
    }
}
