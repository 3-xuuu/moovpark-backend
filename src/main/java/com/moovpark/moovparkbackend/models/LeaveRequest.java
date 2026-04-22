package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * LeaveRequest — Đơn xin phép nghỉ học.
 */
@Entity
@Table(name = "leave_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveRequest extends BaseEntity {

    @Column(name = "class_schedule_id", nullable = false)
    private int classScheduleId;

    @Column(name = "student_id", nullable = false)
    private int studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Enumerated(EnumType.ORDINAL)
    @Column(name = "reason_type")
    private LeaveReasonType reasonType;

    @Nationalized
    @Column(name = "custom_reason")
    private String customReason;

    @Column(name = "attachment_url")
    private String attachmentUrl;

    @Enumerated(EnumType.ORDINAL)
    @Builder.Default
    private LeaveRequestStatus status = LeaveRequestStatus.PENDING;

    @Column(name = "approved_by_teacher_id")
    private Integer approvedByTeacherId;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_schedule_id", insertable = false, updatable = false)
    private ClassSchedule classSchedule;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_teacher_id", insertable = false, updatable = false)
    private Teacher approvedByTeacher;
}
