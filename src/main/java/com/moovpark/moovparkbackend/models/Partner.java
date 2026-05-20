package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ComplexModel;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Partner — Aggregate Root cho Center, Partner, PartnerMoovPass.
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

    /**
     * Mô hình Complex — chỉ áp dụng khi type=COMPLEX.
     * WHY nullable + default STANDARD qua logic thay vì DB?
     * -> Partner non-COMPLEX không quan tâm field này, giữ null để tiết kiệm index.
     *    FE resolve null → 'STANDARD' khi render template.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "complex_model", length = 20)
    private ComplexModel complexModel;

    @Column(nullable = false, columnDefinition = "NVARCHAR(255)")
    private String name;

    /**
     * Slug dùng cho subdomain routing: [slug].moovpark.com.
     *
     * WHY unique + nullable=true?
     * -> Unique để đảm bảo 1 subdomain = 1 Partner (tránh xung đột).
     *    Nullable để Partner legacy chưa có slug vẫn hoạt động; auto-provision
     *    khi upgrade lên gói trả phí thông qua {@code TenantService.ensureSlug()}.
     */
    @Column(unique = true, length = 100, columnDefinition = "VARCHAR(100)")
    private String slug;

    @Column(columnDefinition = "NVARCHAR(255)")
    private String address;
    private String phone;
    private String email;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String introduction;

    /**
     * I18n cache cho introduction — JSON {"en":"...","zh":"...","th":"...","id":"...","ms":"..."}.
     *
     * WHY tach field rieng thay vi gop vao introduction?
     *   → introduction la SOURCE (admin nhap 1 lang). i18n la cache dich tu Azure,
     *     refresh moi khi source thay doi. Tach giup:
     *     1. Truy van legacy code (introduction == null check) khong bi pha.
     *     2. Source vs translated phan biet ro: source canonical (admin sua duoc),
     *        translated derived (auto, user khong sua truc tiep — Hướng B).
     */
    @Column(name = "introduction_i18n", columnDefinition = "NVARCHAR(MAX)")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> introductionI18n;

    /**
     * Lang code cua noi dung nguon ("vi" | "en" | "zh" | "th" | "id" | "ms").
     * Default null → service layer dung "vi" (Moovpark home market).
     *
     * WHY luu source lang?
     *   → Azure can biet from-lang de dich chinh xac. Tenant Sing nhap "en" se
     *     khac tenant VN nhap "vi". Khong store thi phai detect moi lan → ton
     *     them Azure detect call.
     */
    @Column(name = "source_lang", length = 8)
    @Builder.Default
    private String sourceLang = "vi";

    @Enumerated(EnumType.STRING)
    private PartnerStatus status;

    @Column(name = "country", length = 10)
    private String country;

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

    // --- Branding ---

    @JsonIgnore
    @OneToOne(mappedBy = "partner", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private TenantSetting tenantSetting;


    // --- Subscription ---

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /** WHY: Thiếu trong lần migrate trước — .NET Partner.SubscriptionExpiry. */
    @Column(name = "subscription_expiry")
    private LocalDateTime subscriptionExpiry;

    /**
     * Số PARTNER con CENTER được phép tạo (đã trả tiền).
     *
     * WHY persist trên Center thay vì derive từ plan.minPartners?
     * -> User có thể top-up thêm slot mà KHÔNG đổi plan: Plus minPartners=2,
     *    mua thêm 3 slot → quota=5. Nếu derive từ plan → mất thông tin slot
     *    đã mua. Persist tại đây = source of truth cho enforcement.
     *
     * WHY nullable?
     * -> Chỉ CENTER có khái niệm quota. COMPLEX/PARTNER/ZONE null. Backfill
     *    cho CENTER cũ trong migration V20260519_02.
     */
    @Column(name = "partner_quota")
    private Integer partnerQuota;

    // --- Self-referencing hierarchy ---

    /**
     * WHY: parentId thay thế centerId từ .NET —
     * Partner/MoovPass trỏ về Center cha thông qua self-referencing FK.
     */
    @Column(name = "parent_id")
    private Integer parentId;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", insertable = false, updatable = false)
    private Partner parent;
    
    @JsonIgnore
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

    @Transient
    public boolean isComplex() {
        return type == PartnerType.COMPLEX;
    }

    /**
     * WHY: Zone = Partner(type=PARTNER) trực thuộc COMPLEX.
     * Phân biệt với Partner con của CENTER để layout/subdomain logic rẽ đúng.
     * NOTE: phụ thuộc {@code parent} association — caller phải load kèm parent
     * (findWithUserById hoặc EntityGraph) nếu muốn dùng trong ngữ cảnh detached.
     */
    @Transient
    public boolean isZone() {
        return type == PartnerType.PARTNER
                && parent != null
                && parent.getType() == PartnerType.COMPLEX;
    }

    /**
     * WHY: Center-awareness — resolve "root" center ID cho MoovPass pricing.
     * CENTER → own id. PARTNER/MOOVPASS → parentId.
     * LƯU Ý: với Zone (parent=COMPLEX), parentId trỏ về COMPLEX chứ không phải CENTER.
     * MoovPass pricing hiện chỉ áp dụng cho nhánh CENTER → caller cần guard trước khi dùng.
     */
    @Transient
    public Integer resolveCenterId() {
        return (isCenter() || isComplex()) ? getId() : parentId;
    }

    /**
     * WHY: Subdomain routing — chỉ CENTER và COMPLEX có subdomain riêng.
     * CENTER/COMPLEX → own id. PARTNER/MOOVPASS → parentId (truy cập qua path của parent).
     */
    @Transient
    public Integer resolveTenantRootId() {
        return (isCenter() || isComplex()) ? getId() : parentId;
    }

    // --- Relationships ---

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private User user;

    /**
     * Teachers pool — chi co nghia khi this la ROOT (Complex/Center).
     * WHY mappedBy = "rootTenant"?
     *   -> Sau refactor V20260514: teacher.rootTenantId thay teacher.partnerId.
     *      Zone (PartnerType=PARTNER co parent) khong own teacher; access teacher
     *      qua teacher_zone_assignments (junction).
     */
    @JsonIgnore
    @OneToMany(mappedBy = "rootTenant", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Teacher> teachers = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Parent> parents = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClassEntity> classes = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Course> courses = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "partner", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Staff> staffs = new ArrayList<>();

    // WHY mappedBy "rootTenant" (V20260516):
    //   ReportTemplate anchor o root tenant. Truoc kia mapping "partner" tro
    //   ve column partner_id (zone leaf) -> refactor doi sang root_tenant_id.
    @JsonIgnore
    @OneToMany(mappedBy = "rootTenant", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportTemplate> reportTemplates = new ArrayList<>();
}
