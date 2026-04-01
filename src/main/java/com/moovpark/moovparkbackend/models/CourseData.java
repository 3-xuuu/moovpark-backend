package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dữ liệu khóa học mở rộng (CourseData) — lưu thông tin catalog/marketing của Course.
 * WHY: ExtraFields là Map<String, List<String>> được serialize thành JSON column.
 *      Dùng @JdbcTypeCode(SqlTypes.JSON) của Hibernate 6 thay vì custom converter —
 *      hiện đại hơn, tự động serialize/deserialize, không cần đăng ký ValueComparer như EF Core.
 */
@Entity
@Table(name = "course_datas")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseData {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(columnDefinition = "TEXT")
    private String introduction;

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

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    // WHY: JSON type mapping — Hibernate 6 native, không cần custom converter
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extra_fields", columnDefinition = "NVARCHAR(MAX)")
    @Builder.Default
    private Map<String, List<String>> extraFields = new HashMap<>();

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", insertable = false, updatable = false)
    private Course course;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
