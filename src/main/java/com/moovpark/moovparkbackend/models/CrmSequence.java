package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceKind;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một chuỗi chăm sóc khách (Phase 7a). Chuỗi chỉ là khuôn các bước; mỗi khách có một
 * {@link CrmSequenceEnrollment} riêng và tiến độ không ảnh hưởng người khác.
 */
@Entity
@Table(name = "crm_sequences")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmSequenceKind kind = CrmSequenceKind.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private CrmSequenceStatus status = CrmSequenceStatus.ACTIVE;

    @Column(name = "archived_at")
    private LocalDateTime archivedAt;

    /** Khoá lạc quan của PUT; Hibernate tự tăng mỗi lần ghi. */
    @Version
    @Column(nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isArchived() {
        return status == CrmSequenceStatus.ARCHIVED;
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
