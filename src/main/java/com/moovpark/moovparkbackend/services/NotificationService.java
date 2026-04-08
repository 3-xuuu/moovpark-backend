package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;

import java.util.List;

public interface NotificationService {

    /** Send push notification via OneSignal and persist to DB. */
    SendResult send(SendNotificationRequest request, Integer partnerId);

    /** List notifications for a partner, optionally filtered by type. */
    List<NotificationSummary> getNotifications(Integer partnerId, String type);
}
