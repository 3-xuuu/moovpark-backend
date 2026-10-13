package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.FrameworkStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Một phiên bản của khung đánh giá (V55, docs/HOC_BA_DIEN_TU_PLAN.md H2). Nội dung khung là tài liệu JSON trong
 * {@link #definition}; bản {@code PUBLISHED} bất biến — muốn đổi phải tạo phiên bản mới cùng {@link #lineageId}.
 */
@Entity
@Table(name = "assessment_frameworks")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AssessmentFramework extends BaseEntity {

    @Column(name = "root_tenant_id", nullable = false)
    private Integer rootTenantId;

    /** Gom các phiên bản của cùng một khung. */
    @Column(name = "lineage_id", nullable = false)
    private UUID lineageId;

    @Column(nullable = false)
    private int version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    @Builder.Default
    private FrameworkStatus status = FrameworkStatus.DRAFT;

    @Column(nullable = false, length = 200)
    private String name;

    /** Gói quốc gia khung được dựng từ đó (H3); null nếu tự soạn. */
    @Column(name = "pack_key", length = 64)
    private String packKey;

    /** Khoá khung áp dụng cho; null = dùng chung. */
    @Column(name = "course_id")
    private Integer courseId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String definition;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "published_by_user_id")
    private Integer publishedByUserId;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    public boolean isDraft() {
        return status == FrameworkStatus.DRAFT;
    }
}
