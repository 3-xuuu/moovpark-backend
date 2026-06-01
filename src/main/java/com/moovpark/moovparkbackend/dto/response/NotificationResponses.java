package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTOs cho Notification module.
 */
public class NotificationResponses {

    public record NotificationSummary(
            Integer id,
            String title,
            String message,
            String url,
            String type,
            Integer courseId,
            String courseName,
            Integer classId,
            String className,
            LocalDateTime createdAt,
            /**
             * Đã đọc bởi user gọi API hiện tại hay chưa.
             *
             * <p><b>Behavior</b>: Endpoint cần userId (lấy từ JWT) để fill.
             * Khi caller là admin web list-all-notifications (không quan tâm
             * read state của ai), trả về {@code false} mặc định — FE-side
             * admin UI bỏ qua field này.</p>
             *
             * <p><b>WHY default false</b>: Backward-compat. Client cũ unmarshal
             * chỉ đọc các field họ biết, bỏ qua field mới. Default false để
             * "unread badge" mặc định BẬT — nếu client cũ render badge thì
             * vẫn dẫn user vào sheet đọc, tốt hơn là ẩn (silent miss).</p>
             */
            boolean isRead
    ) {}

    public record SendResult(boolean success, String url) {}

    /**
     * Endpoint unread-count.
     *
     * <p><b>WHY kèm {@code rootTenantId}:</b> Client (teacher-web / family-web)
     * chỉ biết {@code partnerId} của chính nó (có thể là zone), KHÔNG biết
     * {@code rootTenantId} — vì root được resolve server-side
     * ({@code resolveRootTenantId}). Mà notification realtime được broadcast lên
     * topic {@code /topic/notifications/{rootTenantId}/{type}}. Trả root về đây
     * để client subscribe đúng kênh mà không cần thêm 1 round-trip riêng. Đây là
     * endpoint client vốn đã gọi cho badge → đính kèm root = zero-cost.</p>
     */
    public record UnreadNotificationCount(long count, Integer rootTenantId) {}

    /**
     * Payload bắn qua STOMP khi có notification mới — đủ để client (1) hiện toast
     * tức thì và (2) invalidate/refetch list + badge.
     *
     * <p><b>WHY không gửi full {@link NotificationSummary}:</b> read-state
     * (isRead) là per-user, không có ý nghĩa trong 1 broadcast tới cả group →
     * client phải refetch list để biết trạng thái đọc đúng cho user của nó. Event
     * này chỉ là "ping có nội dung": vừa đủ cho toast, vừa là tín hiệu refetch.</p>
     */
    public record NotificationEvent(
            Integer id,
            String title,
            String message,
            String url,
            String type,
            LocalDateTime createdAt
    ) {}
}
