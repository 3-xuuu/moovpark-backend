package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.SendNotificationRequest;
import com.moovpark.moovparkbackend.dto.response.NotificationResponses.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface NotificationService {

    /**
     * Send push notification via OneSignal and persist to DB.
     *
     * @param partnerId LUÔN = root_tenant_id (topic/audience key theo root).
     * @param branchId  null = root gửi (broadcast); zoneId = zone gửi (P7, đã
     *                  validate class ∈ zone ở controller). Chỉ để cô lập list.
     */
    SendResult send(SendNotificationRequest request, Integer partnerId, Integer branchId);

    /** @deprecated Use {@link #pageNotifications}. */
    @Deprecated
    List<NotificationSummary> getNotifications(Integer partnerId, String type);

    /**
     * Same as {@link #getNotifications} nhưng fill {@code isRead} theo userId.
     * Truyền null cho {@code userId} sẽ giữ behavior cũ (isRead = false mặc
     * định) — phục vụ admin endpoint không quan tâm read state.
     */
    List<NotificationSummary> getNotifications(Integer partnerId, String type, Integer userId);

    /**
     * Paginated + searchable notification list.
     *
     * @param branchId null = caller là ROOT → thấy TẤT CẢ notif của tenant (kể
     *                 cả zone con gửi); zoneId = caller là ZONE → CHỈ thấy notif
     *                 của chính mình (branch_id = zone). Xem [P7].
     */
    Page<NotificationSummary> pageNotifications(Integer partnerId, Integer branchId, String type, String search, Pageable pageable);

    /** Count notifications mà user chưa đọc, filter theo partner + (optional) type. */
    long countUnread(Integer partnerId, Integer userId, String type);

    /**
     * Đánh dấu 1 notification là đã đọc cho user. Idempotent — gọi 2 lần
     * cùng cặp (notificationId, userId) không tạo duplicate (composite PK).
     */
    void markAsRead(Integer notificationId, Integer userId);

    /**
     * Đánh dấu TẤT CẢ notification trong partner (+ type filter) là đã đọc
     * cho user. Trả về số row mới insert (existing reads không count).
     */
    int markAllAsRead(Integer partnerId, Integer userId, String type);
}
