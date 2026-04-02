package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Partner — Aggregate Root cho Center, Partner, PartnerMoovPass.
 * <p>
 * WHY: .NET tách thành 3 bảng (centers, partners, partner_moov_passes) với ~95% fields trùng nhau.
 * Java refactor gộp thành 1 entity duy nhất, phân biệt qua {@link PartnerType}.
 * <ul>
 *   <li>CENTER → trung tâm điều hành (top-level, parentId = null)</li>
 *   <li>PARTNER → chi nhánh (parentId trỏ về CENTER)</li>
 *   <li>MOOVPASS → đơn vị cung cấp dịch vụ MoovPass (parentId trỏ về CENTER)</li>
 * </ul>
 */
@Entity
@Table(name = "partners")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Partner extends BaseEntity {

    @Column(name = "user_id")
    private Integer userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "partner_type", nullable = false)
    @Builder.Default
    private PartnerType type = PartnerType.PARTNER;

    @Column(nullable = false)
    private String name;

    private String address;
    private String phone;
    private String email;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(columnDefinition = "TEXT")
    private String introduction;

    /** Pending / Activate / Approved / Rejected */
    @Enumerated(EnumType.STRING)
    private PartnerStatus status;

    @Column(name = "country_id")
    private Integer countryId;

    private String image;

    // --- Verification & Trial (từ PartnerMoovPass) ---

    @Column(name = "is_verified")
    @Builder.Default
    private boolean isVerified = false;

    @Column(name = "is_trial")
    @Builder.Default
    private Boolean isTrial = false;

    @Column(name = "trial_start_date")
    private LocalDateTime trialStartDate;

    @Column(name = "trial_end_date")
    private LocalDateTime trialEndDate;

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /**
     * WHY: Giữ lại isCenter flag từ .NET legacy — dùng CÙNG với PartnerType 
     * để backward-compatible với code query cũ.
     */
    @Column(name = "is_center")
    @Builder.Default
    private boolean isCenter = false;

    // --- Self-referencing hierarchy ---

    /**
     * WHY: parentId thay thế centerId từ .NET — 
     * Partner/MoovPass trỏ về Center cha thông qua self-referencing FK.
     */
    @Column(name = "parent_id")
    private Integer parentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Partner parent;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Partner> children = new ArrayList<>();

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Teacher> teachers = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Parent> parents = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassEntity> classes = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Course> courses = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Staff> staffs = new ArrayList<>();

    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportTemplate> reportTemplates = new ArrayList<>();
}
