package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NotificationService {

    /** Send push notification via OneSignal and persist to DB. */
    SendResult send(SendNotificationRequest request, Integer partnerId);

    /** @deprecated Use {@link #pageNotifications}. */
    @Deprecated
    List<NotificationSummary> getNotifications(Integer partnerId, String type);

    /** Paginated + searchable notification list. */
    Page<NotificationSummary> pageNotifications(Integer partnerId, String type, String search, Pageable pageable);
}
