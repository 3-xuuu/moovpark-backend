package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * AcademyQuiz — bài kiểm tra, gắn vào ĐÚNG MỘT trong hai nơi (loại trừ lẫn nhau,
 * ép bằng CHECK constraint ở migration V20260810_02):
 *
 * <ul>
 *   <li>{@code lessonId} — quiz của 1 bài học ({@code lessonType = QUIZ}), nằm
 *   đúng vị trí trong mục lục, tick hoàn thành như mọi bài khác.</li>
 *   <li>{@code courseId} — bài thi CUỐI KHOÁ, không thuộc chương nào. Điều kiện
 *   cổng sau khi 100% bài học, trước khi cấp chứng chỉ. Xem
 *   {@code AcademyLearnerServiceImpl#finalExamPassed}.</li>
 * </ul>
 */
@Entity
@Table(name = "academy_quizzes")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyQuiz extends BaseEntity {

    @Column(name = "lesson_id", unique = true)
    private Integer lessonId;

    @Column(name = "course_id", unique = true)
    private Integer courseId;

    /** Điểm tối thiểu để đạt, tính theo %. */
    @Column(name = "pass_score", nullable = false)
    @Builder.Default
    private Integer passScore = 70;

    /** 0 = không giới hạn số lần làm. */
    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 0;
}
