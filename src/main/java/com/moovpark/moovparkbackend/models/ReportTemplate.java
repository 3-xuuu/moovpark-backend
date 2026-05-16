package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * ReportTemplate — Template mẫu nhận xét của Partner/Course.
 * WHY: Mỗi Course có thể có nhiều tiêu chí đánh giá (template metrics),
 * Teacher dùng các template này khi tạo Report cho Student.
 */
@Entity
@Table(name = "report_templates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ReportTemplate extends BaseEntity {

    /**
     * Root tenant (Complex/Center) so huu template (V20260516).
     *
     * <p>WHY chuyen tu partner (zone) -> root: template chuan hoa cho ca Complex
     * de teacher cross-zone dung 1 bo nhat quan. Truoc day zone admin tao
     * template -> teacher mobile khong thay (filter sai partnerId).</p>
     */
    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    @Column(name = "course_id")
    private Integer courseId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "root_tenant_id", insertable = false, updatable = false)
    private Partner rootTenant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
