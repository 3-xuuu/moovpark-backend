package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Chiến dịch mời cựu học viên quay lại (V74). Bản nháp sửa được; đã gửi thì bất biến. */
@Entity
@Table(name = "winback_campaigns")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WinbackCampaign {
    public static final String DRAFT = "DRAFT";
    public static final String SENT = "SENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 8)
    @Builder.Default
    private String status = DRAFT;

    /** {@code endedFromMonthsAgo}, {@code endedToMonthsAgo}, {@code courseId} (tuỳ chọn). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode audience;

    /** {@code {ngôn ngữ: {title, body}}}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private JsonNode messages;

    @Column(name = "recipient_count", nullable = false)
    private int recipientCount;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "sent_by_user_id")
    private Integer sentByUserId;

    public boolean isSent() {
        return SENT.equals(status);
    }
}
