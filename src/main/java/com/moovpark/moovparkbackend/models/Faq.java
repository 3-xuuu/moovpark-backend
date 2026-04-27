package com.moovpark.moovparkbackend.models;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "faqs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Faq extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, columnDefinition = "NVARCHAR(500)")
    private String question;

    /** I18n cache cho question. */
    @Column(name = "question_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> questionI18n;

    @Column(nullable = false, columnDefinition = "NVARCHAR(MAX)")
    private String answer;

    /** I18n cache cho answer. */
    @Column(name = "answer_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> answerI18n;

    @Column(name = "display_order")
    @Builder.Default
    private Integer displayOrder = 0;

    @JsonProperty("isActive")
    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;
}
