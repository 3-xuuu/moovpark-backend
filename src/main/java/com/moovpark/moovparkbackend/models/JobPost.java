package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.JobPostStatus;
import com.moovpark.moovparkbackend.models.enums.JobRoleKind;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.time.LocalDateTime;

/**
 * JobPost — 1 tin tuyển dụng do center/complex đăng, hiển thị công khai trên
 * talent.moovpark.com khi status=PUBLISHED.
 *
 * WHY partnerId (không rootTenantId denormalize như Teacher): v1 recruitment
 * chỉ root (CENTER/COMPLEX) đăng tin, chưa mở delegation xuống zone — xem
 * project_branch_delegation. partnerId ở đây LUÔN là root.
 */
@Entity
@Table(name = "job_posts")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class JobPost extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_kind", nullable = false, length = 20)
    private JobRoleKind roleKind;

    /** Chỉ dùng khi roleKind = OTHER — tên nhóm vai trò do trung tâm tự gõ. */
    @Nationalized
    @Column(name = "role_other", length = 100)
    private String roleOther;

    @Nationalized
    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType;

    @Column(name = "salary_min")
    private Integer salaryMin;

    @Column(name = "salary_max")
    private Integer salaryMax;

    @Column(name = "salary_currency", length = 10)
    private String salaryCurrency;

    @Column(nullable = false, length = 2)
    private String country;

    @Nationalized
    @Column(length = 120)
    private String province;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String description;

    /** Mỗi dòng 1 ý — parse bằng split("\n") ở DTO layer, không cần bảng con. */
    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String requirements;

    @Nationalized
    @Column(columnDefinition = "TEXT")
    private String benefits;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private JobPostStatus status = JobPostStatus.DRAFT;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "view_count", nullable = false)
    @Builder.Default
    private Integer viewCount = 0;

    // ──────────────────────── Domain Behavior ────────────────────────

    public void publish() {
        this.status = JobPostStatus.PUBLISHED;
        this.publishedAt = LocalDateTime.now();
    }

    public void close() {
        this.status = JobPostStatus.CLOSED;
    }

    public void incrementViewCount() {
        this.viewCount = (this.viewCount == null ? 0 : this.viewCount) + 1;
    }
}
