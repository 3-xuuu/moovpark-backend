package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.DataDeletionRequestStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * DataDeletionRequest — yêu cầu "Right to be Forgotten" của phụ huynh cho 1
 * học sinh cụ thể. Xem WHY phạm vi/trạng thái ở migration V20260905_03.
 */
@Entity
@Table(name = "data_deletion_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class DataDeletionRequest extends BaseEntity {

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "root_tenant_id")
    private Integer rootTenantId;

    @Column(name = "requested_by_parent_id", nullable = false)
    private Integer requestedByParentId;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private DataDeletionRequestStatus status = DataDeletionRequestStatus.PENDING;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_user_id")
    private Integer resolvedByUserId;

    @Column(name = "resolution_note", columnDefinition = "TEXT")
    private String resolutionNote;

    /** Hạn xử lý (A13-03): ngày gửi + {@code app.privacy.request-sla-days}. Quá hạn mà còn PENDING thì nhắc chủ trung tâm. */
    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "sla_reminded_at")
    private LocalDateTime slaRemindedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_parent_id", insertable = false, updatable = false)
    private Parent requestedByParent;
}
