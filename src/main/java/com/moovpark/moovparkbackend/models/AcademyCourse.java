package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * AcademyCourse — 1 khoá học trên academy.moovpark.com.
 *
 * <p>WHY mirror {@link BlogPost} (cột {@code x} + {@code x_i18n})?
 * → Cùng mô hình nội dung công khai đa ngữ: admin nhập 1 ngôn ngữ nguồn, Azure
 * dịch 5 ngôn ngữ còn lại vào {@code *_i18n} qua TranslationListener, endpoint
 * public pick theo lang người xem. Tái dụng nguyên pipeline đã chạy production.</p>
 *
 * <p>WHY {@code partnerId} nullable?
 * → NULL = khoá do MoovPark phát hành, mọi tenant đều thấy. NOT NULL = khoá riêng
 * của 1 trung tâm (Phase 7). Một cột nullable rẻ hơn nhiều so với 2 bảng song song
 * cùng schema.</p>
 *
 * <p>WHY denormalize {@code lessonCount} + {@code estimatedMin}?
 * → Catalog render hàng chục card cùng lúc; tính lại bằng COUNT/SUM cho mỗi card
 * là N+1 kinh điển. Hai cột này được service cập nhật mỗi khi thêm/xoá/sửa bài.</p>
 */
@Entity
@Table(name = "academy_courses")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyCourse extends BaseEntity {

    /** URL-friendly key, unique toàn cục → route /course/{slug}. */
    @Column(nullable = false, length = 160, unique = true)
    private String slug;

    @Column(nullable = false)
    private String title;

    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> titleI18n;

    /** Tóm tắt ngắn hiện ở card catalog. */
    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "summary_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> summaryI18n;

    /** Mô tả dài (HTML) ở trang landing khoá. */
    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "description_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> descriptionI18n;

    @Column(name = "cover_image_url", length = 500)
    private String coverImageUrl;

    /**
     * CSV role: "CENTER,TEACHER,PARENT...".
     *
     * <p>Nghĩa của cột phụ thuộc {@link #accessMode}: với {@code OPEN} nó chỉ là
     * gợi ý hiển thị (khoá vẫn mở cho mọi người), với {@code ROLE_LOCKED} nó là
     * danh sách vai trò DUY NHẤT được học. Vẫn không cần bảng nối — quan hệ này
     * đọc nhiều ghi hiếm và không bao giờ join nghiệp vụ.</p>
     */
    @Column(name = "audience_roles", length = 255)
    private String audienceRoles;

    /**
     * OPEN (mặc định) = ai cũng học; ROLE_LOCKED = chỉ vai trò trong
     * {@link #audienceRoles}.
     *
     * <p>WHY mặc định OPEN: khoá đã tồn tại trước khi có cột này khai
     * {@code audienceRoles} theo nghĩa "viết cho ai", không phải theo nghĩa phân
     * quyền. Mặc định ROLE_LOCKED sẽ khoá ngược toàn bộ dữ liệu cũ ngay lúc
     * deploy.</p>
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "access_mode", nullable = false, length = 20)
    @Builder.Default
    private AcademyAccessMode accessMode = AcademyAccessMode.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private AcademyCourseLevel level = AcademyCourseLevel.BEGINNER;

    @Column(name = "source_lang", nullable = false, length = 8)
    @Builder.Default
    private String sourceLang = "vi";

    /** NULL = khoá global của MoovPark; NOT NULL = khoá riêng của tenant (Phase 7). */
    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "is_published", nullable = false)
    @Builder.Default
    private Boolean isPublished = false;

    /** Bắt buộc hoàn thành trước khi vận hành — thay attachments.mandatory ở Phase 5. */
    @Column(name = "is_mandatory", nullable = false)
    @Builder.Default
    private Boolean isMandatory = false;

    @Column(name = "estimated_min", nullable = false)
    @Builder.Default
    private Integer estimatedMin = 0;

    @Column(name = "lesson_count", nullable = false)
    @Builder.Default
    private Integer lessonCount = 0;

    @Column(name = "certificate_template_id")
    private Integer certificateTemplateId;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
