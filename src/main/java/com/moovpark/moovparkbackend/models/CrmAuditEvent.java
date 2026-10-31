package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một thao tác nhạy cảm trong CRM (hiện thông tin liên hệ, đổi đồng ý, xuất file, mở lại cầu dao...). Ghi trong cùng
 * transaction với thao tác. {@code detail} là JSON dạng chữ và KHÔNG được chứa email/SĐT.
 */
@Entity
@Table(name = "crm_audit_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(name = "contact_id")
    private Integer contactId;

    @Column(name = "campaign_id")
    private Integer campaignId;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
