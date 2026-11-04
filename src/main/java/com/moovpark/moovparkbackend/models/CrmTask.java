package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmTaskSource;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/** Việc cần làm của sales với một khách (gọi lại, gửi báo giá...). Mở = {@code doneAt} NULL. */
@Entity
@Table(name = "crm_tasks")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "contact_id", nullable = false)
    private Integer contactId;

    @Nationalized
    @Column(nullable = false)
    private String title;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "assignee_user_id", nullable = false)
    private Integer assigneeUserId;

    @Column(name = "created_by_user_id", nullable = false)
    private Integer createdByUserId;

    @Column(name = "done_at")
    private LocalDateTime doneAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    @Builder.Default
    private CrmTaskType type = CrmTaskType.OTHER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private CrmTaskSource source = CrmTaskSource.MANUAL;

    @Column(name = "source_message_id")
    private Integer sourceMessageId;

    /** Lượt chuỗi đã tạo việc này (Phase 7a); null với việc ngoài chuỗi. */
    @Column(name = "sequence_enrollment_id")
    private Long sequenceEnrollmentId;

    @Column(name = "completed_by_user_id")
    private Integer completedByUserId;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
