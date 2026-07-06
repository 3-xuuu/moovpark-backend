package com.moovpark.moovparkbackend.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * AiSuggestedQuestion — câu hỏi gợi ý do center/complex tự thiết lập cho Moov AI.
 *
 * <p>AI service đọc danh sách này (qua ai-context slice) để hiển thị gợi ý cho
 * visitor bấm nhanh. Tối đa 5 câu/partner (enforce ở service).</p>
 *
 * WHY mirror {@link Faq} (source + i18n)?
 *   → Gợi ý hiển thị cho khách theo ngôn ngữ của họ → auto-dịch 6 lang qua
 *     TranslationListener, y hệt Faq/Testimonial. Chỉ 1 field dịch (question).
 */
@Entity
@Table(name = "ai_suggested_questions")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AiSuggestedQuestion extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, columnDefinition = "VARCHAR(500)")
    private String question;

    /** I18n cache cho question — JSON {"vi":"...","en":"...",...}. Source = field {@code question}. */
    @Column(name = "question_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> questionI18n;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;
}
