package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.TenantMapResponses.TenantMapBrief;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.enums.PlanType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.models.enums.PassConfigType;
import com.moovpark.moovparkbackend.services.TenantMapService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import com.moovpark.moovparkbackend.utils.SlugValidator;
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
    private final TenantMapService tenantMapService;

    @Value("${app.tenant.base-domain:moovpark.com}")
    private String baseDomain;

    // ==========================================
    // PUBLIC API — resolve slug
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public PublicTenantResponse getTenantBySlug(String slug, String lang) {
        return buildPublicTenant(resolveTenantRoot(slug), lang);
    }

    /**
     * Builder thuan: nhan Partner da resolve, dung cho ca single endpoint lan aggregated.
     * WHY tach builder?
     *   → getPublicLanding goi 3 builder voi cung 1 Partner → tranh re-query findBySlug
     *     3 lan, va dam bao 3 builder thay nhau dung cung Hibernate Session cache.
     */
    private PublicTenantResponse buildPublicTenant(Partner partner, String lang) {
        // Resolve target lang ngay tu dau de toan bo translatable field cung dung 1 ref.
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = partner.getSourceLang();
        // CENTER → sub-partners = chi nhánh nhượng quyền
        // COMPLEX → sub-partners = zones (Partner type=PARTNER, parent=COMPLEX)
        // Dùng chung query findByParentId → unified directory schema.
        // Sub-partners: localize introduction theo target lang. Source lang fallback ve
        // cua chinh sub-partner (uu tien) hoac parent. WHY: chuoi co the operate da quoc
        // gia → mỗi chi nhanh nhap content bang lang khac nhau.
        List<SubPartnerBrief> subPartners = partnerRepository.findByParentId(partner.getId()).stream()
                .filter(child -> !isTrialPlan(child) && child.getStatus() != PartnerStatus.SUSPENDED)
                .map(child -> toSubPartnerBrief(child, targetLang))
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
                .map(e -> toPublicEventBrief(e, targetLang, sourceLang))
                .toList();

        // Signature programs cua tenant root — localize name/description theo target lang.
        List<SignatureProgramBrief> signaturePrograms = programRepository.findByPartnerId(partner.getId()).stream()
                .map(p -> toSignatureProgramBrief(p, targetLang, sourceLang))
                .toList();

        // Lấy danh sách vé (tickets) — localize marketingName/Features theo target lang.
        List<TicketBrief> tickets = keyConfigRepository.findByPartnerIdAndEffectiveToIsNull(partner.getId()).stream()
                .map(c -> toTicketBrief(c, targetLang, sourceLang))
                .toList();

        List<PublicTeacherResponse> teachers = buildPublicTeachers(partner);

        BrandingTheme theme = toBrandingTheme(partner.getTenantSetting(), targetLang, sourceLang);

        // Map config — chi populate cho COMPLEX. Null khi:
        //   - Partner khong phai COMPLEX (CENTER khong co section map trong template).
        //   - Partner COMPLEX chua upload, hoac mode=NONE (service tu tra null).
        TenantMapBrief mapBrief = partner.getType() == PartnerType.COMPLEX
                ? tenantMapService.getBriefByPartnerId(partner.getId())
                : null;

        // Localize introduction theo target lang. Fallback chain: i18n[lang] → i18n[source] → raw.
        String localizedIntro = LocalizationHelper.pick(
                partner.getIntroductionI18n(),
                partner.getIntroduction(),
                targetLang,
                sourceLang
        );

        return new PublicTenantResponse(
                partner.getId(),
                partner.getSlug(),
                partner.getType().name(),
                partner.getName(),
                localizedIntro,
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
                tickets,
                teachers,
                mapBrief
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
    private BrandingTheme toBrandingTheme(TenantSetting ts, String targetLang, String sourceLang) {
        if (ts == null) {
            return new BrandingTheme(
                    null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null
            );
        }
        // Slogan la translatable — pick theo target lang.
        String localizedSlogan = LocalizationHelper.pick(
                ts.getSloganI18n(), ts.getSlogan(), targetLang, sourceLang);
        return new BrandingTheme(
                localizedSlogan,
                ts.getPrimaryColor(),
                ts.getSecondaryColor(),
                ts.getAccentColor(),
                ts.getHeaderColor(),
                ts.getHeaderTextColor(),
                ts.getHeaderTransparentOnHero(),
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
        return toPublicEventBrief(e, LocalizationHelper.DEFAULT_LANG, null);
    }

    /** Localized variant — pick title/description theo target lang. */
    private PublicEventBrief toPublicEventBrief(Event e, String targetLang, String sourceLang) {
        return new PublicEventBrief(
                e.getId(),
                LocalizationHelper.pick(e.getTitleI18n(), e.getTitle(), targetLang, sourceLang),
                LocalizationHelper.pick(e.getDescriptionI18n(), e.getDescription(), targetLang, sourceLang),
                e.getCoverImage(),
                e.getTag(),
                e.getStartDate() != null ? e.getStartDate().toString() : null,
                e.getEndDate() != null ? e.getEndDate().toString() : null,
                e.getLocation(),
                LocalizationHelper.pick(e.getCtaTextI18n(), e.getCtaText(), targetLang, sourceLang),
                e.getCtaPhone(),
                e.getCapacity(),
                e.getCurrentBookings() == null ? 0 : e.getCurrentBookings(),
                e.isFull()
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

        // Admin xem source nguyen ban (khong dich) — sourceLang == targetLang ⇒ pick tra source.
        String adminLang = partner.getSourceLang() != null ? partner.getSourceLang() : LocalizationHelper.DEFAULT_LANG;
        BrandingTheme theme = toBrandingTheme(partner.getTenantSetting(), adminLang, adminLang);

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
                complexModel,
                partner.getSourceLang(),
                partner.getCountry()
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

    /**
     * User-driven slug assignment. Lock vinh vien sau khi save.
     *
     * WHY tach khoi ensureSlug?
     *   -> ensureSlug = idempotent auto-gen (legacy, payment IPN fallback).
     *      assignSlug = strict, user-input, lock-on-save. Hai contract hoan
     *      toan khac nhau -> tach method ro hon than 1 method co param flag.
     *
     * WHY validate lai o BE du FE da check?
     *   -> Endpoint co the bi goi truc tiep (curl/Postman). Trust boundary
     *      chinh la BE -> bat buoc re-validate.
     */
    @Override
    @Transactional
    public String assignSlug(Integer partnerId, String requestedSlug) {
        Partner partner = findPartner(partnerId);

        if (!TENANT_ROOT_TYPES.contains(partner.getType())) {
            throw new BusinessException(
                    "Only CENTER and COMPLEX can have a subdomain slug.");
        }
        if (isTrialPlan(partner)) {
            throw new BusinessException(
                    "Subdomain is a paid feature. Please upgrade your plan to activate your subdomain.");
        }

        // Lock check: 1 lan duy nhat. Khong cho doi.
        if (partner.getSlug() != null && !partner.getSlug().isBlank()) {
            throw new BusinessException(
                    "Subdomain has already been activated and cannot be changed. "
                    + "Contact support if you need to update it.");
        }

        String normalized = SlugValidator.normalize(requestedSlug);
        String formatError = SlugValidator.validate(normalized);
        if (formatError != null) {
            throw new BusinessException(formatError);
        }
        if (partnerRepository.existsBySlug(normalized)) {
            throw new BusinessException(
                    "This subdomain is already taken. Please choose another.");
        }

        partner.setSlug(normalized);
        partnerRepository.save(partner);

        log.info("Slug assigned by user for partnerId={}: {}", partnerId, normalized);
        return normalized;
    }

    @Override
    @Transactional(readOnly = true)
    public SlugCheckResponse checkSlugAvailability(String requestedSlug) {
        String normalized = SlugValidator.normalize(requestedSlug);

        String formatError = SlugValidator.validate(normalized);
        if (formatError != null) {
            // Format/reserved violations: khong suggest, user phai sua.
            return new SlugCheckResponse(false, formatError, null);
        }
        if (partnerRepository.existsBySlug(normalized)) {
            // Unique conflict: BE goi y bien the (normalized + suffix) de UX nhanh.
            String suggestion = resolveUniqueSlug(normalized);
            return new SlugCheckResponse(
                    false,
                    "This subdomain is already taken.",
                    suggestion.equals(normalized) ? null : suggestion);
        }
        return new SlugCheckResponse(true, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public String suggestSlug(Integer partnerId) {
        Partner partner = findPartner(partnerId);

        String baseSlug = SlugGenerator.toSlug(partner.getName());
        if (baseSlug.isBlank() || baseSlug.length() < SlugValidator.MIN_LENGTH) {
            baseSlug = "center-" + partnerId;
        }
        if (baseSlug.length() > SlugValidator.MAX_LENGTH) {
            baseSlug = baseSlug.substring(0, SlugValidator.MAX_LENGTH);
            // Trim trailing hyphen sau khi cat (vi du "abc-def-" -> "abc-def").
            while (baseSlug.endsWith("-")) {
                baseSlug = baseSlug.substring(0, baseSlug.length() - 1);
            }
        }
        // Reserved: them suffix de tranh.
        if (SlugValidator.isReserved(baseSlug)) {
            baseSlug = baseSlug + "-" + partnerId;
        }
        return resolveUniqueSlug(baseSlug);
    }

    // ==========================================
    // PUBLIC CATALOG — courses + teachers cho visitor
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<PublicProgramResponse> getPublicCourses(String slug, String lang) {
        return buildPublicCourses(resolveTenantRoot(slug), lang);
    }

    private List<PublicProgramResponse> buildPublicCourses(Partner partner) {
        return buildPublicCourses(partner, LocalizationHelper.DEFAULT_LANG);
    }

    /**
     * Localized variant — apply LocalizationHelper.pick cho program.name/description
     * va course.title theo target lang.
     */
    private List<PublicProgramResponse> buildPublicCourses(Partner partner, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = partner.getSourceLang();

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
                                        LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), targetLang, sourceLang),
                                        course.getLevel(),
                                        course.getTotalLessons(),
                                        cd != null ? cd.getImageUrl() : null,
                                        cd != null ? cd.getGallery() : null,
                                        cd != null ? LocalizationHelper.pick(
                                                cd.getIntroductionI18n(), cd.getIntroduction(), targetLang, sourceLang) : null,
                                        cd != null ? cd.getExtraFields() : null
                                );
                            })
                            .toList();
                    return new PublicProgramResponse(
                            program.getId(),
                            LocalizationHelper.pick(program.getNameI18n(), program.getName(), targetLang, sourceLang),
                            LocalizationHelper.pick(program.getDescriptionI18n(), program.getDescription(), targetLang, sourceLang),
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
    public PublicLandingResponse getPublicLanding(String slug, String lang) {
        Partner partner = resolveTenantRoot(slug);
        return new PublicLandingResponse(
                buildPublicTenant(partner, lang),
                buildPublicCourses(partner, lang),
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
                .filter(t -> t.isActive() && t.isShowOnWeb())
                .map(t -> new PublicTeacherResponse(
                        t.getId(),
                        t.getFullName(),
                        t.getAvatar(),
                        t.getDegree(),
                        t.getAreaOfExpertise(),
                        t.getYearsOfExperience(),
                        t.isShowOnWeb()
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

    /** Backward-compat overload — fallback default lang khi caller chua co context lang. */
    private SubPartnerBrief toSubPartnerBrief(Partner p) {
        return toSubPartnerBrief(p, LocalizationHelper.DEFAULT_LANG);
    }

    /**
     * Localized variant — pick introduction + program name/desc theo target lang.
     *
     * WHY mỗi sub-partner co sourceLang rieng?
     *   → CENTER chuoi co the franchise da quoc gia. Branch o Sing nhap tieng Anh,
     *     branch o VN nhap tieng Viet → sourceLang phai resolve theo Partner cua
     *     chinh sub-partner, khong phai parent.
     */
    private SubPartnerBrief toSubPartnerBrief(Partner p, String targetLang) {
        String childSourceLang = p.getSourceLang();
        int courses = courseRepository.findByPartnerId(p.getId()).size();
        int teachers = (int) teacherRepository.findByPartnerId(p.getId()).stream()
                .filter(Teacher::isActive).count();

        List<SignatureProgramBrief> programs = programRepository.findByPartnerId(p.getId()).stream()
                .map(prog -> toSignatureProgramBrief(prog, targetLang, childSourceLang))
                .toList();

        return new SubPartnerBrief(
                p.getId(), p.getSlug(), p.getName(),
                LocalizationHelper.pick(p.getIntroductionI18n(), p.getIntroduction(), targetLang, childSourceLang),
                p.getAvatarUrl(), p.getCoverUrl(),
                p.getAddress(), p.getPhone(),
                courses, teachers,
                programs
        );
    }

    /** Backward-compat overload — fallback default lang. */
    private SignatureProgramBrief toSignatureProgramBrief(AcademicProgram p) {
        return toSignatureProgramBrief(p, LocalizationHelper.DEFAULT_LANG, null);
    }

    private SignatureProgramBrief toSignatureProgramBrief(AcademicProgram p, String targetLang, String sourceLang) {
        // NOTE: Hiện tại AcademicProgram entity chưa có full branding fields (icon, themeColor...).
        // Map tạm từ các dât có sẵn để FE không bị crash.
        String localizedName = LocalizationHelper.pick(p.getNameI18n(), p.getName(), targetLang, sourceLang);
        String localizedDesc = LocalizationHelper.pick(p.getDescriptionI18n(), p.getDescription(), targetLang, sourceLang);
        String shortDesc = localizedDesc != null && localizedDesc.length() > 100
                ? localizedDesc.substring(0, 97) + "..."
                : localizedDesc;
        return new SignatureProgramBrief(
                p.getId(),
                localizedName,
                shortDesc,
                "Sparkles", // Default icon
                p.getImageUrl(),
                "blue",     // Default theme
                0,          // Default order
                Collections.emptyList() // Gallery empty cho brief
        );
    }

    /**
     * Build TicketBrief tu CenterKeyConfig + localize marketing copy.
     *
     * WHY pick TRUOC khi split('\n')?
     *   → marketingFeatures luu 1 chuoi raw "feat1\nfeat2\nfeat3". Listener gui ca
     *     chuoi sang Azure → cache i18n["en"] = "feat1_en\nfeat2_en\nfeat3_en".
     *     Neu split TRUOC pick → mat newline trong key → khong match dich.
     *     Pick LocalizationHelper voi raw string roi split sau moi giu duoc cau truc.
     */
    private TicketBrief toTicketBrief(CenterKeyConfig c, String targetLang, String sourceLang) {
        String localizedFeatures = LocalizationHelper.pick(
                c.getMarketingFeaturesI18n(), c.getMarketingFeatures(), targetLang, sourceLang);
        List<String> features = Collections.emptyList();
        if (localizedFeatures != null && !localizedFeatures.isBlank()) {
            features = Arrays.asList(localizedFeatures.split("\n"));
        }

        String localizedName = LocalizationHelper.pick(
                c.getMarketingNameI18n(), c.getMarketingName(), targetLang, sourceLang);
        if (localizedName == null || localizedName.isBlank()) {
            // Fallback cuoi cung: ten generic theo passType (khong can dich, hard-coded EN).
            localizedName = c.getPassTypeName();
        }

        return new TicketBrief(
                c.getId(),
                localizedName,
                c.getPassType(),
                c.getPrice() != null ? c.getPrice().doubleValue() : 0.0,
                c.getCurrencyCode(),
                features,
                c.getPassType() == 2 // Mẫu: Day Pass được coi là featured
        );
    }
}
