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

    /** Chỉ field count — riêng cho endpoint unread-count, tránh trả full list. */
    public record UnreadNotificationCount(long count) {}
}
