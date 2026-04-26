package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.enums.PassConfigType;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * TenantService — xử lý subdomain/tenant logic.
 *
 * WHY chỉ CENTER và COMPLEX có subdomain?
 * -> Partner thường truy cập qua path của tenant-root: {center-slug}/partners/{partnerSlug}
 *    hoặc {complex-slug}/zones/{zoneId}. Điều này giúp:
 *    1. Giảm chi phí DNS/cert cho subdomain vô tội vạ.
 *    2. Giữ ngữ cảnh điều hướng — visitor biết đang ở hệ sinh thái nào.
 *    3. Đơn giản middleware FE: slug → bắt buộc là CENTER/COMPLEX, tất cả còn lại 404.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantServiceImpl implements TenantService {

    /** Chỉ các type này mới có subdomain riêng. */
    private static final Set<PartnerType> TENANT_ROOT_TYPES =
            Set.of(PartnerType.CENTER, PartnerType.COMPLEX);

    private final PartnerRepository partnerRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final CourseDataRepository courseDataRepository;
    private final TeacherRepository teacherRepository;
    private final EventRepository eventRepository;
    private final CenterKeyConfigRepository keyConfigRepository;

    @Value("${app.tenant.base-domain:moovpark.com}")
    private String baseDomain;

    // ==========================================
    // PUBLIC API — resolve slug
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public PublicTenantResponse getTenantBySlug(String slug) {
        return buildPublicTenant(resolveTenantRoot(slug));
    }

    /**
     * Builder thuan: nhan Partner da resolve, dung cho ca single endpoint lan aggregated.
     * WHY tach builder?
     *   → getPublicLanding goi 3 builder voi cung 1 Partner → tranh re-query findBySlug
     *     3 lan, va dam bao 3 builder thay nhau dung cung Hibernate Session cache.
     */
    private PublicTenantResponse buildPublicTenant(Partner partner) {
        // CENTER → sub-partners = chi nhánh nhượng quyền
        // COMPLEX → sub-partners = zones (Partner type=PARTNER, parent=COMPLEX)
        // Dùng chung query findByParentId → unified directory schema.
        List<SubPartnerBrief> subPartners = partnerRepository.findByParentId(partner.getId()).stream()
                .filter(child -> !isTrialPlan(child) && child.getStatus() != PartnerStatus.SUSPENDED)
                .map(this::toSubPartnerBrief)
                .toList();

        String complexModel = partner.getType() == PartnerType.COMPLEX && partner.getComplexModel() != null
                ? partner.getComplexModel().name()
                : null;

        // Aggregate events: root + cac sub-partners (zones cho COMPLEX, branch cho CENTER).
        // WHY gom?
        //   → Sau khi move Events xuong cap PARTNER (sub-partner), root khong tu tao event
        //     nua. De landing chuoi van hien thi event marketing → fetch theo
        //     partnerIds = [root, ...children]. Pattern nay giong getPublicCourses/Teachers.
        //   → Visitor vao landing COMPLEX thay ngay event hot tu cac zone, khong phai
        //     click vao tung zone moi biet.
        List<Integer> eventPartnerIds = new ArrayList<>();
        eventPartnerIds.add(partner.getId());
        eventPartnerIds.addAll(partnerRepository.findIdsByParentId(partner.getId()));

        List<PublicEventBrief> events = eventRepository
                .findByPartnerIdInAndIsActiveTrueOrderByStartDateDesc(eventPartnerIds)
                .stream()
                .map(this::toPublicEventBrief)
                .toList();

        // Lấy danh sách signature programs của tenant root (COMPLEX/CENTER)
        List<SignatureProgramBrief> signaturePrograms = programRepository.findByPartnerId(partner.getId()).stream()
                .map(this::toSignatureProgramBrief)
                .toList();

        // Lấy danh sách vé (tickets)
        List<TicketBrief> tickets = keyConfigRepository.findByPartnerIdAndEffectiveToIsNull(partner.getId()).stream()
                .map(this::toTicketBrief)
                .toList();

        BrandingTheme theme = toBrandingTheme(partner.getTenantSetting());

        return new PublicTenantResponse(
                partner.getId(),
                partner.getSlug(),
                partner.getType().name(),
                partner.getName(),
                partner.getIntroduction(),
                partner.getAvatarUrl(),
                partner.getCoverUrl(),
                partner.getEmail(),
                partner.getPhone(),
                partner.getAddress(),
                theme,
                subPartners,
                complexModel,
                events,
                signaturePrograms,
                tickets
        );
    }

    /**
     * Map TenantSetting → BrandingTheme (record).
     *
     * WHY null-safe + 1 helper duy nhất?
     *   → Cả PublicTenantResponse lẫn TenantAdminInfo đều cần theme. DRY — đổi
     *     branding field ở 1 chỗ, cả 2 response cùng nhận. Nếu ts null (partner
     *     chưa từng cấu hình) → trả về theme toàn null, FE fallback default.
     */
    private BrandingTheme toBrandingTheme(TenantSetting ts) {
        if (ts == null) {
            return new BrandingTheme(
                    null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null
            );
        }
        return new BrandingTheme(
                ts.getSlogan(),
                ts.getPrimaryColor(),
                ts.getSecondaryColor(),
                ts.getAccentColor(),
                ts.getHeaderColor(),
                ts.getHeaderTextColor(),
                ts.getFooterColor(),
                ts.getFooterTextColor(),
                ts.getSectionColor(),
                ts.getBodyTextColor(),
                ts.getHeadingColor(),
                ts.getLinkColor(),
                ts.getMutedTextColor(),
                ts.getButtonColor(),
                ts.getButtonTextColor(),
                ts.getCtaButtonColor(),
                ts.getCtaButtonTextColor(),
                ts.getFontFamily(),
                ts.getHeadingFontFamily(),
                ts.getFontScale(),
                ts.getBorderRadius(),
                ts.getLogoSize(),
                ts.getHeroOverlayColor(),
                ts.getHeroOverlayOpacity(),
                ts.getFacebookUrl(),
                ts.getInstagramUrl(),
                ts.getYoutubeUrl(),
                ts.getTiktokUrl(),
                ts.getZaloUrl(),
                ts.getLinkedinUrl(),
                ts.getCustomCss()
        );
    }

    private PublicEventBrief toPublicEventBrief(Event e) {
        return new PublicEventBrief(
                e.getId(),
                e.getTitle(),
                e.getDescription(),
                e.getCoverImage(),
                e.getTag(),
                e.getStartDate() != null ? e.getStartDate().toString() : null,
                e.getEndDate() != null ? e.getEndDate().toString() : null,
                e.getLocation(),
                e.getCtaText(),
                e.getCtaPhone()
        );
    }

    // ==========================================
    // ADMIN API — tenant info cho Partner hiện tại
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public TenantAdminInfo getAdminInfo(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        boolean isTrial = isTrialPlan(partner);
        boolean isTenantRoot = TENANT_ROOT_TYPES.contains(partner.getType());

        // Chỉ CENTER/COMPLEX mới đếm con; PARTNER thường không có children logic.
        int subPartnerCount = isTenantRoot
                ? partnerRepository.findIdsByParentId(partner.getId()).size()
                : 0;

        String complexModel = partner.getType() == PartnerType.COMPLEX && partner.getComplexModel() != null
                ? partner.getComplexModel().name()
                : null;

        // WHY chỉ build subdomainUrl cho tenant root + không trial?
        // -> Partner/MoovPass không có subdomain riêng; Trial chưa trả tiền.
        String subdomainUrl = (isTenantRoot && partner.getSlug() != null && !isTrial)
                ? "https://" + partner.getSlug() + "." + baseDomain
                : null;

        BrandingTheme theme = toBrandingTheme(partner.getTenantSetting());

        return new TenantAdminInfo(
                partner.getId(),
                isTrial || !isTenantRoot ? null : partner.getSlug(),
                subdomainUrl,
                partner.getType() != null ? partner.getType().name() : "PARTNER",
                partner.getName(),
                partner.getIntroduction(),
                partner.getAvatarUrl(),
                partner.getCoverUrl(),
                theme,
                subPartnerCount,
                isTenantRoot && partner.getSlug() != null && !isTrial
                        && "ACTIVATE".equalsIgnoreCase(String.valueOf(partner.getStatus())),
                isTrial,
                complexModel
        );
    }

    // ==========================================
    // AUTO-PROVISION SLUG
    // ==========================================

    /**
     * WHY chỉ cho CENTER/COMPLEX có slug?
     * -> Subdomain là tài nguyên giới hạn (1 slug = 1 DNS record). Partner thường
     *    truy cập qua path dưới subdomain của tenant root. Cấm sớm ở đây để tránh
     *    Partner gọi ensureSlug "chiếm" slug mà không hợp lệ.
     */
    @Override
    @Transactional
    public String ensureSlug(Integer partnerId) {
        Partner partner = findPartner(partnerId);

        if (!TENANT_ROOT_TYPES.contains(partner.getType())) {
            throw new BusinessException(
                    "Only CENTER and COMPLEX can have a subdomain slug.");
        }

        if (isTrialPlan(partner)) {
            throw new BusinessException(
                    "Subdomain is a paid feature. Please upgrade your plan to activate your subdomain.");
        }

        if (partner.getSlug() != null && !partner.getSlug().isBlank()) {
            return partner.getSlug();
        }

        String baseSlug = SlugGenerator.toSlug(partner.getName());
        if (baseSlug.isBlank()) {
            baseSlug = "partner-" + partnerId;
        }

        String uniqueSlug = resolveUniqueSlug(baseSlug);
        partner.setSlug(uniqueSlug);
        partnerRepository.save(partner);

        log.info("Auto-provisioned slug for partnerId={}: {}", partnerId, uniqueSlug);
        return uniqueSlug;
    }

    // ==========================================
    // PUBLIC CATALOG — courses + teachers cho visitor
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<PublicProgramResponse> getPublicCourses(String slug) {
        return buildPublicCourses(resolveTenantRoot(slug));
    }

    private List<PublicProgramResponse> buildPublicCourses(Partner partner) {
        List<Integer> partnerIds = new ArrayList<>();
        partnerIds.add(partner.getId());

        if (partner.getType() == PartnerType.COMPLEX) {
            partnerIds.addAll(partnerRepository.findIdsByParentId(partner.getId()));
        }

        List<AcademicProgram> programs = programRepository.findByPartnerIdIn(partnerIds);
        if (programs.isEmpty()) return Collections.emptyList();

        List<Course> allCourses = courseRepository.findByPartnerIdIn(partnerIds);
        List<CourseData> allCourseData = courseDataRepository.findByPartnerIdInAndIsActiveTrue(partnerIds);

        Map<Integer, CourseData> courseDataMap = allCourseData.stream()
                .collect(Collectors.toMap(CourseData::getCourseId, cd -> cd, (a, b) -> a));

        return programs.stream()
                .map(program -> {
                    List<PublicCourseResponse> courses = allCourses.stream()
                            .filter(c -> c.getProgramId() == program.getId())
                            .map(course -> {
                                CourseData cd = courseDataMap.get(course.getId());
                                return new PublicCourseResponse(
                                        course.getId(),
                                        course.getTitle(),
                                        course.getLevel(),
                                        course.getTotalLessons(),
                                        cd != null ? cd.getImageUrl() : null,
                                        cd != null ? cd.getGallery() : null,
                                        cd != null ? cd.getIntroduction() : null,
                                        cd != null ? cd.getExtraFields() : null
                                );
                            })
                            .toList();
                    return new PublicProgramResponse(
                            program.getId(),
                            program.getName(),
                            program.getDescription(),
                            program.getImageUrl(),
                            courses
                    );
                })
                .filter(p -> !p.courses().isEmpty())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PublicTeacherResponse> getPublicTeachers(String slug) {
        return buildPublicTeachers(resolveTenantRoot(slug));
    }

    /**
     * Aggregated endpoint — gop tenant + programs + teachers vao 1 transaction read-only.
     * WHY @Transactional(readOnly=true) bao trum?
     *   → 1 connection acquisition, 1 Hibernate Session, share entity cache giua 3 builder.
     *     resolveTenantRoot chi chay 1 lan thay vi 3 → tiet kiem 2 query findBySlug.
     */
    @Override
    @Transactional(readOnly = true)
    public PublicLandingResponse getPublicLanding(String slug) {
        Partner partner = resolveTenantRoot(slug);
        return new PublicLandingResponse(
                buildPublicTenant(partner),
                buildPublicCourses(partner),
                buildPublicTeachers(partner)
        );
    }

    private List<PublicTeacherResponse> buildPublicTeachers(Partner partner) {
        List<Integer> partnerIds = new java.util.ArrayList<>();
        partnerIds.add(partner.getId());

        if (partner.getType() == PartnerType.COMPLEX) {
            partnerIds.addAll(partnerRepository.findIdsByParentId(partner.getId()));
        }

        return teacherRepository.findByPartnerIdIn(partnerIds).stream()
                .filter(Teacher::isActive)
                .map(t -> new PublicTeacherResponse(
                        t.getId(),
                        t.getFullName(),
                        t.getAvatar(),
                        t.getDegree(),
                        t.getAreaOfExpertise(),
                        t.getYearsOfExperience()
                ))
                .toList();
    }

    // ==========================================
    // PRIVATE HELPERS
    // ==========================================

    /**
     * Resolve subdomain slug → Partner (chỉ CENTER/COMPLEX). Block Trial.
     *
     * WHY validate type ở đây?
     * -> Defense-in-depth. Nếu data legacy tồn tại Partner thường có slug,
     *    endpoint public vẫn phải reject → ép dữ liệu sạch dần.
     */
    private Partner resolveTenantRoot(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));
        if (!TENANT_ROOT_TYPES.contains(partner.getType())) {
            throw new ResourceNotFoundException("Tenant not found: " + slug);
        }
        if (isTrialPlan(partner)) {
            throw new ResourceNotFoundException("Tenant not available: " + slug);
        }
        return partner;
    }

    private boolean isTrialPlan(Partner partner) {
        if (Boolean.TRUE.equals(partner.getIsTrial())) return true;
        PlanType plan = PlanType.fromDisplayName(partner.getPlanName());
        return plan == PlanType.TRIAL;
    }

    private Partner findPartner(Integer partnerId) {
        return partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
    }

    private String resolveUniqueSlug(String baseSlug) {
        if (!partnerRepository.existsBySlug(baseSlug)) return baseSlug;
        for (int i = 2; i <= 100; i++) {
            String candidate = baseSlug + "-" + i;
            if (!partnerRepository.existsBySlug(candidate)) return candidate;
        }
        throw new IllegalStateException("Cannot generate unique slug for: " + baseSlug);
    }

    private SubPartnerBrief toSubPartnerBrief(Partner p) {
        int courses = courseRepository.findByPartnerId(p.getId()).size();
        int teachers = (int) teacherRepository.findByPartnerId(p.getId()).stream()
                .filter(Teacher::isActive).count();

        // Lấy programs trực thuộc Zone/Partner này
        List<SignatureProgramBrief> programs = programRepository.findByPartnerId(p.getId()).stream()
                .map(this::toSignatureProgramBrief)
                .toList();

        return new SubPartnerBrief(
                p.getId(), p.getSlug(), p.getName(),
                p.getIntroduction(), p.getAvatarUrl(), p.getCoverUrl(),
                p.getAddress(), p.getPhone(),
                courses, teachers,
                programs
        );
    }

    private SignatureProgramBrief toSignatureProgramBrief(AcademicProgram p) {
        // NOTE: Hiện tại AcademicProgram entity chưa có full branding fields (icon, themeColor...).
        // Map tạm từ các dât có sẵn để FE không bị crash.
        return new SignatureProgramBrief(
                p.getId(),
                p.getName(),
                p.getDescription() != null && p.getDescription().length() > 100 
                    ? p.getDescription().substring(0, 97) + "..." 
                    : p.getDescription(),
                "Sparkles", // Default icon
                p.getImageUrl(),
                "blue",     // Default theme
                0,          // Default order
                Collections.emptyList() // Gallery empty cho brief
        );
    }

    private TicketBrief toTicketBrief(CenterKeyConfig c) {
        List<String> features = Collections.emptyList();
        if (c.getMarketingFeatures() != null && !c.getMarketingFeatures().isBlank()) {
            features = Arrays.asList(c.getMarketingFeatures().split("\n"));
        }
        String name = c.getMarketingName();
        if (name == null || name.isBlank()) {
            name = c.getPassTypeName();
        }

        return new TicketBrief(
                c.getId(),
                name,
                c.getPassType(),
                c.getPrice() != null ? c.getPrice().doubleValue() : 0.0,
                c.getCurrencyCode(),
                features,
                c.getPassType() == 2 // Mẫu: Day Pass được coi là featured
        );
    }
}
