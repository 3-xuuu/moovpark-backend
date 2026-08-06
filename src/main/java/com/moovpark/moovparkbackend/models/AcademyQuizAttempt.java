package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * AcademyQuizAttempt — 1 lượt làm bài.
 *
 * <p>WHY giữ MỌI lượt thay vì chỉ lượt tốt nhất? Số lần làm lại là tín hiệu duy
 * nhất cho biết nội dung nào khó hiểu. Ghi đè để tiết kiệm vài dòng là vứt đi dữ
 * liệu nói lên chất lượng bài giảng.</p>
 */
@Entity
@Table(name = "academy_quiz_attempts")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyQuizAttempt extends BaseEntity {

    @Column(name = "enrollment_id", nullable = false)
    private Integer enrollmentId;

    @Column(name = "quiz_id", nullable = false)
    private Integer quizId;

    /** Điểm theo %, chấm ở SERVER. */
    @Column(nullable = false)
    @Builder.Default
    private Integer score = 0;

    @Column(nullable = false)
    @Builder.Default
    private Boolean passed = false;

    /** JSON: {@code {"<questionId>": ["A","C"]}} — để người học xem lại bài làm. */
    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;
}
