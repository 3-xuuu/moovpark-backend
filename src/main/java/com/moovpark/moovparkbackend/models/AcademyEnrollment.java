package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AcademyEnrollmentStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * AcademyEnrollment — 1 người học ghi danh 1 khoá.
 *
 * <p>WHY gắn cả {@code userId} lẫn {@code partnerId}?
 * → {@code userId} là ai đang học; {@code partnerId} denorm để trả lời "trung tâm
 * X đã đào tạo bao nhiêu nhân sự" bằng một query, không phải join ngược
 * users→staffs→partners.</p>
 *
 * <p>WHY {@code progressPct} lưu sẵn thay vì tính khi đọc?
 * → Màn "Học của tôi" render nhiều khoá cùng lúc; đếm lesson_progress cho từng
 * khoá mỗi lần đọc là N+1. Service cập nhật cột này tại thời điểm tick hoàn thành
 * — ghi hiếm, đọc nhiều.</p>
 */
@Entity
@Table(name = "academy_enrollments",
        uniqueConstraints = @UniqueConstraint(name = "uq_academy_enroll_user_course",
                columnNames = {"user_id", "course_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyEnrollment extends BaseEntity {

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "course_id", nullable = false)
    private Integer courseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AcademyEnrollmentStatus status = AcademyEnrollmentStatus.IN_PROGRESS;

    @Column(name = "progress_pct", nullable = false)
    @Builder.Default
    private Integer progressPct = 0;

    /** Bài học dở → nút "Tiếp tục học". */
    @Column(name = "last_lesson_id")
    private Integer lastLessonId;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
