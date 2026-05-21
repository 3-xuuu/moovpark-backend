package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * NotificationRead — đánh dấu user X đã đọc notification Y.
 *
 * <p>Sự <b>tồn tại</b> của row = đã đọc; không tồn tại = chưa đọc.
 * Đây là pattern chuẩn cho per-user read state trên broadcast notifications
 * (nơi nhiều user share cùng 1 notification row).</p>
 *
 * <p><b>WHY @IdClass (vs @EmbeddedId):</b> composite key flat hơn, viết
 * query JPA gọn hơn ({@code n.notificationId} thay vì {@code n.id.notificationId}).
 * Trade-off: phải duy trì id class song song — chấp nhận vì class chỉ 2 field.</p>
 */
@Entity
@Table(name = "notification_reads")
@IdClass(NotificationRead.PK.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRead {

    @Id
    @Column(name = "notification_id", nullable = false)
    private Integer notificationId;

    @Id
    @Column(name = "user_id", nullable = false)
    private Integer userId;

    /**
     * Thời điểm user đọc — phục vụ audit. Default DB NOW() khi insert nên
     * service code không cần set manual; vẫn để Setter để test/seed override.
     */
    @Column(name = "read_at", nullable = false)
    private LocalDateTime readAt;

    /**
     * Composite key class — required by JPA cho {@code @IdClass}. Fields
     * phải đặt tên + type khớp với @Id fields trên entity.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PK implements Serializable {
        private Integer notificationId;
        private Integer userId;
    }
}
