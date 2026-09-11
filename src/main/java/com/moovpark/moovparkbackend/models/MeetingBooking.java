package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * MeetingBooking — lịch hẹn họp do nhà đầu tư (portal) đặt với MoovPark.
 *
 * <p><b>WHY tách entity riêng (không gắn vào Investment):</b> 1 investor có thể
 * đặt nhiều lịch hẹn; trạng thái cuộc hẹn (PENDING→COMPLETED) là vòng đời độc
 * lập với hồ sơ licensing. Tách bảng cho SYSTEM_ADMIN theo dõi "ai đặt, khi nào,
 * đã hoàn thành chưa".</p>
 *
 * <p><b>Phòng họp:</b> thay Zoom bằng HybeLive — lúc tạo booking, BE reserve 1
 * phòng (code + deep link) qua {@code POST /api/sessions}. Host (admin) vào phòng
 * và investor join bằng {@link #hybeliveCode} trên portal web.</p>
 */
@Entity
@Table(name = "meeting_bookings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Link tới hồ sơ investor nếu đặt lúc đã đăng nhập (NULL nếu khách ẩn danh). */
    @Column(name = "investment_id")
    private Integer investmentId;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(columnDefinition = "TEXT", nullable = false)
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    @Column(name = "scheduled_at", nullable = false)
    private LocalDateTime scheduledAt;

    @Column(name = "duration_minutes", nullable = false)
    @Builder.Default
    private Integer durationMinutes = 30;

    @Column(columnDefinition = "TEXT")
    private String note;

    /* ====== HYBELIVE ROOM ====== */
    @Column(name = "hybelive_code", length = 64)
    private String hybeliveCode;

    @Column(name = "hybelive_deep_link", length = 255)
    private String hybeliveDeepLink;

    @Column(name = "hybelive_join_url", length = 255)
    private String hybeliveJoinUrl;

    /* ====== WORKFLOW ====== */
    // WHY String thay vì enum: admin thêm stage mới không cần migration CHECK.
    @Column(nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING"; // PENDING | CONFIRMED | COMPLETED | CANCELLED

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        syncEmailIndex();
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
        syncEmailIndex();
    }

    private void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }
}
