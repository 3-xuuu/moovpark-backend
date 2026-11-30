package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.PartnerRequests.*;
import com.moovpark.moovparkbackend.dto.response.PartnerResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TenantSetting;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import com.moovpark.moovparkbackend.models.enums.ComplexModel;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.models.enums.TenantKind;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.services.TalentHireAccountCreatedEvent;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.OperatingUnitService;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.PasswordGeneratorService;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TranslationReviewService;
import com.moovpark.moovparkbackend.services.affiliate.AffiliateService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PartnerServiceImpl — Aggregate Root management.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartnerServiceImpl implements PartnerService {

    /**
     * Thời hạn Free Trial của Center mới đăng ký — chương trình "Pioneer 1-Year Free".
     *
     * WHY hằng số thay vì literal rải rác?
     * -> Trước đây {@code now.plusMonths(3)} lặp ở 2 nhánh; đổi chính sách phải nhớ
     *    sửa cả hai. Một nguồn duy nhất, đổi 1 chỗ là xong.
     *
     * WHY 1 năm (trước là 3 tháng)?
     * -> Chiến lược thâm nhập thị trường mới nổi (Châu Phi, Nam Mỹ, VN): trung tâm
     *    nhập trọn dữ liệu học sinh/lớp/học phí trong 12 tháng → chi phí chuyển đổi
     *    sang phần mềm khác trở nên rất lớn (lock-in effect). Đánh đổi: mất urgency
     *    mua gói sớm, bù lại bằng quota chặt (500 HS, 5GB, 3 tài khoản quản lý) và
     *    upsell theo ngữ cảnh khi chạm trần.
     */
    private static final int TRIAL_DURATION_DAYS = 365;

    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final PasswordGeneratorService passwordGenerator;
    private final FileService fileService;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final MoovPassKeyRepository keyRepository;
    private final TenantSettingRepository tenantSettingRepository;
    private final StaffRepository staffRepository;
    private final RevalidationService revalidationService;
    private final ApplicationEventPublisher eventPublisher;
    private final AffiliateService affiliateService;
    private final TranslationReviewService translationReviewService;
    private final com.moovpark.moovparkbackend.services.AuthService authService;

    // ──────────────────── Registration ────────────────────

    @Override
    @Transactional
    public RegistrationResult register(RegisterWithFileRequest request) {
        var data = request.data();
        validateRegistrationEmail(data.email());

        PartnerType type = resolvePartnerType(data.userType());
        UserRole role = resolveUserRole(data.userType());

        User user = createUser(data.fullName(), data.email(), data.phone(), role);
        LocalDateTime now = java.time.LocalDateTime.now();

        // WHY phân nhánh plan theo PartnerType?
        // -> COMPLEX (hyper-licensing) KHÔNG đi qua subscription page → cấp Enterprise
        //    tự động, full access, không expiry. Trước đây code blindly accept
        //    data.planName() từ request → COMPLEX vô tình bị set "Plus" như CENTER,
        //    chiếm dụng quota miễn phí.
        //
        //    CENTER là chủ thể duy nhất mua gói: default Trial 1 năm
        //    ({@link #TRIAL_DURATION_DAYS}), sau đó user tự upgrade Pro/Plus qua
        //    /admin/subscription. Lý do chọn 1 năm: xem javadoc của hằng số.
        //
        //    PARTNER/MOOVPASS: kế thừa từ parent (xử lý ở addSubPartner), không
        //    được tạo qua endpoint register() public này → planName để trống an toàn.
        String planName;
        boolean isTrial;
        LocalDateTime expiryDate;
        if (type == PartnerType.COMPLEX) {
            planName = PlanType.ENTERPRISE.getDisplayName();
            isTrial = false;
            expiryDate = null;
        } else if (type == PartnerType.CENTER) {
            // Trial bắt buộc cho Center mới đăng ký — bỏ qua data.planName() để
            // tránh client tự gửi "Plus" rồi bypass thanh toán.
            // WHY partnerQuota=1 cho Trial?
            // -> Trial.minPartners=1. Khi Center upgrade lên Pro/Plus, quota
            //    sẽ được update bởi SubscriptionServiceImpl.upgradePartnerPlan().
            planName = PlanType.TRIAL.getDisplayName();
            isTrial = true;
            expiryDate = now.plusDays(TRIAL_DURATION_DAYS);
        } else {
            planName = data.planName() != null ? data.planName() : "";
            isTrial = "Trial".equalsIgnoreCase(planName);
            expiryDate = isTrial ? now.plusDays(TRIAL_DURATION_DAYS) : null;
        }

        // WHY set initialQuota chỉ cho CENTER?
        // -> CENTER mua gói có khái niệm quota (số Partner con). COMPLEX dùng
        //    Enterprise full access. Trial mặc định quota=1 (khớp Trial.minPartners).
        Integer initialQuota = (type == PartnerType.CENTER) ? 1 : null;

        Partner partner = Partner.builder()
                .userId(user.getId())
                .name(data.fullName())
                .email(data.email())
                .phone(data.phone())
                .type(type)
                .status(PartnerStatus.ACTIVATE)
                .planName(planName)
                .isTrial(isTrial)
                .trialStartDate(isTrial ? now : null)
                .trialEndDate(expiryDate)
                .subscriptionExpiry(expiryDate)
                .partnerQuota(initialQuota)
                .complexModel(data.complexModel() != null && !data.complexModel().isBlank() 
                        ? ComplexModel.valueOf(data.complexModel().toUpperCase())
                        : null)
                // WHY set country tại registration?
                //   → Country quyết định currency (VN→VND, SG→SGD). Đặt sớm nhất
                //     để mọi KeyConfig/GuestOrder tạo sau đều derive đúng currency.
                .country(data.country())
                // WHY derive sourceLang theo country?
                //   → sourceLang = ngôn ngữ gốc partner nhập nội dung. Phải khớp
                //     country (SG→en, TH→th...) để pipeline dịch (TranslationListener)
                //     dịch ĐÚNG nguồn. Trước đây bỏ trống → default "vi" cho mọi nước
                //     → nội dung tiếng Anh của Center SG bị coi là tiếng Việt.
                .sourceLang(LanguageResolver.fromCountry(data.country()))
                // Tenant MOI chi bat ngon ngu nguon + tieng Anh. Bat san ca 6 thu tieng
                // la tra phi Azure cho thi truong ho chua he ban hang; ho tu bat them
                // trong /admin/tenant-page khi can.
                .translationLangs(TenantLanguageService.defaultLangsForNewTenant(
                        LanguageResolver.fromCountry(data.country())))
                .build();

        if (request.cvFile() != null && !request.cvFile().isEmpty()) {
            fileService.saveFile(request.cvFile(), "cv");
        }

        partnerRepository.save(partner);
        log.info("Partner registered: {} (type={})", data.email(), type);
        if (type == PartnerType.CENTER) {
            createFirstBranch(partner);
        }

        // WHY chỉ CENTER? -> CENTER là chủ thể DUY NHẤT mua subscription (xem nhánh
        //   plan phía trên) → là loại referred duy nhất Luồng 1 (SaaS) quan tâm.
        //   attribute() tự no-op an toàn nếu referralCode null/sai, không throw.
        if (type == PartnerType.CENTER) {
            // FE tự so sánh referralCode với cookie link lúc submit (xem AuthModal) —
            // "LINK" nếu còn khớp nguyên, ngược lại coi là MANUAL (tự gõ/đọc qua điện
            // thoại). Trước đây hardcode MANUAL nên không phân biệt được nguồn gắn.
            AffiliateAttributionSource source = "LINK".equalsIgnoreCase(data.referralSource())
                    ? AffiliateAttributionSource.LINK : AffiliateAttributionSource.MANUAL;
            affiliateService.attribute(AffiliateReferredType.PARTNER, partner.getId(),
                    data.referralCode(), source,
                    data.email(), data.phone(), data.landingPage(), null);
        }

        return new RegistrationResult(user.getId().toString(), partner.getId());
    }

    @Override
    @Transactional
    public RegistrationResult createPartnerAccount(RegisterRequest request) {
        return register(new RegisterWithFileRequest(request, null));
    }

    @Override
    @Transactional
    public RegistrationResult upgradeTalentLiteToCenter(Integer partnerId, String ownerName) {
        Partner partner = partnerRepository.lockById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: #" + partnerId));
        if (!partner.isTalentLite() || partner.getType() != PartnerType.CENTER) {
            throw new BusinessException("Only Talent Lite organisations can be upgraded to MoovOS.");
        }
        String email = partner.getEmail();
        // Cùng bộ phận tạo owner như register(): User CENTER + mật khẩu tạm. Thư đi sau commit (TalentHireAccountCreatedEvent).
        NewUser owner = createUserSilently(ownerName, email, partner.getPhone(), UserRole.CENTER);

        // Cùng gói với register() cho CENTER mới: Trial TRIAL_DURATION_DAYS ngày, quota chi nhánh 1.
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = now.plusDays(TRIAL_DURATION_DAYS);
        partner.setUserId(owner.user().getId());
        partner.setTenantKind(TenantKind.MOOVOS);
        partner.setPlanName(PlanType.TRIAL.getDisplayName());
        partner.setIsTrial(true);
        partner.setTrialStartDate(now);
        partner.setTrialEndDate(expiry);
        partner.setSubscriptionExpiry(expiry);
        partner.setPartnerQuota(1);
        partner.setSourceLang(LanguageResolver.fromCountry(partner.getCountry()));
        partner.setTranslationLangs(TenantLanguageService.defaultLangsForNewTenant(
                LanguageResolver.fromCountry(partner.getCountry())));
        // Trial / gói giữa không kèm add-on TALENT_NETWORK: giữ luật Talent của Lite để tin đang chạy không mất (V178).
        partner.setTalentLiteRules(true);
        partner.setTalentUpgradedAt(now);
        partnerRepository.save(partner);
        createFirstBranch(partner);

        eventPublisher.publishEvent(new TalentHireAccountCreatedEvent(email, email, owner.rawPassword(), UserRole.CENTER.name()));
        log.info("Talent Lite upgraded to MoovOS: partner #{} (owner user #{})", partner.getId(), owner.user().getId());
        return new RegistrationResult(owner.user().getId().toString(), partner.getId());
    }

    // ──────────────────── Hierarchy ────────────────────

    @Override
    @Transactional
    public SubPartnerCreated addSubPartner(AddPartnerRequest request, Integer parentPartnerId) {
        Partner parent = getPartnerOrThrow(parentPartnerId);

        // WHY: Chỉ CENTER hoặc COMPLEX mới có quyền tạo Partner con (Branches/Zones).
        if (parent.getType() != PartnerType.CENTER && parent.getType() != PartnerType.COMPLEX) {
            throw new BusinessException("Only CENTER or COMPLEX-type partners can create sub-partners (branches/zones).");
        }

        // WHY enforce quota CHỈ cho CENTER, không cho COMPLEX?
        // -> CENTER mua gói có quota giới hạn (Plus minPartners=2 + top-up).
        //    COMPLEX dùng Enterprise (full access, no limit). Check 1 chiều
        //    đơn giản, không cần subquery plan_pricing tại đây.
        //
        // WHY null check trên partnerQuota?
        // -> CENTER cũ trước migration V20260519_02 sẽ được backfill, nhưng
        //    nếu có data corruption (null) → fallback minPartners=1 để fail-safe.
        //    Tốt hơn là throw "quota=null" buộc user contact admin.
        // WHY skip HYPER_LICENSE? -> Center Hyper License = full access (như COMPLEX),
        //   không giới hạn số Partner con. Chỉ Center mua gói (Trial/Pro/Plus) bị quota.
        boolean isHyperLicense = parent.getType() == PartnerType.CENTER
                && PlanType.fromDisplayName(parent.getPlanName()) == PlanType.HYPER_LICENSE;
        if (parent.getType() == PartnerType.CENTER && !isHyperLicense) {
            Integer quota = parent.getPartnerQuota();
            if (quota == null) {
                throw new BusinessException(
                        "The center has no partnerQuota configured. Please contact the MoovPark admin.");
            }
            long currentCount = partnerRepository.countByParentId(parentPartnerId);
            if (currentCount >= quota) {
                throw new BusinessException(String.format(
                        "Reached the limit of %d Partners for the current plan (currently %d). "
                        + "Please upgrade your plan or buy more slots on the Subscription page.",
                        quota, currentCount));
            }
        }

        validateRegistrationEmail(request.email());

        User user = createUser(request.name(), request.email(), request.phone(), UserRole.PARTNER);
        OperatedBy operatedBy = request.operatedBy() == null ? OperatedBy.ROOT : request.operatedBy();
        // §11 P4.8: chi nhánh của CENTER tự vận hành ngay (root tắt được từng quyền); khu của
        //   COMPLEX mặc định là khu tự vận hành nên không có quyền nào. P4.2/P4.3: luật người vận
        //   hành (applyOperatorRules) — đối tác luôn có người + lương, nhượng quyền mặc định tự thu.
        List<DelegatedCapability> caps = applyOperatorRules(
                parent.isCenter() ? DelegatedCapability.newBranchDefaults() : List.of(), operatedBy, parent, true);
        Partner partner = Partner.builder()
                .userId(user.getId())
                .name(request.name())
                .email(request.email())
                .phone(request.phone())
                .parentId(parentPartnerId)
                .type(PartnerType.PARTNER)
                .status(PartnerStatus.ACTIVATE)
                .planName(parent.getPlanName() != null ? parent.getPlanName() : "Trial")
                .sourceLang(parent.getSourceLang())
                .country(parent.getCountry())
                .operatedBy(operatedBy)
                .delegatedCapabilities(new java.util.ArrayList<>(caps))
                .build();
        partnerRepository.save(partner);

        // Email mật khẩu tạm đã được createUser() gửi đúng 1 lần ở trên (TC-BUG-4: trước đây ở đây gửi thêm
        // một thư thứ hai -> 2 thư trong vài ms, khách nhầm lẫn). Không gửi lại.

        log.info("Sub-partner created: {} under parent #{}", request.email(), parentPartnerId);
        return new SubPartnerCreated(partner.getId(), partner.getName(), partner.getEmail());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartnerSummary> findSiblingPartners(Integer parentId, Integer excludePartnerId) {
        return partnerRepository.findByParentIdAndIdNot(parentId, excludePartnerId)
                .stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartnerSummary> findChildPartners(Integer parentId) {
        return partnerRepository.findByParentId(parentId)
                .stream().map(this::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChildPartnerSummary> getChildPartnersWithStats(Integer parentId) {
        List<Partner> children = partnerRepository.findByParentId(parentId);
        PartnerCounts counts = partnerCounts(children);

        return children.stream().map(p -> new ChildPartnerSummary(
                p.getId(),
                orEmpty(p.getName()),
                orEmpty(p.getEmail()),
                orEmpty(p.getPhone()),
                orEmpty(p.getAddress()),
                p.getStatus() != null ? p.getStatus().name() : "",
                orEmpty(p.getAvatarUrl()),
                orEmpty(p.getPlanName()),
                counts.students(p.getId()),
                counts.teachers(p.getId()),
                counts.keys(p.getId()),
                p.getDelegatedCapabilities() == null
                        ? java.util.List.of()
                        : p.getDelegatedCapabilities().stream().map(Enum::name).toList(),
                p.getLatitude(),
                p.getLongitude(),
                orEmpty(p.getMapAddress()),
                orEmpty(p.getProvince()),
                orEmpty(p.getDistrict()),
                p.getCommissionPercent() != null ? p.getCommissionPercent() : java.math.BigDecimal.ZERO,
                (p.getOperatedBy() != null ? p.getOperatedBy() : OperatedBy.ROOT).name(),
                p.getCreatedAt() != null ? p.getCreatedAt().toString() : ""
        )).toList();
    }

    @Override
    @Transactional
    public void updateBranchGeo(Integer parentId, Integer zoneId, Double latitude, Double longitude,
                                String mapAddress, String province, String district) {
        // Guard quan he cha-con: root chi sua toa do chi nhanh con TRUC TIEP cua minh.
        if (!partnerRepository.existsByIdAndParentId(zoneId, parentId)) {
            throw new BusinessException(
                    "Invalid branch or the branch is not under your management.");
        }
        Partner zone = getPartnerOrThrow(zoneId);
        zone.setLatitude(latitude);
        zone.setLongitude(longitude);
        zone.setMapAddress(mapAddress);
        zone.setProvince(province);
        zone.setDistrict(district);
        partnerRepository.save(zone);
    }

    @Override
    @Transactional
    public void updateBranchCommission(Integer parentId, Integer zoneId, java.math.BigDecimal percent) {
        // Guard quan he cha-con: root chi sua ty le cua chi nhanh con TRUC TIEP cua minh.
        if (!partnerRepository.existsByIdAndParentId(zoneId, parentId)) {
            throw new BusinessException(
                    "Invalid branch or the branch is not under your management.");
        }
        if (percent == null || percent.signum() < 0 || percent.compareTo(new java.math.BigDecimal("100")) > 0) {
            throw new BusinessException("Commission percent must be between 0 and 100.");
        }
        Partner zone = getPartnerOrThrow(zoneId);
        // P4.3 (§11.3 luật 2): doanh thu của khu tự vận hành VỐN là của tổ hợp — không có gì để
        //   chia hoa hồng. Đặt % ở đây là sinh công nợ nội bộ giả trong sổ.
        if (percent.signum() > 0 && OperatingUnitService.isSelfOperatedZone(zone, getPartnerOrThrow(parentId))) {
            throw new BusinessException("A self-operated zone pays no commission — its revenue already belongs "
                    + "to the complex. Make it a leased zone to charge a rent share.");
        }
        // Scale 2 = do chinh xac cua cot; chot o service de DB khong tu lam tron khac y.
        zone.setCommissionPercent(percent.setScale(2, java.math.RoundingMode.HALF_UP));
        partnerRepository.save(zone);
    }

    @Override
    @Transactional
    public List<String> updateDelegatedCapabilities(
            Integer parentId, Integer zoneId, List<DelegatedCapability> capabilities) {
        // Guard quan hệ cha-con: root chỉ uỷ quyền cho chi nhánh con TRỰC TIẾP của mình.
        if (!partnerRepository.existsByIdAndParentId(zoneId, parentId)) {
            throw new BusinessException(
                    "Invalid branch or the branch is not under your management.");
        }
        Partner zone = getPartnerOrThrow(zoneId);
        // Dedupe để JSON ổn định.
        List<DelegatedCapability> clean = capabilities == null
                ? List.of()
                : capabilities.stream().distinct().toList();
        // P4.2 (§11.12): đơn vị của công ty khác tự quản người và lương của họ — tắt các công
        //   tắc đó là sai hợp đồng, không phải một lựa chọn. Báo lỗi thay vì âm thầm bật lại:
        //   client gửi thiếu là client hiểu sai, phải thấy ngay.
        if (zone.getOperatedBy() == OperatedBy.THIRD_PARTY
                && !clean.containsAll(DelegatedCapability.thirdPartyLocked())) {
            throw new BusinessException("A branch operated by a partner company runs its own staff, "
                    + "recruitment, teachers and payroll — these permissions cannot be turned off.");
        }
        // P4.3 (§11.3 luật 2): khu tự vận hành không cầm tiền, không lương riêng. DelegationGuard
        //   đã vô hiệu các quyền này ở khu; từ chối lưu để màn Phân quyền không nói dối.
        if (clean.stream().anyMatch(DelegatedCapability.notForSelfOperatedZone()::contains)
                && OperatingUnitService.isSelfOperatedZone(zone, getPartnerOrThrow(parentId))) {
            throw new BusinessException("A self-operated zone holds no money and runs no payroll of its own — "
                    + "bank accounts, payment gateway and branch payroll stay with the complex. "
                    + "Make it a leased zone if the tenant collects or pays on its own.");
        }
        zone.setDelegatedCapabilities(new java.util.ArrayList<>(clean));
        partnerRepository.save(zone);
        return clean.stream().map(Enum::name).toList();
    }

    @Override
    @Transactional
    public void updateBranchOperator(Integer parentId, Integer zoneId, OperatedBy operatedBy) {
        // Guard quan hệ cha-con: root chỉ đổi người vận hành của chi nhánh con TRỰC TIẾP của mình.
        if (!partnerRepository.existsByIdAndParentId(zoneId, parentId)) {
            throw new BusinessException(
                    "Invalid branch or the branch is not under your management.");
        }
        if (operatedBy == null) {
            throw new BusinessException("operatedBy is required (ROOT or THIRD_PARTY).");
        }
        Partner zone = getPartnerOrThrow(zoneId);
        Partner root = getPartnerOrThrow(parentId);
        boolean becomingThirdParty = zone.getOperatedBy() != OperatedBy.THIRD_PARTY
                && operatedBy == OperatedBy.THIRD_PARTY;
        zone.setOperatedBy(operatedBy);
        // Chi nhánh CENTER về ROOT: giữ nguyên công tắc — root tự tắt cái nào không muốn giao.
        //   Tự tắt hộ là lấy mất lương/nhân sự của chi nhánh đang chạy dở mà root chưa kịp xem.
        //   Khu của tổ hợp về ROOT (khu tự vận hành) thì khác: tiền và lương PHẢI về tổ hợp (§11.3
        //   luật 2) — applyOperatorRules bỏ các quyền đó, và % thuê về 0.
        List<DelegatedCapability> current = zone.getDelegatedCapabilities() == null
                ? List.of() : zone.getDelegatedCapabilities();
        zone.setDelegatedCapabilities(new java.util.ArrayList<>(
                applyOperatorRules(current, operatedBy, root, becomingThirdParty)));
        if (OperatingUnitService.isSelfOperatedZone(zone, root)) {
            zone.setCommissionPercent(java.math.BigDecimal.ZERO);
        }
        partnerRepository.save(zone);
        log.info("Branch #{} under root #{} is now operated by {}", zoneId, parentId, operatedBy);
    }

    /**
     * Công tắc sau khi áp luật người vận hành (P4.2, P4.3):
     * <ul>
     *   <li>THIRD_PARTY luôn có {@code thirdPartyLocked} — người và lương là của họ (§11.12).</li>
     *   <li>Vừa thành chi nhánh NHƯỢNG QUYỀN của CENTER → bật sẵn STK + cổng: mặc định tự thu
     *       (§11.3 luật 3). Khu cho thuê mặc định thu chung qua tổ hợp nên không bật. Chỉ bật lúc
     *       chuyển sang, không bật lại mỗi lần lưu — root tắt đi (thu chung) thì phải giữ.</li>
     *   <li>Khu tự vận hành của tổ hợp → bỏ STK, cổng, tự chạy lương (§11.3 luật 2).</li>
     * </ul>
     */
    private static List<DelegatedCapability> applyOperatorRules(List<DelegatedCapability> caps,
                                                                OperatedBy operatedBy, Partner root,
                                                                boolean becomingThirdParty) {
        java.util.LinkedHashSet<DelegatedCapability> out = new java.util.LinkedHashSet<>(caps);
        if (operatedBy == OperatedBy.THIRD_PARTY) {
            out.addAll(DelegatedCapability.thirdPartyLocked());
            if (becomingThirdParty && root.isCenter()) {
                out.addAll(DelegatedCapability.franchiseMoneyDefaults());
            }
        } else if (root.isComplex()) {
            DelegatedCapability.notForSelfOperatedZone().forEach(out::remove);
        }
        return List.copyOf(out);
    }

    // ──────────────────── CRUD ────────────────────

    @Override
    @Transactional(readOnly = true)
    public PartnerDetail findById(Integer partnerId) {
        return toDetail(getPartnerOrThrow(partnerId));
    }

    @Override
    @Transactional(readOnly = true)
    public PartnerDetail findByUserId(Integer userId) {
        // 1. Try to find as a direct Partner owner
        var partnerOpt = partnerRepository.findByUserId(userId);
        if (partnerOpt.isPresent()) {
            return toDetail(partnerOpt.get());
        }

        // 2. Try to find as a Staff member
        var staffOpt = staffRepository.findByUserId(userId);
        if (staffOpt.isPresent()) {
            Integer partnerId = staffOpt.get().getPartnerId();
            return toDetail(getPartnerOrThrow(partnerId));
        }

        throw new ResourceNotFoundException("Partner or Staff context not found for userId: " + userId);
    }

    private static final long MAX_IMAGE_SIZE = 50 * 1024 * 1024; // 50MB (Increased for video banners)

    @Override
    @Transactional
    public PartnerDetail updateProfile(Integer partnerId, UpdateProfileRequest req,
                                       MultipartFile avatar, MultipartFile cover, MultipartFile image) {
        Partner partner = getPartnerOrThrow(partnerId);

        // Track translatable field thay doi → publish event SAU khi commit (tranh
        // listener doc i18n chua duoc save). Field se duoc capture truoc khi setter ghi de.
        boolean introChanged = false;
        boolean sloganChanged = false;
        boolean topBarTextChanged = false;
        boolean topBarLinkLabelChanged = false;
        // Landing copy keys vua thay doi → publish 1 translation event / key sau commit.
        java.util.Map<String, String> changedCopy = new java.util.HashMap<>();
        java.util.Set<String> previousTranslationLangs = partner.getTranslationLangs() == null
                ? java.util.Set.of()
                : new java.util.HashSet<>(partner.getTranslationLangs());
        boolean translationLanguagesAdded = false;

        // JSON fields
        if (req != null) {
            if (req.name() != null) partner.setName(req.name());
            if (req.address() != null) partner.setAddress(req.address());
            if (req.phone() != null) partner.setPhone(req.phone());
            if (req.introduction() != null) {
                // Nullable null → khong sua. Empty → user xoa intro → van bao listener
                // (xem translatableChanged) de no don ban dich cu.
                String prev = partner.getIntroduction();
                introChanged = translatableChanged(req.introduction(), prev);
                partner.setIntroduction(req.introduction());
            }
            if (req.country() != null) partner.setCountry(req.country());
            // Source lang — admin chon trong dropdown. Quyet dinh huong dich Azure
            // (from=sourceLang) cho tat ca translatable field cua tenant nay.
            if (req.sourceLang() != null && !req.sourceLang().isBlank()) {
                partner.setSourceLang(req.sourceLang());
            }
            // Ngon ngu tenant chon de dich noi dung sang. Loc theo supportedLangs ngay tai
            // day: gia tri rac ma loi vao DB se lam pipeline goi Azure voi lang code khong
            // ton tai, that bai am tham o thread async.
            if (req.translationLangs() != null) {
                java.util.Set<String> supported =
                        java.util.Set.copyOf(LanguageResolver.supportedLangs());
                java.util.List<String> cleaned = req.translationLangs().stream()
                        .filter(java.util.Objects::nonNull)
                        .map(l -> l.trim().toLowerCase())
                        .filter(supported::contains)
                        .distinct()
                        .toList();
                partner.setTranslationLangs(cleaned);
                translationLanguagesAdded = cleaned.stream()
                        .anyMatch(lang -> !previousTranslationLangs.contains(lang));
            }
            if (req.requireTranslationApproval() != null) {
                partner.setRequireTranslationApproval(req.requireTranslationApproval());
            }
            if (req.complexModel() != null && !req.complexModel().isBlank()) {
                partner.setComplexModel(
                        ComplexModel.valueOf(req.complexModel())
                );
            }
            
            // ==========================================
            // Branding — upsert TenantSetting
            // ==========================================
            // WHY upsert pattern (findByPartnerId → orElse(new))?
            //   → Partner mới chưa có row TenantSetting. PATCH profile nên là flow
            //     "tự lazy-init setting" — tránh bắt Partner phải gọi 1 endpoint tạo
            //     setting trước. Đơn giản UX, an toàn vì partner_id là unique.
            //
            // WHY check `!= null` cho từng field?
            //   → PATCH semantics. null = FE không gửi → giữ nguyên.
            //     empty string = FE muốn xoá giá trị (vd: gỡ link Facebook).
            TenantSetting setting = tenantSettingRepository.findByPartnerId(partnerId).orElse(new TenantSetting());
            setting.setPartnerId(partnerId);

            // Brand identity
            if (req.slogan() != null) {
                String prev = setting.getSlogan();
                sloganChanged = translatableChanged(req.slogan(), prev);
                setting.setSlogan(req.slogan());
            }

            // Color palette
            if (req.primaryColor() != null) setting.setPrimaryColor(req.primaryColor());
            if (req.secondaryColor() != null) setting.setSecondaryColor(req.secondaryColor());
            if (req.accentColor() != null) setting.setAccentColor(req.accentColor());
            if (req.paleColor() != null) setting.setPaleColor(req.paleColor());

            // Header
            if (req.headerColor() != null) setting.setHeaderColor(req.headerColor());
            if (req.headerTextColor() != null) setting.setHeaderTextColor(req.headerTextColor());
            if (req.headerTransparentOnHero() != null) setting.setHeaderTransparentOnHero(req.headerTransparentOnHero());

            // Top bar (Pha D) — cung PATCH semantics voi slogan: "" = xoa (an top bar).
            if (req.topBarText() != null) {
                String prev = setting.getTopBarText();
                topBarTextChanged = translatableChanged(req.topBarText(), prev);
                setting.setTopBarText(req.topBarText());
            }
            if (req.topBarLinkLabel() != null) {
                String prev = setting.getTopBarLinkLabel();
                topBarLinkLabelChanged = translatableChanged(req.topBarLinkLabel(), prev);
                setting.setTopBarLinkLabel(req.topBarLinkLabel());
            }
            if (req.topBarLinkUrl() != null) setting.setTopBarLinkUrl(req.topBarLinkUrl());
            if (req.topBarTone() != null) setting.setTopBarTone(req.topBarTone());

            // Footer
            if (req.footerColor() != null) setting.setFooterColor(req.footerColor());
            if (req.footerTextColor() != null) setting.setFooterTextColor(req.footerTextColor());

            // Body / Sections
            if (req.sectionColor() != null) setting.setSectionColor(req.sectionColor());
            if (req.sectionDarkColor() != null) setting.setSectionDarkColor(req.sectionDarkColor());
            if (req.sectionAltColor() != null) setting.setSectionAltColor(req.sectionAltColor());
            if (req.bodyTextColor() != null) setting.setBodyTextColor(req.bodyTextColor());
            if (req.headingColor() != null) setting.setHeadingColor(req.headingColor());
            if (req.linkColor() != null) setting.setLinkColor(req.linkColor());
            if (req.mutedTextColor() != null) setting.setMutedTextColor(req.mutedTextColor());

            // Buttons
            if (req.buttonColor() != null) setting.setButtonColor(req.buttonColor());
            if (req.buttonTextColor() != null) setting.setButtonTextColor(req.buttonTextColor());
            if (req.ctaButtonColor() != null) setting.setCtaButtonColor(req.ctaButtonColor());
            if (req.ctaButtonTextColor() != null) setting.setCtaButtonTextColor(req.ctaButtonTextColor());

            // Typography & Shape
            if (req.fontFamily() != null) setting.setFontFamily(req.fontFamily());
            if (req.headingFontFamily() != null) setting.setHeadingFontFamily(req.headingFontFamily());
            if (req.fontScale() != null) setting.setFontScale(req.fontScale());
            if (req.borderRadius() != null) setting.setBorderRadius(req.borderRadius());
            if (req.logoSize() != null) setting.setLogoSize(req.logoSize());

            // Hero overlay
            if (req.heroOverlayColor() != null) setting.setHeroOverlayColor(req.heroOverlayColor());
            if (req.heroOverlayOpacity() != null) setting.setHeroOverlayOpacity(req.heroOverlayOpacity());

            // Hero variant (Pha B4) — "" = xoa (ve "classic"). Whitelist tranh luu
            // gia tri la: FE switch se fallback "classic" cho gia tri khong nhan ra,
            // nhung chan som van tot hon de tro thanh du lieu rac trong DB.
            if (req.heroVariant() != null) {
                if (req.heroVariant().isBlank()) {
                    setting.setHeroVariant(null);
                } else if (java.util.Set.of("classic", "split").contains(req.heroVariant())) {
                    setting.setHeroVariant(req.heroVariant());
                } else {
                    throw new BusinessException("Bien the Hero khong hop le: " + req.heroVariant());
                }
            }

            // Social
            if (req.facebookUrl() != null) setting.setFacebookUrl(req.facebookUrl());
            if (req.instagramUrl() != null) setting.setInstagramUrl(req.instagramUrl());
            if (req.youtubeUrl() != null) setting.setYoutubeUrl(req.youtubeUrl());
            if (req.tiktokUrl() != null) setting.setTiktokUrl(req.tiktokUrl());
            if (req.zaloUrl() != null) setting.setZaloUrl(req.zaloUrl());
            if (req.linkedinUrl() != null) setting.setLinkedinUrl(req.linkedinUrl());

            // Advanced — validate truoc khi ghi: customCss render THO vao <style>
            // tren trang public (xem CustomCssValidator).
            if (req.customCss() != null) {
                com.moovpark.moovparkbackend.utils.CustomCssValidator.validate(req.customCss());
                setting.setCustomCss(req.customCss());
            }

            // Layout (L1): gửi mảng = ghi đè toàn bộ thứ tự/visibility section.
            if (req.layoutConfig() != null) setting.setLayoutConfig(req.layoutConfig());

            // Nav config (Pha D2/D3): gửi mảng = ghi đè toàn bộ menu. Validate trước khi
            // ghi — surface public (subdomain khách), không chỉ admin-only.
            if (req.navConfig() != null) {
                com.moovpark.moovparkbackend.utils.NavConfigValidator.validate(req.navConfig());
                setting.setNavConfig(req.navConfig());
            }

            // Template (L0): tenant tự chọn giao diện — tách khỏi type/complexModel.
            //   Empty string = xoá lựa chọn → revert về fallback resolveTemplateModel().
            //   Giá trị lạ (ngoài whitelist) → chặn sớm, tránh page.tsx render model
            //   không xác định (không có nhánh else) → trang trắng.
            if (req.templateKey() != null) {
                if (req.templateKey().isBlank()) {
                    setting.setTemplateKey(null);
                } else if (com.moovpark.moovparkbackend.utils.TenantTemplateKeys.isValid(req.templateKey())) {
                    setting.setTemplateKey(req.templateKey().toUpperCase());
                } else {
                    throw new BusinessException("Invalid template: " + req.templateKey());
                }
            }

            // ==========================================
            // Landing copy override — diff theo key
            // ==========================================
            // WHY diff thay vi ghi đè cả map?
            //   → Chỉ key thay đổi mới cần dịch lại (tiết kiệm Azure quota). Value
            //     blank = user xoá override → revert về default dictionary FE.
            if (req.landingCopy() != null) {
                changedCopy.putAll(com.moovpark.moovparkbackend.utils.LandingCopyDiff.apply(setting, req.landingCopy()));
            }

            tenantSettingRepository.save(setting);
        }

        // WHY: .NET validates 5MB + content-type (jpg/png/gif) for each image field,
        // deletes old file before saving new one to prevent orphan files on disk.
        if (avatar != null && !avatar.isEmpty()) {
            fileService.deleteFile(partner.getAvatarUrl());
            partner.setAvatarUrl(fileService.saveImageFile(avatar, "partner/avatars", MAX_IMAGE_SIZE));
        }
        if (cover != null && !cover.isEmpty()) {
            fileService.deleteFile(partner.getCoverUrl());
            partner.setCoverUrl(fileService.saveImageFile(cover, "partner/covers", MAX_IMAGE_SIZE));
        }
        if (image != null && !image.isEmpty()) {
            fileService.deleteFile(partner.getImage());
            partner.setImage(fileService.saveImageFile(image, "partner/images", MAX_IMAGE_SIZE));
        }

        Partner saved = partnerRepository.save(partner);

        // WHY publish event o day?
        //   → updateProfile chinh la flow doi branding/info hien thi tren landing page.
        //     Listener AFTER_COMMIT se goi webhook FE invalidate cache `tenant:{slug}`.
        //     Neu transaction rollback (vd: file upload fail) → event khong fire → cache giu nguyen.
        if (saved.getSlug() != null && !saved.getSlug().isBlank()) {
            revalidationService.invalidate(saved.getSlug());
        }

        // ==========================================
        // Translation auto-fanout
        // ==========================================
        // WHY publish sau khi save?
        //   → @TransactionalEventListener(AFTER_COMMIT) trong TranslationListener
        //     dam bao Azure dich xong → update i18n column → khong race voi save.
        // WHY chi publish khi field thay doi?
        //   → Tiet kiem Azure quota. Save 1 lan ma sua mau (theme) khong dung intro
        //     → khong dich lai intro.
        if (introChanged) {
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    "partner", saved.getId(), "introduction",
                    saved.getIntroduction(), saved.getSourceLang(), saved.getId()));
        }
        if (sloganChanged) {
            // setting da save phia tren → re-fetch theo partnerId de lay id moi (truong hop new entity)
            tenantSettingRepository.findByPartnerId(partnerId).ifPresent(ts ->
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_setting", ts.getId(), "slogan",
                        ts.getSlogan(), saved.getSourceLang(), saved.getId())));
        }
        if (topBarTextChanged) {
            tenantSettingRepository.findByPartnerId(partnerId).ifPresent(ts ->
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_setting", ts.getId(), "topBarText",
                        ts.getTopBarText(), saved.getSourceLang(), saved.getId())));
        }
        if (topBarLinkLabelChanged) {
            tenantSettingRepository.findByPartnerId(partnerId).ifPresent(ts ->
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_setting", ts.getId(), "topBarLinkLabel",
                        ts.getTopBarLinkLabel(), saved.getSourceLang(), saved.getId())));
        }
        // Fanout dich cho tung landing copy key vua thay doi. fieldName = dotted key.
        if (!changedCopy.isEmpty()) {
            tenantSettingRepository.findByPartnerId(partnerId).ifPresent(ts -> {
                for (java.util.Map.Entry<String, String> e : changedCopy.entrySet()) {
                    eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                            "tenant_landing_copy", ts.getId(), e.getKey(),
                            e.getValue(), saved.getSourceLang(), saved.getId()));
                }
            });
        }

        // Existing source-only content has no translation_review rows. Scan the actual
        // tenant content whenever a language is added so old Programs/Courses/etc. are included.
        if (translationLanguagesAdded) {
            translationReviewService.backfillForTenant(saved.getId());
        }

        return toDetail(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isProfileCompleted(Integer partnerId) {
        Partner p = getPartnerOrThrow(partnerId);
        return isNotBlank(p.getName())
                && isNotBlank(p.getAddress())
                && isNotBlank(p.getPhone())
                && isNotBlank(p.getEmail())
                && isNotBlank(p.getAvatarUrl())
                && isNotBlank(p.getCoverUrl())
                && isNotBlank(p.getIntroduction())
                && p.getCountry() != null
                && isNotBlank(p.getImage());
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * Field translatable co can bao cho pipeline dich khong?
     *
     * <p>WHY khong chi so sanh {@code !next.equals(prev)}?
     *   → Luu lai y nguyen (admin doi mau, khong dong vao text) khong duoc goi Azure.</p>
     *
     * <p>WHY BO dieu kien {@code !next.isBlank()} cu?
     *   → Do chinh la bug "xoa roi van hien": xoa text = blank → bi coi la khong doi →
     *     khong ban event → cot {@code *_i18n} giu ban dich cu vinh vien, va
     *     {@code LocalizationHelper.pick} doc i18n nen trang public tiep tuc hien.
     *     Gio blank VAN ban event; {@code TranslationListener} nhan sourceText rong thi
     *     khong dich ma don ban dich cu (clearI18n).</p>
     *
     * <p>Van chan truong hop CA HAI cung rong — tenant chua bao gio dung field nay thi
     * moi lan bam Luu khong nen sinh mot lenh don rac vo nghia.</p>
     */
    private boolean translatableChanged(String next, String prev) {
        if (next.equals(prev)) return false;
        return !(next.isBlank() && (prev == null || prev.isBlank()));
    }

    // ──────────────────── Status ────────────────────

    @Override
    @Transactional
    public StatusUpdated updateStatus(Integer partnerId, String newStatus) {
        Partner partner = getPartnerOrThrow(partnerId);
        PartnerStatus status = parseStatus(newStatus);
        partner.setStatus(status);
        partnerRepository.save(partner);

        log.info("Partner #{} status updated to {}", partnerId, status);
        return new StatusUpdated(partnerId, status);
    }

    // ──────────────────── Query ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PartnerSummary> findActiveNonTrialPartners() {
        // WHY filter parentId == null: endpoint dùng cho teacher app chọn target
        //   để apply. Sau refactor V20260514, teacher.rootTenantId chỉ trỏ về
        //   Complex/Center (root tenant) — KHÔNG vào zone (leaf). Trả zone ở đây
        //   sẽ làm teacher apply nhầm vào leaf → vi phạm invariant.
        return partnerRepository.findByStatusAndIsTrialFalse(PartnerStatus.ACTIVATE)
                .stream()
                .filter(p -> p.getParentId() == null)
                .map(this::toSummary)
                .toList();
    }

    /**
     * Số học viên / giáo viên / vé của nhiều partner — 3 câu GROUP BY cho cả danh sách thay vì
     * 3 câu COUNT cho MỖI partner (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.3). Cùng điều kiện
     * với countByRootTenantId / countByPartnerId cũ.
     */
    private PartnerCounts partnerCounts(List<Partner> partners) {
        List<Integer> ids = partners.stream().map(Partner::getId).distinct().toList();
        if (ids.isEmpty()) return new PartnerCounts(Map.of(), Map.of(), Map.of());
        return new PartnerCounts(
                toCountMap(studentRepository.countGroupedByRootTenantIdIn(ids)),
                toCountMap(teacherRepository.countGroupedByRootTenantIdIn(ids)),
                toCountMap(keyRepository.countGroupedByPartnerIdIn(ids)));
    }

    private record PartnerCounts(Map<Integer, Long> studentsById, Map<Integer, Long> teachersById,
                                 Map<Integer, Long> keysById) {
        long students(Integer id) { return studentsById.getOrDefault(id, 0L); }
        long teachers(Integer id) { return teachersById.getOrDefault(id, 0L); }
        long keys(Integer id) { return keysById.getOrDefault(id, 0L); }
    }

    /** Số node con của mỗi partner — thay {@code findByParentId(id).size()} trong vòng lặp. */
    private Map<Integer, Long> childCounts(List<Partner> parents) {
        List<Integer> ids = parents.stream().map(Partner::getId).distinct().toList();
        return ids.isEmpty() ? Map.of() : toCountMap(partnerRepository.countChildrenGroupedByParentIdIn(ids));
    }

    private static Map<Integer, Long> toCountMap(List<Object[]> rows) {
        Map<Integer, Long> out = new java.util.HashMap<>();
        for (Object[] row : rows) out.put((Integer) row[0], ((Number) row[1]).longValue());
        return out;
    }

    // ──────────────────── System Admin ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<CenterSystemSummary> getSystemCenters() {
        List<Partner> centers = partnerRepository.findAll().stream()
                .filter(p -> p.getType() == PartnerType.CENTER)
                // Tổ chức Talent Lite không dùng MoovOS: không hiện trong danh sách trung tâm của admin hệ thống.
                .filter(p -> !p.isTalentLite())
                .toList();
        Map<Integer, Long> childCounts = childCounts(centers);
        return centers.stream()
                .map(c -> {
                    long subPartnerCount = childCounts.getOrDefault(c.getId(), 0L);
                    return new CenterSystemSummary(
                            c.getId(),
                            c.getName() != null ? c.getName() : "",
                            c.getEmail() != null ? c.getEmail() : "",
                            c.getPhone() != null ? c.getPhone() : "",
                            c.getStatus() != null ? c.getStatus().name() : "",
                            c.getAvatarUrl() != null ? c.getAvatarUrl() : "",
                            c.getPlanName() != null ? c.getPlanName() : "Free",
                            subPartnerCount,
                            c.getCreatedAt() != null ? c.getCreatedAt().toString() : ""
                    );
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CenterSystemDetail getSystemCenterDetail(Integer centerId) {
        Partner center = getPartnerOrThrow(centerId);
        if (center.getType() != PartnerType.CENTER) {
            throw new ResourceNotFoundException("Center not found: #" + centerId);
        }

        List<SubPartnerSystemSummary> subPartners = partnerRepository.findByParentId(center.getId())
                .stream()
                .map(sp -> new SubPartnerSystemSummary(
                        sp.getId(),
                        sp.getName() != null ? sp.getName() : "",
                        sp.getEmail() != null ? sp.getEmail() : "",
                        sp.getPhone() != null ? sp.getPhone() : "",
                        sp.getStatus() != null ? sp.getStatus().name() : "",
                        sp.getAddress() != null ? sp.getAddress() : "",
                        sp.getCreatedAt() != null ? sp.getCreatedAt().toString() : ""
                )).toList();

        return new CenterSystemDetail(
                center.getId(),
                center.getName() != null ? center.getName() : "",
                center.getEmail() != null ? center.getEmail() : "",
                center.getPhone() != null ? center.getPhone() : "",
                center.getAddress() != null ? center.getAddress() : "",
                center.getStatus() != null ? center.getStatus().name() : "",
                center.getAvatarUrl() != null ? center.getAvatarUrl() : "",
                center.getPlanName() != null ? center.getPlanName() : "Free",
                subPartners
        );
    }

    @Override
    @Transactional
    public StatusUpdated updateCenterSystemStatus(Integer centerId, String status) {
        Partner center = getPartnerOrThrow(centerId);
        if (center.getType() != PartnerType.CENTER) {
            throw new ResourceNotFoundException("Center not found: #" + centerId);
        }
        PartnerStatus newStatus = parseStatus(status);
        center.setStatus(newStatus);
        partnerRepository.save(center);
        log.info("System Admin updated Center #{} status to {}", centerId, newStatus);
        return new StatusUpdated(centerId, newStatus);
    }

    // ──────────────────── System Admin: Partners ────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<PartnerSystemSummary> getSystemPartners() {
        List<Partner> partners = partnerRepository.findByType(PartnerType.PARTNER);

        // WHY: Batch resolve center names — tất cả partners có parentId trỏ về CENTER.
        // Collect unique parentIds, batch fetch, build map → tránh N+1.
        List<Integer> parentIds = partners.stream()
                .map(Partner::getParentId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        java.util.Map<Integer, String> centerNameMap = partnerRepository.findAllById(parentIds)
                .stream()
                .collect(java.util.stream.Collectors.toMap(
                        Partner::getId,
                        p -> p.getName() != null ? p.getName() : "Unknown"));

        PartnerCounts counts = partnerCounts(partners);
        return partners.stream().map(p -> new PartnerSystemSummary(
                p.getId(),
                orEmpty(p.getName()),
                orEmpty(p.getEmail()),
                orEmpty(p.getPhone()),
                orEmpty(p.getAddress()),
                p.getStatus() != null ? p.getStatus().name() : "",
                orEmpty(p.getAvatarUrl()),
                orEmpty(p.getPlanName()),
                p.getParentId() != null ? centerNameMap.getOrDefault(p.getParentId(), "—") : "Independent",
                counts.students(p.getId()),
                counts.teachers(p.getId()),
                counts.keys(p.getId()),
                p.getCreatedAt() != null ? p.getCreatedAt().toString() : ""
        )).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PartnerSystemDetail getSystemPartnerDetail(Integer partnerId) {
        Partner p = getPartnerOrThrow(partnerId);
        if (p.getType() != PartnerType.PARTNER) {
            throw new ResourceNotFoundException("Partner (type=PARTNER) not found: #" + partnerId);
        }

        String centerName = "Independent";
        Integer centerId = p.getParentId();
        if (centerId != null) {
            centerName = partnerRepository.findById(centerId)
                    .map(c -> c.getName() != null ? c.getName() : "Unknown")
                    .orElse("Unknown");
        }

        return new PartnerSystemDetail(
                p.getId(),
                orEmpty(p.getName()),
                orEmpty(p.getEmail()),
                orEmpty(p.getPhone()),
                orEmpty(p.getAddress()),
                p.getStatus() != null ? p.getStatus().name() : "",
                orEmpty(p.getAvatarUrl()),
                orEmpty(p.getCoverUrl()),
                orEmpty(p.getIntroduction()),
                orEmpty(p.getPlanName()),
                centerName,
                centerId,
                p.isVerified(),
                p.getIsTrial(),
                p.getTrialStartDate() != null ? p.getTrialStartDate().toString() : null,
                p.getTrialEndDate() != null ? p.getTrialEndDate().toString() : null,
                p.getSubscriptionExpiry() != null ? p.getSubscriptionExpiry().toString() : null,
                studentRepository.countByRootTenantId(p.getId()),
                teacherRepository.countByRootTenantId(p.getId()),
                keyRepository.countByPartnerId(p.getId()),
                p.getCreatedAt() != null ? p.getCreatedAt().toString() : ""
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PartnerSystemOverview getSystemPartnerOverview() {
        return new PartnerSystemOverview(
                partnerRepository.countByType(PartnerType.PARTNER),
                partnerRepository.countByTypeAndStatus(PartnerType.PARTNER, PartnerStatus.ACTIVATE),
                partnerRepository.countByTypeAndStatus(PartnerType.PARTNER, PartnerStatus.PENDING),
                partnerRepository.countByTypeAndStatus(PartnerType.PARTNER, PartnerStatus.SUSPENDED),
                0, // totalStudents - logic can be added later if needed
                0  // totalRevenue - logic can be added later if needed
        );
    }

    // ──────────────────── System Admin: Complexes ────────────────────

    /**
     * WHY: COMPLEX là tier mới — tổ hợp đa khu vực (Game, Education, Dining...).
     * Pattern giống getSystemCenters() nhưng filter theo PartnerType.COMPLEX.
     * subPartnerCount đại diện cho số "zones" con thuộc complex.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ComplexSystemSummary> getSystemComplexes() {
        List<Partner> complexes = partnerRepository.findAll().stream()
                .filter(p -> p.getType() == PartnerType.COMPLEX)
                .toList();
        Map<Integer, Long> childCounts = childCounts(complexes);
        return complexes.stream()
                .map(c -> {
                    long subPartnerCount = childCounts.getOrDefault(c.getId(), 0L);
                    return new ComplexSystemSummary(
                            c.getId(),
                            orEmpty(c.getName()),
                            orEmpty(c.getEmail()),
                            orEmpty(c.getPhone()),
                            orEmpty(c.getAddress()),
                            c.getStatus() != null ? c.getStatus().name() : "",
                            orEmpty(c.getAvatarUrl()),
                            orEmpty(c.getPlanName()),
                            orEmpty(c.getIntroduction()),
                            subPartnerCount,
                            c.getCreatedAt() != null ? c.getCreatedAt().toString() : "",
                            c.getComplexModel() != null ? c.getComplexModel().name() : "STANDARD"
                    );
                }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ComplexSystemOverview getSystemComplexOverview() {
        return new ComplexSystemOverview(
                partnerRepository.countByType(PartnerType.COMPLEX),
                partnerRepository.countByTypeAndStatus(PartnerType.COMPLEX, PartnerStatus.ACTIVATE),
                partnerRepository.countByTypeAndStatus(PartnerType.COMPLEX, PartnerStatus.PENDING),
                partnerRepository.countByTypeAndStatus(PartnerType.COMPLEX, PartnerStatus.SUSPENDED)
        );
    }

    @Override
    @Transactional
    public RegistrationResult createComplex(RegisterRequest request) {
        // Force type to COMPLEX regardless of input
        RegisterRequest data = new RegisterRequest(
                request.fullName(),
                request.username(),
                request.email(),
                request.phone(),
                null, // Password will be auto-generated in createUser
                "COMPLEX",
                "Professional Plus",
                null, null, null, null, null,
                request.complexModel(),
                // WHY pass country từ request?
                //   → System Admin chọn country khi tạo Complex → Partner.country
                //     được set ngay → tất cả KeyConfig/Order derive đúng currency.
                request.country(),
                request.referralCode(),
                request.referralSource(),
                request.landingPage()
        );
        return register(new RegisterWithFileRequest(data, null));
    }

    @Override
    @Transactional
    public RegistrationResult createCenter(RegisterRequest request) {
        // WHY không reuse register()? -> register() ép CENTER → Trial (chặn client tự
        //   gửi plan trả phí bypass thanh toán). Hyper License là gói admin cấp tay,
        //   nên build trực tiếp ở đây: force CENTER + Hyper License, full access,
        //   không trial/expiry. Mirror createComplex nhưng type=CENTER.
        validateRegistrationEmail(request.email());

        User user = createUser(request.fullName(), request.email(), request.phone(), UserRole.CENTER);

        Partner partner = Partner.builder()
                .userId(user.getId())
                .name(request.fullName())
                .email(request.email())
                .phone(request.phone())
                .type(PartnerType.CENTER)
                .status(PartnerStatus.ACTIVATE)
                .planName(PlanType.HYPER_LICENSE.getDisplayName())
                .isTrial(false)
                .subscriptionExpiry(null)
                // WHY quota null? -> Hyper License = full access, không giới hạn số
                //   Partner con. addSubPartner exempt HYPER_LICENSE khỏi quota check.
                .partnerQuota(null)
                .country(request.country())
                .sourceLang(LanguageResolver.fromCountry(request.country()))
                .translationLangs(TenantLanguageService.defaultLangsForNewTenant(
                        LanguageResolver.fromCountry(request.country())))
                .build();
        partnerRepository.save(partner);
        createFirstBranch(partner);

        log.info("Hyper License center created by admin: {} (#{})", request.email(), partner.getId());
        return new RegistrationResult(user.getId().toString(), partner.getId());
    }

    /**
     * P4.7 (docs/ROLE_FUNCTION_MAP.md §11.8): CENTER mới có ngay chi nhánh đầu tiên. Trụ sở không
     * vận hành lớp (luật 11.3.1 — luật về DỮ LIỆU), nên trung tâm một cơ sở trước đây phải tạo một
     * "chi nhánh" rồi đổi qua lại giữa 2 tài khoản. Giờ chủ chuỗi vận hành chi nhánh này qua bộ
     * chọn chi nhánh ở header (nhóm menu "Vận hành chi nhánh").
     *
     * <p>Khác {@link #addSubPartner}: KHÔNG tạo tài khoản đăng nhập, không email, không gửi thư —
     * tài khoản riêng chỉ cần khi chi nhánh có người quản lý riêng. Chiếm 1 suất trong
     * {@code partnerQuota} như mọi chi nhánh (Trial quota = 1 = đúng chi nhánh này). V16 backfill
     * cho CENTER cũ chưa có chi nhánh nào.</p>
     */
    private void createFirstBranch(Partner center) {
        Partner branch = Partner.builder()
                .name(center.getName())
                .parentId(center.getId())
                .type(PartnerType.PARTNER)
                .status(PartnerStatus.ACTIVATE)
                .planName(center.getPlanName() != null ? center.getPlanName() : "Trial")
                .sourceLang(center.getSourceLang())
                .country(center.getCountry())
                .operatedBy(OperatedBy.ROOT)
                .delegatedCapabilities(new java.util.ArrayList<>(DelegatedCapability.firstBranchDefaults()))
                .build();
        partnerRepository.save(branch);
        log.info("First branch #{} created for center #{}", branch.getId(), center.getId());
    }

    private String orEmpty(String value) {
        return value != null ? value : "";
    }

    // ──────────────────── Private helpers ────────────────────

    private Partner getPartnerOrThrow(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: #" + partnerId));
    }

    private void validateRegistrationEmail(String email) {
        if (partnerRepository.existsByEmail(email)) {
            throw new BusinessException("Partner with email '" + email + "' already exists.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("User with email '" + email + "' already exists.");
        }
    }

    /**
     * WHY: Tách logic tạo User ra helper — .NET lặp lại đoạn này 4 lần
     * (AddPartner, CreateAcademic, CreateSales, CreateReception).
     */
    private User createUser(String fullName, String email, String phone, UserRole role) {
        // UAT 2.1.3: không gửi mật khẩu tạm nữa; chủ đơn vị tự đặt mật khẩu qua link một lần (72 giờ).
        NewUser created = createUserSilently(fullName, email, phone, role);
        authService.sendAccountSetupLink(created.user(), role.name());
        return created.user();
    }

    /** Như {@link #createUser} nhưng KHÔNG gửi thư: người gọi tự gửi sau commit (nâng cấp Lite chạy trong transaction có thể rollback). */
    private NewUser createUserSilently(String fullName, String email, String phone, UserRole role) {
        String rawPassword = passwordGenerator.generate(12);
        User user = User.builder()
                .username(email)
                .email(email)
                .fullName(fullName)
                .phoneNumber(phone)
                .password(passwordEncoder.encode(rawPassword))
                .isActive(true)
                .roles(Set.of(role))
                .build();
        userRepository.save(user);
        return new NewUser(user, rawPassword);
    }

    private record NewUser(User user, String rawPassword) {}

    private PartnerType resolvePartnerType(String userType) {
        return switch (userType.trim().toLowerCase()) {
            case "center" -> PartnerType.CENTER;
            case "complex" -> PartnerType.COMPLEX;
            case "moovpass" -> PartnerType.MOOVPASS;
            default -> PartnerType.PARTNER;
        };
    }

    private UserRole resolveUserRole(String userType) {
        return switch (userType.trim().toLowerCase()) {
            case "center" -> UserRole.CENTER;
            case "complex" -> UserRole.COMPLEX;
            default -> UserRole.PARTNER;
        };
    }

    private PartnerStatus parseStatus(String status) {
        try {
            return PartnerStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid partner status: '" + status + "'. "
                    + "Allowed: PENDING, ACTIVATE, APPROVED, REJECTED, SUSPENDED, INACTIVE.");
        }
    }

    // ──────────────────── Entity → DTO mappers ────────────────────

    private PartnerSummary toSummary(Partner p) {
        return new PartnerSummary(
                p.getId(), p.getName(), p.getEmail(), p.getPhone(), p.getAddress(),
                p.getCountry(),
                p.getType(), p.getStatus(), p.getAvatarUrl(), p.getIntroduction(),
                p.getPlanName(), p.getCreatedAt()
        );
    }

    private PartnerDetail toDetail(Partner p) {
        return new PartnerDetail(
                p.getId(), p.getName(), p.getEmail(), p.getPhone(), p.getAddress(),
                p.getType(), p.getStatus(), p.getAvatarUrl(), p.getCoverUrl(),
                p.getIntroduction(), p.getImage(), p.getCountry(),
                p.isVerified(), p.getIsTrial(),
                p.getTrialStartDate(), p.getTrialEndDate(),
                p.getPlanName(), p.getSubscriptionExpiry(),
                p.getParentId(), p.getBankAccounts(), p.getPassConfigs(),
                p.getCreatedAt(), p.getUpdatedAt()
        );
    }
}
