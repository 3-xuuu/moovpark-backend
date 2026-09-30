package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.BatchSize;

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

    /**
     * Canonical skill key để nối cùng một năng lực qua các template khác nhau.
     * Nullable cho template legacy đến khi admin xác nhận mapping AI đề xuất.
     */
    @Column(name = "skill_key", length = 64)
    private String skillKey;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    /**
     * Criteria thuộc section. Cascade ALL + orphanRemoval: section là sub-aggregate,
     * lưu/xoá theo section. @OrderBy giữ thứ tự builder.
     *
     * <p>WHY {@code @BatchSize}: ReportTemplate.sections đã được fetch eager qua
     * EntityGraph, còn criteria để lazy (tránh MultipleBagFetchException khi fetch
     * 2 bag lồng nhau). BatchSize gom việc nạp criteria của nhiều section thành 1
     * câu {@code WHERE section_id IN (...)} → 2 query thay vì N+1.</p>
     */
    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    @OrderBy("sortOrder ASC, id ASC")
    @BatchSize(size = 100)
    @Builder.Default
    private List<ReportTemplateCriterion> criteria = new ArrayList<>();
}
