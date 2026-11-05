package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Thông báo trong app của CRM (chuông trên header). {@code payload} là JSON dạng chữ và KHÔNG chứa email, SĐT hay tên
 * khách. {@code dedupeKey} duy nhất: cùng một sự kiện xử lý lại không tạo thêm thông báo.
 */
@Entity
@Table(name = "crm_notifications")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(nullable = false, length = 30)
    private String type;

    @Column(name = "contact_id")
    private Integer contactId;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "emailed_at")
    private LocalDateTime emailedAt;

    /** Email bị hoãn vì người nhận đang ngoài giờ làm việc; được gộp vào tóm tắt sáng ({@link #emailDigestedAt}). */
    @Column(name = "email_deferred_at")
    private LocalDateTime emailDeferredAt;

    @Column(name = "email_digested_at")
    private LocalDateTime emailDigestedAt;

    @Column(name = "dedupe_key", nullable = false, length = 120)
    private String dedupeKey;
}
