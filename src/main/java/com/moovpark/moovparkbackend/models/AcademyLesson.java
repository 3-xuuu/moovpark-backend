package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AcademyLessonType;
import com.moovpark.moovparkbackend.models.enums.AcademyLessonAccessPolicy;
import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * AcademyLesson — 1 bài học. Đơn vị nhỏ nhất mà người học "hoàn thành".
 *
 * <p>WHY {@code attachmentId} là FK sang {@code attachments} thay vì lưu URL?
 * → Tái dụng nguyên storage layer đang chạy (Cloudinary + FileService), và xoá
 * file thì {@code ON DELETE SET NULL} giữ bài học không thành orphan.</p>
 *
 * <p>WHY có {@code practicePath}?
 * → Đây là thứ phân biệt Academy với một thư viện video: học xong mở thẳng màn
 * hình thật trong dashboard để làm ngay. Lưu path tương đối (vd
 * {@code /admin/classes}) chứ không lưu URL tuyệt đối — subdomain khác nhau giữa
 * môi trường dev/prod, FE tự ghép host.</p>
 */
@Entity
@Table(name = "academy_lessons",
        uniqueConstraints = @UniqueConstraint(name = "uq_academy_lesson_module_slug",
                columnNames = {"module_id", "slug"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyLesson extends BaseEntity {

    @Column(name = "module_id", nullable = false)
    private Integer moduleId;

    /** Unique trong phạm vi chương → route /course/{slug}/lesson/{lessonSlug}. */
    @Column(nullable = false, length = 160)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> titleI18n;

    @Enumerated(EnumType.STRING)
    @Column(name = "lesson_type", nullable = false, length = 20)
    @Builder.Default
    private AcademyLessonType lessonType = AcademyLessonType.ARTICLE;

    @Column(name = "content_html", columnDefinition = "TEXT")
    private String contentHtml;

    @Column(name = "content_html_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> contentHtmlI18n;

    /** YouTube unlisted / Vimeo. KHÔNG tự host video giai đoạn đầu (băng thông VPS). */
    @Column(name = "video_url", length = 500)
    private String videoUrl;

    @Column(name = "attachment_id")
    private Integer attachmentId;

    /** Deep-link tương đối vào dashboard MoovPark, vd "/admin/classes". */
    @Column(name = "practice_path", length = 255)
    private String practicePath;

    @Column(name = "practice_label", length = 160)
    private String practiceLabel;

    @Column(name = "practice_label_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> practiceLabelI18n;

    /** Learner track within a shared multi-role course. */
    @Enumerated(EnumType.STRING)
    @Column(name = "access_policy", nullable = false, length = 40)
    @Builder.Default
    private AcademyLessonAccessPolicy accessPolicy = AcademyLessonAccessPolicy.INHERIT_COURSE;

    /**
     * CSV of {@link com.moovpark.moovparkbackend.models.enums.DelegatedCapability}
     * values. Every declared capability is required. Empty means no delegation
     * requirement. CSV is deliberate: the set is tiny, read-heavy, and never joined.
     */
    @Column(name = "required_capabilities", length = 500)
    private String requiredCapabilities;

    @Column(name = "duration_sec", nullable = false)
    @Builder.Default
    private Integer durationSec = 0;

    /**
     * Bài xem thử: endpoint public trả full nội dung. Bài KHÔNG free preview phải
     * bị chặn ở SERVER (403), không chỉ ẩn ở FE.
     */
    @Column(name = "is_free_preview", nullable = false)
    @Builder.Default
    private Boolean isFreePreview = false;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
