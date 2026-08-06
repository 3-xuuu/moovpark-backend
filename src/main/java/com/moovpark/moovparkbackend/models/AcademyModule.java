package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.utils.JsonMapConverter;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

/**
 * AcademyModule — chương trong 1 khoá học. Chỉ là nhóm để gom bài, không mang
 * nghiệp vụ riêng.
 *
 * <p>WHY vẫn tách bảng thay vì cột {@code module_name} trên lesson?
 * → Chương cần thứ tự riêng và tiêu đề dịch được. Nhét vào lesson sẽ nhân bản
 * tiêu đề chương ở mọi bài và không sắp xếp chương độc lập được.</p>
 */
@Entity
@Table(name = "academy_modules")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AcademyModule extends BaseEntity {

    @Column(name = "course_id", nullable = false)
    private Integer courseId;

    @Column(nullable = false)
    private String title;

    @Column(name = "title_i18n", columnDefinition = "TEXT")
    @Convert(converter = JsonMapConverter.class)
    private Map<String, String> titleI18n;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
