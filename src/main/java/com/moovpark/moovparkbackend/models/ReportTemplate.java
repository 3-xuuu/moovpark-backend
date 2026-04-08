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

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "course_id")
    private Integer courseId;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;
}
