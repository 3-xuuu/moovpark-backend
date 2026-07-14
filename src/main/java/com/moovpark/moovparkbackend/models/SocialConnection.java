package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.SocialProvider;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một Page mạng xã hội (Facebook / Instagram) đã kết nối với một trung tâm.
 *
 * <p>{@code partnerId} là node SỞ HỮU lead sinh ra từ Page này — có thể là root
 * (CENTER/COMPLEX) hoặc một chi nhánh. {@code pageId} là khoá định tuyến webhook:
 * Meta bắn event kèm {@code entry[].id} = pageId, server tra ngược ra trung tâm.</p>
 *
 * <p>{@code pageAccessToken} lưu ở dạng MÃ HOÁ (AES-GCM qua {@code TokenCipher}) —
 * nó là credential gọi Graph API thay mặt trang, lộ ra là chiếm được fanpage.</p>
 */
@Entity
@Table(name = "social_connections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocialConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    @Column(name = "page_id", nullable = false, length = 64, unique = true)
    private String pageId;

    @Column(name = "page_name", length = 255)
    private String pageName;

    @Column(name = "ig_account_id", length = 64)
    private String igAccountId;

    /** Ciphertext của Page Access Token dài hạn. Giải mã lúc gọi Graph API. */
    @Column(name = "page_access_token", nullable = false, columnDefinition = "TEXT")
    private String pageAccessToken;

    @Column(name = "token_expiry")
    private LocalDateTime tokenExpiry;

    @Column(name = "subscribed_fields", length = 255)
    private String subscribedFields;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.ACTIVE;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum Status {
        ACTIVE,             // Đang subscribe leadgen, token còn dùng được
        PENDING_PERMISSION, // Page đã gắn + token đã lưu, nhưng CHƯA subscribe được
                            // webhook leadgen (thiếu quyền leads_retrieval — chờ Meta
                            // App Review). Tự lên ACTIVE khi kết nối lại sau khi được duyệt.
        ERROR,              // Token hỏng / mất quyền — cần kết nối lại
        REVOKED             // Người dùng chủ động ngắt
    }
}
