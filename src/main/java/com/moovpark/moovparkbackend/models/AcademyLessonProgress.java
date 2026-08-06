package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * AcademyLessonProgress — tiến độ của 1 bài trong 1 lượt ghi danh.
 *
 * <p>WHY gắn vào {@code enrollmentId} chứ không vào {@code userId}?
 * → Enrollment đã mang cặp (user, course). Gắn vào enrollment giúp
 * {@code ON DELETE CASCADE} dọn sạch khi huỷ ghi danh, và tránh trạng thái mồ côi
 * kiểu "có tiến độ bài nhưng không ghi danh khoá".</p>
 *
 * <p>{@code completedAt} NULL = đã mở nhưng chưa xong (dùng cho video xem dở).</p>
 */
@Entity
@Table(name = "academy_lesson_progress",
        uniqueConstraints = @UniqueConstraint(name = "uq_academy_progress",
                columnNames = {"enrollment_id", "lesson_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyLessonProgress extends BaseEntity {

    @Column(name = "enrollment_id", nullable = false)
    private Integer enrollmentId;

    @Column(name = "lesson_id", nullable = false)
    private Integer lessonId;

    @Column(name = "watched_sec", nullable = false)
    @Builder.Default
    private Integer watchedSec = 0;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
