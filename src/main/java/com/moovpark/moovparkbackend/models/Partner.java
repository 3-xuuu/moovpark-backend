package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ComplexModel;
import com.moovpark.moovparkbackend.models.enums.CustomDomainStatus;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.TalentOrgType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Partner â€” Aggregate Root cho Center, Partner, PartnerMoovPass.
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
     * MÃ´ hÃ¬nh Complex â€” chá»‰ Ã¡p dá»¥ng khi type=COMPLEX.
     * WHY nullable + default STANDARD qua logic thay vÃ¬ DB?
     * -> Partner non-COMPLEX khÃ´ng quan tÃ¢m field nÃ y, giá»¯ null Ä‘á»ƒ tiáº¿t kiá»‡m index.
     *    FE resolve null â†’ 'STANDARD' khi render template.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "complex_model", length = 20)
    private ComplexModel complexModel;

    @Column(nullable = false, columnDefinition = "VARCHAR(255)")
    private String name;

    /**
     * Slug dÃ¹ng cho subdomain routing: [slug].moovpark.com.
     *
     * WHY unique + nullable=true?
     * -> Unique Ä‘á»ƒ Ä‘áº£m báº£o 1 subdomain = 1 Partner (trÃ¡nh xung Ä‘á»™t).
     *    Nullable Ä‘á»ƒ Partner legacy chÆ°a cÃ³ slug váº«n hoáº¡t Ä‘á»™ng; auto-provision
     *    khi upgrade lÃªn gÃ³i tráº£ phÃ­ thÃ´ng qua {@code TenantService.ensureSlug()}.
     */
    @Column(unique = true, length = 100, columnDefinition = "VARCHAR(100)")
    private String slug;

    /**
     * Custom domain rieng cua tenant (vd "kidsacademy.com") — tro toi trang landing
     * thay cho slug.moovpark.com.
     *
     * WHY tach 3 field (domain / status / token) thay vi gop:
     *   -> domain la SOURCE + unique key (1 domain = 1 tenant). status la state machine
     *      (xem {@link CustomDomainStatus}). token chi co nghia trong giai doan verify.
     *      Tach giup query state truc tiep va lock unique o tang DB (partial unique index).
     *
     * WHY nullable: phan lon tenant khong dung domain rieng — day la feature tra phi cao cap.
     */
    @Column(name = "custom_domain", unique = true, length = 255)
    private String customDomain;

    @Enumerated(EnumType.STRING)
    @Column(name = "custom_domain_status", length = 30)
    @Builder.Default
    private CustomDomainStatus customDomainStatus = CustomDomainStatus.NONE;

    /** Random token user phai dat vao TXT record {@code _moovpark-verify.<domain>} de chung minh so huu. */
    @Column(name = "domain_verify_token", length = 64)
    private String domainVerifyToken;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String address;

    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String phone;

    /** Mã hoá at rest — findByEmail/existsByEmail đi qua {@link #emailHash}. */
    @Column(columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.EncryptedStringConverter.class)
    private String email;

    /** HMAC-SHA256(lowercase email) — tra cứu exact-match, NULL = row cũ chưa backfill. */
    @Column(name = "email_hash", length = 64)
    private String emailHash;

    // ── Geo (branch map) ──
    // WHY tach lat/lng khoi address: address la text marketing (admin nhap tu do),
    //   lat/lng la toa do MAY DOC duoc → dung pin marker tren Leaflet map cong khai.
    //   Nullable: zone chua set toa do → khong hien tren map (FE filter null).
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    /** Dia chi hien thi rieng tren map popup (optional, fallback ve {@code address}). */
    @Column(name = "map_address", columnDefinition = "VARCHAR(500)")
    private String mapAddress;

    /** Tinh/Thanh — phuc vu filter "Tim trung tam" tren trang he thong chi nhanh. */
    @Column(name = "province", length = 120)
    private String province;

    /** Quan/Huyen. */
    @Column(name = "district", length = 120)
    private String district;

    @Column(name = "avatar_url")
    private String avatarUrl;

    @Column(name = "cover_url")
    private String coverUrl;

    @Column(columnDefinition = "TEXT")
    private String introduction;

    /**
     * I18n cache cho introduction â€” JSON {"en":"...","zh":"...","th":"...","id":"...","ms":"..."}.
     *
     * WHY tach field rieng thay vi gop vao introduction?
     *   â†’ introduction la SOURCE (admin nhap 1 lang). i18n la cache dich tu Azure,
     *     refresh moi khi source thay doi. Tach giup:
     *     1. Truy van legacy code (introduction == null check) khong bi pha.
     *     2. Source vs translated phan biet ro: source canonical (admin sua duoc),
     *        translated derived (auto, user khong sua truc tiep â€” HÆ°á»›ng B).
     */
    @Column(name = "introduction_i18n", columnDefinition = "TEXT")
    @jakarta.persistence.Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> introductionI18n;

    /**
     * Lang code cua noi dung nguon ("vi" | "en" | "zh" | "th" | "id" | "ms").
     * Default null â†’ service layer dung "vi" (Moovpark home market).
     *
     * WHY luu source lang?
     *   â†’ Azure can biet from-lang de dich chinh xac. Tenant Sing nhap "en" se
     *     khac tenant VN nhap "vi". Khong store thi phai detect moi lan â†’ ton
     *     them Azure detect call.
     */
    @Column(name = "source_lang", length = 8)
    @Builder.Default
    private String sourceLang = "vi";

    /**
     * % hoa hong tra cho giao vien khi hoc sinh cua ho tai tuc (0 = tat).
     *
     * <p>Chi co nghia o partner GOC — chinh sach cua ca cay tenant, khong phai
     * dieu khoan rieng tung nguoi. Xem V20260908_02__renewal_commission.sql.</p>
     *
     * <p>Doi so nay KHONG lam sai cac ky luong da chot: dong luong da snapshot
     * {@code rule_percent} tai thoi diem ghi.</p>
     */
    @Column(name = "renewal_commission_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal renewalCommissionPercent = BigDecimal.ZERO;

    /**
     * % doanh thu chi nhanh tra cho root (hoa hong noi bo, 0 = tat). Xem V8 va
     * docs/ROLE_FUNCTION_MAP.md §10.
     *
     * <p>Chi co nghia o node CHI NHANH ({@code parentId != null}) — dieu khoan rieng
     * cua tung hop dong, khac {@link #renewalCommissionPercent} la chinh sach ca cay.
     * O root thi bo qua: root khong tra hoa hong cho ai.</p>
     *
     * <p>Doi so nay KHONG lam sai bao cao cu: {@code RevenueLedgerServiceImpl} snapshot
     * ty le vao {@code revenue_ledger.commission_rate} (dang phan so) tai thoi diem ghi so.</p>
     */
    @Column(name = "commission_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal commissionPercent = BigDecimal.ZERO;

    /**
     * Ai vận hành node con này (P4.2, V13, docs/ROLE_FUNCTION_MAP.md §11.2): đơn vị của root,
     * hay công ty khác (chi nhánh nhượng quyền / khu cho thuê). Root luôn {@code ROOT}.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "operated_by", nullable = false, length = 16)
    @Builder.Default
    private OperatedBy operatedBy = OperatedBy.ROOT;

    /**
     * Ngon ngu ma noi dung cua tenant nay duoc phep dich sang (opt-in).
     *
     * <p>WHY co cot nay? Truoc day danh sach ngon ngu dich la HANG SO TOAN CUC
     * ({@code contentTranslationLangs}) — moi tenant deu bi dich sang du 6 thu tieng du
     * co dung hay khong, tra phi Azure cho ca phan khong ai doc. Cot nay dua quyet dinh
     * (va chi phi) ve dung tenant so huu noi dung.</p>
     *
     * <p>NULL = thua ke danh sach toan cuc. Chi co y nghia o partner ROOT
     * (parentId == null); zone/branch dung theo cay cha.</p>
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "translation_langs", columnDefinition = "TEXT")
    private List<String> translationLangs;

    /**
     * TRUE = ban dich may KHONG hien thi ngay, phai qua {@code /admin/translation-review}.
     *
     * <p>Mac dinh FALSE de tenant dang chay khong doi hanh vi. Bat len thi ban dich moi
     * nam o {@code translation_reviews.draft_i18n} cho toi khi duyet; ngon ngu chua duyet
     * hien thi ban goc theo fallback san co, khong bao gio trang.</p>
     */
    @Column(name = "require_translation_approval", nullable = false)
    @Builder.Default
    private boolean requireTranslationApproval = false;

    @Enumerated(EnumType.STRING)
    private PartnerStatus status;

    // --- Talent Lite (docs/TALENT_PLAN.md Phase 1, V174) ---

    /** MOOVOS cho mọi tenant cũ; TALENT_LITE = tổ chức chỉ dùng talent.moovpark.com, không có MoovOS. */
    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_kind", nullable = false, length = 20)
    @Builder.Default
    private TenantKind tenantKind = TenantKind.MOOVOS;

    /** Loại tổ chức Lite (trung tâm, trường, hệ thống đào tạo, trung tâm gia sư); null với MOOVOS. */
    @Enumerated(EnumType.STRING)
    @Column(name = "org_type", length = 20)
    private TalentOrgType orgType;

    /** Mã số thuế (tuỳ chọn) — một MST chỉ mở được một tài khoản Lite. */
    @Column(name = "tax_code", length = 20)
    private String taxCode;

    /** Đã xác minh GPKD (null = chưa). Tin sạch của đơn vị đã xác minh được đăng thẳng, không qua hàng duyệt. */
    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    /** HMAC SĐT chuẩn hoá, chỉ điền cho Lite — chặn trùng SĐT giữa các tài khoản Lite (cột phone mã hoá IV ngẫu nhiên). */
    @Column(name = "lite_phone_hash", length = 64)
    private String litePhoneHash;

    /** Lúc nâng cấp Lite lên MoovOS (V178); null = chưa từng là Lite. Lite đã nâng cấp vẫn đăng nhập /employer được. */
    @Column(name = "talent_upgraded_at")
    private LocalDateTime talentUpgradedAt;

    /**
     * Đã nâng cấp nhưng gói chưa có add-on TALENT_NETWORK: vẫn áp luật Talent của Lite. Đừng đọc cờ này trực tiếp để quyết
     * luật — dùng {@code TalentPosterAccess.usesLiteRules}, nơi duy nhất xét thêm add-on.
     */
    @Column(name = "talent_lite_rules", nullable = false)
    @Builder.Default
    private boolean talentLiteRules = false;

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

    /**
     * true = Trial đã hết hạn, bị khoá read-only (chỉ xem/xuất, chặn tạo/sửa/xoá).
     * Set bởi {@link com.moovpark.moovparkbackend.services.payment.SubscriptionExpiryJob},
     * gỡ khi upgrade lên gói trả phí. Enforce ở
     * {@link com.moovpark.moovparkbackend.security.TrialReadOnlyFilter}.
     */
    @Column(name = "trial_locked", nullable = false)
    @Builder.Default
    private Boolean trialLocked = false;

    // --- Branding ---
    // KHÔNG map ngược TenantSetting ở đây. @OneToOne(mappedBy) phía inverse không lazy được
    // (không bytecode enhancement) → mỗi lần nạp Partner tốn thêm 1 query tenant_settings,
    // partner chưa có dòng thì lặp theo từng dòng join. Đọc qua
    // TenantSettingRepository.findByPartnerId. Xem docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §2.1.


    // --- Subscription ---

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /** WHY: Thiáº¿u trong láº§n migrate trÆ°á»›c â€” .NET Partner.SubscriptionExpiry. */
    @Column(name = "subscription_expiry")
    private LocalDateTime subscriptionExpiry;

    /** Plan to switch to when the current period ends (scheduled downgrade). Null = none. */
    @Column(name = "scheduled_plan_name", length = 100)
    private String scheduledPlanName;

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

    /**
     * Số block học viên mua THÊM (mỗi block 500 HS) — ngoài phần gồm sẵn theo partner.
     *
     * WHY tách khỏi partnerQuota?
     * -> Center 1 partner muốn thêm HS mà KHÔNG thêm partner → mua block HS lẻ.
     *    Tổng trần HS = partnerQuota×500 + extraStudentBlocks×500 (xem PlanQuotaValidator).
     *    Null/0 = chỉ dùng phần gồm sẵn theo partner.
     */
    @Column(name = "extra_student_blocks")
    private Integer extraStudentBlocks;

    /**
     * Bí mật ký webhook intake lead (fanpage / Zalo) của RIÊNG tenant này.
     * Null = tenant chưa bật webhook → mọi request kèm chữ ký đều bị từ chối.
     * {@code @JsonIgnore} để không bao giờ lọt ra response.
     */
    @JsonIgnore
    @Column(name = "intake_token", length = 64)
    private String intakeToken;

    /**
     * Ngưỡng phản hồi (SLA), phút — lời hứa của trường với phụ huynh: lead mới phải
     * được liên hệ, và tin nhắn phải được trả lời, trong khoảng thời gian này.
     *
     * <p>NULL = chưa đặt → dùng mặc định trong {@code KpiServiceImpl}. Cố ý không
     * backfill: "chưa đặt" khác "đặt đúng bằng con số mặc định".</p>
     */
    @Column(name = "sla_response_minutes")
    private Integer slaResponseMinutes;

    // --- Self-referencing hierarchy ---

    /**
     * WHY: parentId thay tháº¿ centerId tá»« .NET â€”
     * Partner/MoovPass trá» vá» Center cha thÃ´ng qua self-referencing FK.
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
     * WHY: PartnerBankInfo chia sáº» cÃ¹ng lifecycle vá»›i Partner, má»—i partner chá»‰ cÃ³ 1-2 bank accounts.
     * KhÃ´ng cáº§n báº£ng riÃªng â€” JSONB column loáº¡i bá» JOIN khÃ´ng cáº§n thiáº¿t.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "bank_accounts", columnDefinition = "TEXT")
    @Builder.Default
    private List<BankAccount> bankAccounts = new ArrayList<>();

    /** Bản thay đổi STK do branch đề xuất, chỉ có hiệu lực sau khi root duyệt. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pending_bank_accounts", columnDefinition = "TEXT")
    @Builder.Default
    private List<BankAccount> pendingBankAccounts = new ArrayList<>();

    @Column(name = "pending_bank_accounts_submitted_at")
    private LocalDateTime pendingBankAccountsSubmittedAt;


    /**
     * WHY: CenterKeyConfig lÃ  pricing config, má»—i partner tá»‘i Ä‘a 3 records (Entry/Day/Session).
     * KhÃ´ng ai query config Ä‘á»™c láº­p â€” luÃ´n load cÃ¹ng Partner.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "pass_configs", columnDefinition = "TEXT")
    @Builder.Default
    private List<PassConfig> passConfigs = new ArrayList<>();

    /**
     * Branch delegation (Phase 2): capabilities mà ROOT uỷ quyền cho chi nhánh con.
     *
     * <p>WHY JSONB trên Partner thay vì bảng riêng: cùng lifecycle với Partner,
     * không ai query độc lập, mỗi zone vài phần tử — mirror bankAccounts/passConfigs.
     * Tránh JOIN thừa (KISS).</p>
     *
     * <p>Chỉ ý nghĩa với zone/sub-partner (parentId != null). Root null/rỗng và
     * luôn full quyền — {@code DelegationGuard} bỏ qua root.</p>
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "delegated_capabilities", columnDefinition = "TEXT")
    @Builder.Default
    private List<DelegatedCapability> delegatedCapabilities = new ArrayList<>();

    /**
     * Cấu hình tài chính cấp ROOT (V20260914_02, COLLECTION_HUB_PLAN đợt B) — hiện chỉ
     * {@code confirmRoles}. NULL = mặc định. Zone không có giá trị riêng, đọc theo root
     * qua {@code FinanceSettingsService}.
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "finance_settings", columnDefinition = "TEXT")
    private FinanceSettings financeSettings;

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€ Domain Behavior â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    /** WHY: .NET IsCenter flag â†’ Java derives from PartnerType. */
    @Transient
    public boolean isCenter() {
        return type == PartnerType.CENTER;
    }

    @Transient
    public boolean isComplex() {
        return type == PartnerType.COMPLEX;
    }

    /**
     * Dang o goi Trial — co (isTrial) hoac (plan_name = Trial).
     *
     * <p>WHY dat o entity chu khong o service: truoc day TenantServiceImpl va
     * PublicWebsitePolicy moi ben tu viet lai cung phep kiem tra nay. Day la thuoc tinh
     * suy ra tu chinh entity, khong phai chinh sach, nen mot ban o day la du.</p>
     */
    @Transient
    public boolean isTrialPlan() {
        if (Boolean.TRUE.equals(isTrial)) return true;
        return com.moovpark.moovparkbackend.models.enums.PlanType.fromDisplayName(planName)
                == com.moovpark.moovparkbackend.models.enums.PlanType.TRIAL;
    }

    /**
     * WHY: Zone = Partner(type=PARTNER) trá»±c thuá»™c COMPLEX.
     * PhÃ¢n biá»‡t vá»›i Partner con cá»§a CENTER Ä‘á»ƒ layout/subdomain logic ráº½ Ä‘Ãºng.
     * NOTE: phá»¥ thuá»™c {@code parent} association â€” caller pháº£i load kÃ¨m parent
     * (findWithUserById hoáº·c EntityGraph) náº¿u muá»‘n dÃ¹ng trong ngá»¯ cáº£nh detached.
     */
    @Transient
    public boolean isZone() {
        return type == PartnerType.PARTNER
                && parent != null
                && parent.getType() == PartnerType.COMPLEX;
    }

    /**
     * WHY: Center-awareness â€” resolve "root" center ID cho MoovPass pricing.
     * CENTER â†’ own id. PARTNER/MOOVPASS â†’ parentId.
     * LÆ¯U Ã: vá»›i Zone (parent=COMPLEX), parentId trá» vá» COMPLEX chá»© khÃ´ng pháº£i CENTER.
     * MoovPass pricing hiá»‡n chá»‰ Ã¡p dá»¥ng cho nhÃ¡nh CENTER â†’ caller cáº§n guard trÆ°á»›c khi dÃ¹ng.
     */
    @Transient
    public Integer resolveCenterId() {
        return (isCenter() || isComplex()) ? getId() : parentId;
    }

    /** Tổ chức Talent Lite (không dùng MoovOS) — xem {@link TenantKind#TALENT_LITE}. */
    @Transient
    public boolean isTalentLite() {
        return tenantKind == TenantKind.TALENT_LITE;
    }

    /** Có dòng đăng nhập /employer (OTP email): đang là Lite, hoặc từng là Lite rồi nâng cấp lên MoovOS. */
    @Transient
    public boolean isTalentEmployerOrg() {
        return isTalentLite() || talentUpgradedAt != null;
    }

    /**
     * WHY: Subdomain routing â€” chá»‰ CENTER vÃ  COMPLEX cÃ³ subdomain riÃªng.
     * CENTER/COMPLEX â†’ own id. PARTNER/MOOVPASS â†’ parentId (truy cáº­p qua path cá»§a parent).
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
     * Teachers pool â€” chi co nghia khi this la ROOT (Complex/Center).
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

    @PrePersist
    @PreUpdate
    void syncEmailIndex() {
        var index = com.moovpark.moovparkbackend.utils.IdentityBlindIndex.instance();
        if (index == null) return; // context chưa lên — PiiIndexBackfill sẽ vá.
        this.emailHash = index.hash(email);
    }

}
