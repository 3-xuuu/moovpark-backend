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

    /** TC-B-14: reason entered by the teacher/staff member who rejected this request. */
    @Nationalized
    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "attachment_url")
    private String attachmentUrl;

    @Enumerated(EnumType.ORDINAL)
    @Builder.Default
    private LeaveRequestStatus status = LeaveRequestStatus.PENDING;

    @Column(name = "approved_by_teacher_id")
    private Integer approvedByTeacherId;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    /** Nhân viên (học vụ, lễ tân, chủ) duyệt/từ chối; null khi giáo viên xử lý hoặc đơn tự duyệt (A4-03). */
    @Column(name = "responded_by_user_id")
    private Integer respondedByUserId;

    /** Lần gửi gần nhất của phụ huynh (khác createdAt khi gửi lại sau khi bị từ chối). */
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** Thời điểm tính hạn báo trước: lần gửi gần nhất, hoặc lúc tạo với đơn cũ chưa có giá trị. */
    public LocalDateTime effectiveSubmittedAt() {
        return submittedAt != null ? submittedAt : getCreatedAt();
    }

    /** Đơn báo trước đủ hạn của chính sách {@code leave.autoApproveNoticeHours} nên hệ thống duyệt luôn. */
    @Column(name = "auto_approved", nullable = false)
    private boolean autoApproved;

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
