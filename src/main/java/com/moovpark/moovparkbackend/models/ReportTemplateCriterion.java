package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * ReportTemplateCriterion — 1 tiêu chí đánh giá trong section.
 *
 * <p>Ví dụ: "Able to control the ball well", "Able to have a good grip".</p>
 *
 * <p>{@code ratingType} quyết định teacher chấm thế nào khi fill report (Phase
 * sau): CHECK (đạt/chưa), STARS (1–5 sao), SCALE_1_5 (thang điểm), TEXT (tự luận).
 * Phase 1 chỉ định nghĩa cấu trúc — chưa fill.</p>
 */
@Entity
@Table(name = "report_template_criteria")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplateCriterion extends BaseEntity {

    @Column(name = "label", nullable = false, length = 500)
    private String label;

    // WHY String + default 'CHECK' (không enum cứng ở DB): mở rộng kiểu chấm
    // không cần migration; validate giá trị hợp lệ ở tầng service.
    @Column(name = "rating_type", nullable = false, length = 20)
    @Builder.Default
    private String ratingType = "CHECK";

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
