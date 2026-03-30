package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AttendanceStatus;
import jakarta.persistence.*;
import lombok.*;

/**
 * Điểm danh (Attendance) — ghi nhận trạng thái tham gia của Student trong một ClassSchedule.
 * WHY: LeaveRequest liên kết optional — Attendance có thể tồn tại mà không cần đơn xin nghỉ.
 */
@Entity
@Table(name = "attendances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "class_schedule_id", nullable = false)
    private Integer classScheduleId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    private AttendanceStatus status;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "teacher_comment", columnDefinition = "TEXT")
    private String teacherComment;

    @Column(name = "leave_request_id")
    private Integer leaveRequestId;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_schedule_id", insertable = false, updatable = false)
    private ClassSchedule classSchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", insertable = false, updatable = false)
    private Student student;

    // WHY: RESTRICT ở DB — không xóa LeaveRequest khi còn Attendance tham chiếu
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_request_id", insertable = false, updatable = false)
    private LeaveRequest leaveRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
