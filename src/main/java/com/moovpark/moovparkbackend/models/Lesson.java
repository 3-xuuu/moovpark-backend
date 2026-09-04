package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Lesson â€” BÃ i há»c thuá»™c Course.
 * WHY: Attachments dÃ¹ng polymorphic Attachment (AttachableType.LESSON).
 */
@Entity
@Table(name = "lessons")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Lesson extends BaseEntity {

    @Column(name = "course_id", nullable = false)
    private int courseId;

    @Column(name = "title", columnDefinition = "VARCHAR(255)")
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // --- i18n cache (JSON {"vi":"...","en":"...",...}) — pattern như BlogPost/Faq.
    //     Auto-dịch qua TranslationListener khi save; serve localized qua LocalizationHelper.pick.

    /** I18n cache cho title. */
    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> titleI18n;

    /** I18n cache cho content (nội dung/hoạt động buổi học). */
    @Column(name = "content_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> contentI18n;

    /** I18n cache cho description. */
    @Column(name = "description_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> descriptionI18n;

    // --- Relationship ---

    /**
     * FALSE = an khoi trang public. Khong dong toi quyen xem trong admin.
     *
     * <p>WHY can cot nay? Truy van public truoc day khong loc gi — moi bai hoc vua tao,
     * ke ca ban dang soan do, len web ngay lap tuc va center khong co cach nao an di.</p>
     */
    @Column(name = "is_visible", nullable = false)
    @Builder.Default
    private boolean isVisible = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
