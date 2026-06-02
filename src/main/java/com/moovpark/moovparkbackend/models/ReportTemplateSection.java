package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * ReportTemplateSection — nhóm tiêu chí trong 1 report template.
 *
 * <p>Ví dụ (theo PDF Mount RACKET): "SPORTS DEVELOPMENT (TENNIS)",
 * "COGNITIVE DEVELOPMENT", "OTHER PHYSICAL DEVELOPMENT".</p>
 *
 * <p>WHY entity con (không JSON): builder kéo-thả cần sort_order ổn định +
 * query/analytics theo criteria sau này. Lifecycle gắn chặt template (xoá
 * template → xoá section) nên là phần của aggregate ReportTemplate.</p>
 */
@Entity
@Table(name = "report_template_sections")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplateSection extends BaseEntity {

    @Column(name = "heading", nullable = false)
    private String heading;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    /**
     * Criteria thuộc section. Cascade ALL + orphanRemoval: section là sub-aggregate,
     * lưu/xoá theo section. @OrderBy giữ thứ tự builder.
     */
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    @OrderBy("sortOrder ASC, id ASC")
    @Builder.Default
    private List<ReportTemplateCriterion> criteria = new ArrayList<>();
}
