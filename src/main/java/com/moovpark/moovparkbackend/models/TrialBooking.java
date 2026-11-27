package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Lượt học thử của một lead vào một buổi thật của lớp bật {@code allow_trial} (V58, docs/VONG_DOI_HOC_VIEN_PLAN.md L3).
 * Chiếm một chỗ của buổi. Sau buổi, giáo viên ghi nhận xét ngắn + đề xuất khoá. Nhận xét ở lại lead, KHÔNG vào học bạ.
 */
@Entity
@Table(name = "trial_bookings")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TrialBooking extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    /** Node sở hữu lớp. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "lead_id", nullable = false)
    private Integer leadId;

    /** Học viên mà lead đã chuyển thành (gắn khi chuyển chính thức); null nếu lead chưa chuyển. */
    @Column(name = "student_id")
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "class_schedule_id", nullable = false)
    private Integer classScheduleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    @Builder.Default
    private TrialBookingStatus status = TrialBookingStatus.BOOKED;

    @Column(name = "teacher_feedback", columnDefinition = "TEXT")
    private String teacherFeedback;

    @Column(name = "recommended_course_id")
    private Integer recommendedCourseId;

    @Column(name = "feedback_by_user_id")
    private Integer feedbackByUserId;

    @Column(name = "feedback_at")
    private LocalDateTime feedbackAt;

    /** Đã nhắc lead trước giờ học thử (V59); null = chưa. */
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;
}
