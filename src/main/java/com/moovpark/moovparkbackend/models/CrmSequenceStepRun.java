package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmSequenceRunStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Một bước đã chạy cho một lượt. UNIQUE(enrollment, step) là lớp chống trùng cuối cùng: hai tick runner song song
 * hoặc một lần chạy lại sau lỗi vẫn chỉ tạo một việc.
 */
@Entity
@Table(name = "crm_sequence_step_runs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmSequenceStepRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "step_id", nullable = false)
    private Integer stepId;

    @Column(name = "step_no", nullable = false)
    private Integer stepNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private CrmSequenceRunStatus status = CrmSequenceRunStatus.TASK_CREATED;

    @Column(name = "task_id")
    private Integer taskId;

    /** 7b: thư do bước AUTO_EMAIL tạo. 7a luôn null. */
    @Column(name = "message_id")
    private Integer messageId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
