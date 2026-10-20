package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Nhật ký sửa điểm danh của nhân viên có thẩm quyền ngoài cửa sổ sửa tự do của giáo viên (A4-04). Append-only: ai sửa,
 * từ trạng thái nào sang trạng thái nào, vì lý do gì.
 */
@Entity
@Table(name = "attendance_corrections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttendanceCorrection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "class_schedule_id", nullable = false)
    private Integer classScheduleId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "old_status", length = 32)
    private String oldStatus;

    @Column(name = "new_status", nullable = false, length = 32)
    private String newStatus;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "corrected_by_user_id", nullable = false)
    private Integer correctedByUserId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
