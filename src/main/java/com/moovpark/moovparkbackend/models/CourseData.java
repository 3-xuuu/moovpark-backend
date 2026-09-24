package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CourseData â€” Dá»¯ liá»‡u catalog/marketing má»Ÿ rá»™ng cá»§a Course.c
 */
@Entity
@Table(name = "course_datas")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class CourseData extends BaseEntity {

    @Column(columnDefinition = "TEXT")
    private String introduction;

    /** I18n cache cho introduction â€” JSON {"vi":"...","en":"...",...}. Source = field {@code introduction}. */
    @Column(name = "introduction_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private Map<String, String> introductionI18n;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "course_id", nullable = false)
    private Integer courseId;

    @Column(name = "category_id")
    private Integer categoryId;

    @Column(name = "level_id")
    private Integer levelId;

    @Column(name = "image_url")
    private String imageUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "gallery", columnDefinition = "TEXT")
    private List<String> gallery;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_fields", columnDefinition = "TEXT")
    @Builder.Default
    private Map<String, List<String>> extraFields = new HashMap<>();

    /** i18n cache keyed by CourseExtraFieldsI18n composite field keys. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_fields_i18n", columnDefinition = "TEXT")
    private Map<String, Map<String, String>> extraFieldsI18n;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
