package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Partner — Aggregate Root cho Center, Partner, PartnerMoovPass.
 * <p>
 * WHY: .NET tách thành 3 bảng (centers, partners, partner_moov_passes) với ~95% fields trùng nhau.
 * Java refactor gộp thành 1 entity duy nhất, phân biệt qua {@link PartnerType}.
 * <ul>
 *   <li>CENTER  → trung tâm điều hành (top-level, parentId = null)</li>
 *   <li>PARTNER → chi nhánh (parentId trỏ về CENTER)</li>
 *   <li>MOOVPASS → đơn vị cung cấp dịch vụ MoovPass (parentId trỏ về CENTER)</li>
 * </ul>
 * <p>
 * Consolidation:
 * <ul>
 *   <li>partner_bank_infos → {@link #bankAccounts} JSONB (cùng lifecycle, max 1-2 records)</li>
 *   <li>center_key_configs → {@link #passConfigs} JSONB (pricing config, max 3 records)</li>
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

    @Enumerated(EnumType.STRING)
    private PartnerStatus status;

    @Column(name = "country_id")
    private Integer countryId;

    private String image;

    // --- Verification & Trial ---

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

    // --- Subscription ---

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /** WHY: Thiếu trong lần migrate trước — .NET Partner.SubscriptionExpiry. */
    @Column(name = "subscription_expiry")
    private LocalDateTime subscriptionExpiry;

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

    // --- JSONB: Consolidated from partner_bank_infos ---

    /**
     * WHY: PartnerBankInfo chia sẻ cùng lifecycle với Partner, mỗi partner chỉ có 1-2 bank accounts.
     * Không cần bảng riêng — JSONB column loại bỏ JOIN không cần thiết.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_accounts", columnDefinition = "NVARCHAR(MAX)")
    @Builder.Default
    private List<BankAccount> bankAccounts = new ArrayList<>();

    // --- JSONB: Consolidated from center_key_configs ---

    /**
     * WHY: CenterKeyConfig là pricing config, mỗi partner tối đa 3 records (Entry/Day/Session).
     * Không ai query config độc lập — luôn load cùng Partner.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pass_configs", columnDefinition = "NVARCHAR(MAX)")
    @Builder.Default
    private List<PassConfig> passConfigs = new ArrayList<>();

    // ──────────────────── Domain Behavior ────────────────────

    /** WHY: .NET IsCenter flag → Java derives from PartnerType. */
    @Transient
    public boolean isCenter() {
        return type == PartnerType.CENTER;
    }

    /**
     * WHY: Center-awareness — resolve "root" center ID for scoping queries.
     * CENTER → own id. PARTNER/MOOVPASS → parentId (which points to CENTER).
     */
    @Transient
    public Integer resolveCenterId() {
        return isCenter() ? getId() : parentId;
    }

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
