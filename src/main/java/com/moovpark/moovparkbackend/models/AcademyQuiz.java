package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * AcademyQuiz — bài kiểm tra gắn 1-1 với một bài học có {@code lessonType = QUIZ}.
 *
 * <p>WHY gắn vào bài học thay vì vào khoá/chương? Bài kiểm tra phải nằm đúng vị
 * trí trong mục lục và được tick hoàn thành như mọi bài khác. Gắn ở cấp khoá sẽ
 * tạo ra loại nội dung thứ hai nằm ngoài cây bài học — kéo theo thứ tự riêng,
 * tiến độ riêng và một nhánh if trong mọi màn hình.</p>
 */
@Entity
@Table(name = "academy_quizzes")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyQuiz extends BaseEntity {

    @Column(name = "lesson_id", nullable = false, unique = true)
    private Integer lessonId;

    /** Điểm tối thiểu để đạt, tính theo %. */
    @Column(name = "pass_score", nullable = false)
    @Builder.Default
    private Integer passScore = 70;

    /** 0 = không giới hạn số lần làm. */
    @Column(name = "max_attempts", nullable = false)
    @Builder.Default
    private Integer maxAttempts = 0;
}
