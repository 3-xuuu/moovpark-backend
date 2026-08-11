package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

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

    /**
     * Tiền tố composite key của {@link #optionsI18n}.
     *
     * <p>Đặt ở entity vì cả đường GHI (AcademyQuizServiceImpl phát sự kiện dịch)
     * lẫn đường ĐỌC (TranslationListener merge kết quả) đều phải dùng đúng một
     * chuỗi. Hai bên tự hardcode "option." riêng thì lệch một ký tự là bản dịch
     * ghi vào khoá không ai đọc, và im lặng hoàn toàn.</p>
     */
    public static final String OPTION_FIELD_PREFIX = "option.";

    /** Composite key của một lựa chọn: {@code "option.A"}. */
    public static String optionFieldKey(String optionKey) {
        return OPTION_FIELD_PREFIX + optionKey;
    }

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

    /**
     * Bản dịch nội dung lựa chọn — Map&lt;compositeKey, Map&lt;lang, text&gt;&gt;,
     * compositeKey = {@code "option.<key>"} (option.A, option.B...).
     *
     * <p>WHY tách khỏi {@link #optionsJson} thay vì nhét bản dịch vào cùng?
     * {@code optionsJson} mang cờ {@code correct} — dữ liệu CHẤM ĐIỂM. Trộn bản
     * dịch vào đó khiến mỗi lần Azure ghi kết quả là một lần ghi đè lên cấu trúc
     * đáp án đúng; một lỗi serialize là sai kết quả chấm của mọi người học. Tách
     * ra thì đường dịch không bao giờ chạm vào dữ liệu chấm điểm.</p>
     *
     * <p>WHY khoá theo {@code key} của lựa chọn chứ không theo vị trí trong mảng?
     * Người soạn chèn thêm hoặc xoá một lựa chọn giữa chừng là chuyện thường; lưu
     * theo vị trí sẽ khiến bản dịch lệch sang đáp án khác mà không có gì báo.</p>
     *
     * <p>Mirror {@code about_pages.blocks_i18n} — cùng cách merge từng khoá con
     * trong TranslationListener.</p>
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "options_i18n", columnDefinition = "TEXT")
    private Map<String, Map<String, String>> optionsI18n;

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
