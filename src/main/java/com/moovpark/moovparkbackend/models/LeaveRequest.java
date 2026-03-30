package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.LeaveReasonType;
import com.moovpark.moovparkbackend.models.enums.LeaveRequestStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Đơn xin nghỉ (LeaveRequest) — phụ huynh/học sinh gửi để teacher duyệt.
 * ApprovedByTeacher được cấu hình OnDelete=NoAction để tránh xung đột cascade
 * khi Teacher bị deactivate (không xóa đơn nghỉ đã tạo).
 */
@Entity
@Table(name = "leave_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "class_schedule_id", nullable = false)
    private Integer classScheduleId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "parent_id")
    private Integer parentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason_type")
    private LeaveReasonType reasonType;

    @Column(name = "custom_reason", columnDefinition = "TEXT")
    private String customReason;

    @Column(name = "attachment_url")
    private String attachmentUrl;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private LeaveRequestStatus status = LeaveRequestStatus.PENDING;

    @Column(name = "approved_by_teacher_id")
    private Integer approvedByTeacherId;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_schedule_id", insertable = false, updatable = false)
    private ClassSchedule classSchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Parent parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_teacher_id", insertable = false, updatable = false)
    private Teacher approvedByTeacher;
}
