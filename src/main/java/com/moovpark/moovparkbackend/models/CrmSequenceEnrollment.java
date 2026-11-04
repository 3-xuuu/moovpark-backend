package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceCloseReason;
import com.moovpark.moovparkbackend.models.enums.CrmSequenceEnrollmentStatus;
import com.moovpark.moovparkbackend.models.enums.CrmSequencePauseReason;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một khách trong một chuỗi. Mỗi khách tối đa một lượt ACTIVE/PAUSED (partial unique index); PAUSED vẫn chặn
 * đăng ký chuỗi khác để hai chuỗi không cùng nhắn một khách.
 */
@Entity
@Table(name = "crm_sequence_enrollments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmSequenceEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sequence_id", nullable = false)
    private Integer sequenceId;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private CrmSequenceEnrollmentStatus status = CrmSequenceEnrollmentStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "close_reason", length = 24)
    private CrmSequenceCloseReason closeReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "pause_reason", length = 16)
    private CrmSequencePauseReason pauseReason;

    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    /** Chỉ có với AUTO_REPLY: runner tự mở lại khi tới hạn. */
    @Column(name = "paused_until")
    private LocalDateTime pausedUntil;

    /** Bước cuối đã tạo việc; 0 = chưa chạy bước nào. */
    @Column(name = "current_step_no", nullable = false)
    @Builder.Default
    private Integer currentStepNo = 0;

    @Column(name = "next_run_at", nullable = false)
    private LocalDateTime nextRunAt;

    @Column(name = "enrolled_by_user_id")
    private Integer enrolledByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    public boolean isOpen() {
        return status == CrmSequenceEnrollmentStatus.ACTIVE || status == CrmSequenceEnrollmentStatus.PAUSED;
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
