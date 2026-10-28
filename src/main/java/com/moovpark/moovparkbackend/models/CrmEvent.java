package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Sự kiện webhook Resend đã xử lý. {@code svixId} UNIQUE: Resend gửi lại cùng {@code svix-id} khi retry,
 * nên insert trùng nghĩa là sự kiện đã xử lý, bỏ qua thay vì cập nhật hai lần.
 */
@Entity
@Table(name = "crm_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "svix_id", nullable = false, length = 100)
    private String svixId;

    @Column(nullable = false, length = 60)
    private String type;

    @Column(name = "message_id")
    private Integer messageId;

    @Column(name = "contact_id")
    private Integer contactId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
