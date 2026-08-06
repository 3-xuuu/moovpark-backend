package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * AcademyQuizQuestion — 1 câu hỏi.
 *
 * <p>WHY {@code optionsJson} là chuỗi JSON thô, không phải bảng options riêng?
 * Lựa chọn không có vòng đời độc lập: luôn được đọc và ghi cùng câu hỏi cha,
 * không ai truy vấn hay sửa một đáp án lẻ. Một bảng riêng chỉ thêm join.</p>
 *
 * <p><b>Cảnh báo bảo mật:</b> cột này chứa cờ {@code correct}. DTO trả cho người
 * học PHẢI lọc bỏ — xem AcademyQuizService.</p>
 */
@Entity
@Table(name = "academy_quiz_questions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyQuizQuestion extends BaseEntity {

    @Column(name = "quiz_id", nullable = false)
    private Integer quizId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String question;

    @Column(name = "question_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> questionI18n;

    /** JSON: {@code [{"key":"A","text":"...","correct":true}, ...]} */
    @Column(name = "options_json", nullable = false, columnDefinition = "TEXT")
    private String optionsJson;

    /** Giải thích hiện ở màn kết quả — dạy được nhiều hơn là chỉ báo đúng/sai. */
    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "explanation_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> explanationI18n;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
