package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.config.CacheConfig;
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
import com.moovpark.moovparkbackend.services.PublicWebsitePolicy;
import com.moovpark.moovparkbackend.services.RevalidationService;
import com.moovpark.moovparkbackend.services.TenantMapService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LandingCopyDiff;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.utils.SlugGenerator;
import com.moovpark.moovparkbackend.utils.SlugValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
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

    /**
     * Type là "tenant root" (có children, dùng cho scoping + đếm sub-partner).
     * KHÁC với quyền có trang public — xem {@link PublicWebsitePolicy}.
     */
    private static final Set<PartnerType> TENANT_ROOT_TYPES =
            Set.of(PartnerType.CENTER, PartnerType.COMPLEX);

    private final PartnerRepository partnerRepository;
    // Quyền có website công khai (COMPLEX | CENTER có add-on Website/Hyper) — luật
    // dùng chung với JWT claim hasWebsite, không tự suy lại ở đây (bài học L13).
    private final PublicWebsitePolicy publicWebsitePolicy;
    private final StaffRepository staffRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final CourseDataRepository courseDataRepository;
    private final LessonRepository lessonRepository;
    private final TeacherRepository teacherRepository;
    private final EventRepository eventRepository;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final TenantMapService tenantMapService;
    private final com.moovpark.moovparkbackend.services.TenantLanguageService tenantLanguageService;
    // getContentCounts (§9.6) — dem noi dung theo section, canh bao editor section
    // BAT nhung rong. Chi doc, dung lai method + filter DA CO trong buildPublicTenant
    // (khong tu bia query moi — dam bao dem dung khop voi cai khach thay tren trang that).
    private final FaqRepository faqRepository;
    private final TestimonialRepository testimonialRepository;
    private final GalleryImageRepository galleryImageRepository;
    private final SafetyPillarRepository safetyPillarRepository;
    private final StatRepository statRepository;
    private final BlogPostRepository blogPostRepository;
    // Draft (B1): saveDraft/publishDraft doc-ghi truc tiep tenant_settings.
    private final TenantSettingRepository tenantSettingRepository;
    // publishDraft can 2 side-effect giong updateProfile: bust cache (revalidationService)
    // + fanout dich landingCopy key thay doi (eventPublisher).
    private final RevalidationService revalidationService;
    private final ApplicationEventPublisher eventPublisher;
    private final com.moovpark.moovparkbackend.services.PassTypePolicy passTypePolicy;
    private final TuitionPlanRepository tuitionPlanRepository;

    @Value("${app.tenant.base-domain:moovpark.com}")
    private String baseDomain;

    // ==========================================
    // PUBLIC API — resolve slug
    // ==========================================

    /**
     * WHY @Cacheable key = slug + lang?
     *   → 1 tenant có N bản dịch; mỗi cặp (slug, lang) là 1 response khác nhau.
     *     Caffeine LRU sẽ evict cặp ít dùng nếu cache đầy.
     * WHY unless = result == null:
     *   → resolveTenantRoot throw ResourceNotFoundException (không trả null) →
     *     branch unless thực ra không kích hoạt, nhưng để defensive nếu sau này
     *     đổi contract sang trả Optional/null.
     */
    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = CacheConfig.PUBLIC_TENANT, key = "#slug + ':' + (#lang ?: 'default')",
               unless = "#result == null")
    public PublicTenantResponse getTenantBySlug(String slug, String lang) {
        return buildPublicTenant(resolveTenantRoot(slug), lang);
    }

    /**
     * WHY KHÔNG @Cacheable (khác getTenantBySlug): entitlement hết hạn theo thời gian,
     * không có sự kiện nào để evict cache → cache ở đây sẽ giữ website "ACTIVE" sau khi
     * add-on đã hết hạn. Chi phí thấp (2 query theo PK/unique) và FE đã có ISR 60s.
     */
    @Override
    @Transactional(readOnly = true)
    public PublicTenantAvailability getPublicAvailability(String slug) {
        Partner partner = partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + slug));
        if (!TENANT_ROOT_TYPES.contains(partner.getType())) {
            throw new ResourceNotFoundException("Tenant not found: " + slug);
        }
        // CÙNG hàm với resolveTenantRoot (không phải "cùng điều kiện" viết lại) — nên
        // không thể lệch kiểu visitor thấy "đang hoạt động" mà endpoint dữ liệu trả 404.
        boolean active = publicWebsitePolicy.isPublicSiteOpen(partner);
        return new PublicTenantAvailability(
                active ? PublicTenantAvailability.ACTIVE : PublicTenantAvailability.SUSPENDED,
                partner.getName(),
                partner.getAvatarUrl());
    }

    /**
     * Builder thuan: nhan Partner da resolve, dung cho ca single endpoint lan aggregated.
     * WHY tach builder?
     *   → getPublicLanding goi 3 builder voi cung 1 Partner → tranh re-query findBySlug
     *     3 lan, va dam bao 3 builder thay nhau dung cung Hibernate Session cache.
     */
    private PublicTenantResponse buildPublicTenant(Partner partner, String lang) {
        return buildPublicTenant(partner, lang, false);
    }

    /**
     * @param preview true → overlay layoutConfigDraft/landingCopyDraft (B1) lên trên
     *   ket qua live. CHI goi tu getPublicLandingPreview() (da auth-gate o tang tren) —
     *   KHONG bao gio goi tu getTenantBySlug/getPublicLanding (2 method @Cacheable,
     *   preview=true di qua cung cache se ro draft cho khach cong khai).
     */
    private PublicTenantResponse buildPublicTenant(Partner partner, String lang, boolean preview) {
        // Resolve target lang ngay tu dau de toan bo translatable field cung dung 1 ref.
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = partner.getSourceLang();
        // Nap 1 lan cho ca theme + landing copy + template (truoc day qua Partner.tenantSetting —
        // OneToOne phia inverse, khong lazy duoc, ton them 1 query moi lan nap Partner).
        TenantSetting setting = tenantSettingOf(partner);
        // CENTER → sub-partners = chi nhánh nhượng quyền
        // COMPLEX → sub-partners = zones (Partner type=PARTNER, parent=COMPLEX)
        // Dùng chung query findByParentId → unified directory schema.
        // Sub-partners: localize introduction theo target lang. Source lang fallback ve
        // cua chinh sub-partner (uu tien) hoac parent. WHY: chuoi co the operate da quoc
        // gia → mỗi chi nhanh nhap content bang lang khac nhau.
        // Filter children TRUOC khi batch resolve counts/programs.
        // WHY filter sớm: tránh waste 1 row trong batch query cho child SUSPENDED/Trial
        // mà sẽ bị loại khỏi response.
        List<Partner> activeChildren = partnerRepository.findByParentId(partner.getId()).stream()
                .filter(child -> !child.isTrialPlan() && child.getStatus() != PartnerStatus.SUSPENDED)
                .toList();

        List<SubPartnerBrief> subPartners = buildSubPartnerBriefs(activeChildren, targetLang);

        String complexModel = resolveTemplateModel(partner, setting, preview);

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

        // WHY findVisibleByPartnerIds (thay vi findByPartnerIdInAndIsActiveTrue...)?
        //   → Loc luon event da qua endDate khoi public landing. Khach khong thay
        //     "su kien tuan truoc" gay nham lan. Admin khong can toggle isActive thu cong.
        java.time.LocalDateTime todayStart = java.time.LocalDateTime
                .now(java.time.ZoneOffset.UTC).plusHours(7)
                .toLocalDate().atStartOfDay();
        List<PublicEventBrief> events = eventRepository
                .findVisibleByPartnerIds(eventPartnerIds, todayStart)
                .stream()
                .map(e -> toPublicEventBrief(e, targetLang, sourceLang))
                .toList();

        // Signature programs cua tenant root — localize name/description theo target lang.
        // Loc isVisible: center co the an chuong trinh dang soan do khoi trang public.
        List<SignatureProgramBrief> signaturePrograms = programRepository.findByPartnerId(partner.getId()).stream()
                .filter(AcademicProgram::isVisible)
                .map(p -> toSignatureProgramBrief(p, targetLang, sourceLang))
                .toList();

        // Lấy danh sách vé (tickets) — localize marketingName/Features theo target lang.
        // P4.6 (§11.8) + chốt 2026-10-01: chỉ tổ hợp rao vé trên website. Trung tâm không rao vé
        //   nào — kể cả thẻ buổi học (cấu hình vận hành, đặt ở trang MoovPass) và cấu hình vé cổng
        //   cũ tạo trước khi chặn.
        List<TicketBrief> tickets = keyConfigRepository.findByPartnerIdAndEffectiveToIsNull(partner.getId()).stream()
                .filter(c -> passTypePolicy.sellsOnWebsite(partner, c.getPassType()))
                .map(c -> toTicketBrief(c, targetLang, sourceLang))
                .toList();

        List<PublicTeacherResponse> teachers = buildPublicTeachers(partner, targetLang);

        BrandingTheme theme = toBrandingTheme(setting, targetLang, sourceLang, preview);

        // Map config — chi populate cho COMPLEX. Null khi:
        //   - Partner khong phai COMPLEX (CENTER khong co section map trong template).
        //   - Partner COMPLEX chua upload, hoac mode=NONE (service tu tra null).
        TenantMapBrief mapBrief = partner.getType() == PartnerType.COMPLEX
                ? tenantMapService.getBriefByPartnerId(partner.getId(), targetLang)
                : null;

        // Localize introduction theo target lang. Fallback chain: i18n[lang] → i18n[source] → raw.
        String localizedIntro = LocalizationHelper.pick(
                partner.getIntroductionI18n(),
                partner.getIntroduction(),
                targetLang,
                sourceLang
        );

        // Landing copy override — localize tung key theo target lang.
        Map<String, String> landingCopy = buildLandingCopy(
                setting, targetLang, sourceLang, preview);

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
                mapBrief,
                landingCopy,
                tenantLanguageService.enabledLangsFor(partner.getId()),
                buildPublicTuitionPlans(partner)
        );
    }

    /**
     * Mục "Học phí" của website trung tâm (chốt 2026-10-01, V17): gói đang áp dụng mà trung tâm bật
     * "Hiện trên website", của trụ sở + mọi chi nhánh chưa bị đình chỉ. Một nguồn giá duy nhất với
     * học phí thật thu khi đăng ký. COMPLEX: rỗng — tổ hợp rao vé qua {@code tickets}.
     *
     * <p>WHY không dùng {@code activeChildren} ở trên: danh sách đó bỏ chi nhánh gói Trial (thẻ
     * directory), mà chi nhánh đầu tiên của trung tâm Trial (P4.7) vẫn có học phí thật.</p>
     */
    private List<PublicTuitionPlan> buildPublicTuitionPlans(Partner root) {
        if (root.getType() != PartnerType.CENTER) return List.of();
        Map<Integer, String> nodeNames = new java.util.LinkedHashMap<>();
        nodeNames.put(root.getId(), root.getName());
        partnerRepository.findByParentId(root.getId()).stream()
                .filter(child -> child.getStatus() != PartnerStatus.SUSPENDED)
                .forEach(child -> nodeNames.put(child.getId(), child.getName()));
        return tuitionPlanRepository
                .findByPartnerIdInAndEffectiveToIsNullAndShowOnWebsiteTrueOrderByCreatedAtAsc(nodeNames.keySet())
                .stream()
                .map(p -> new PublicTuitionPlan(
                        p.getId(), p.getName(), p.getPartnerId(), nodeNames.get(p.getPartnerId()),
                        p.getChargeType().name(), p.getSessions(), p.getPricePerSession(),
                        publicAmount(p), p.getCurrencyCode()))
                .toList();
    }

    private static java.math.BigDecimal publicAmount(TuitionPlan p) {
        if (p.getChargeType() == com.moovpark.moovparkbackend.models.enums.TuitionChargeType.ONE_TIME) {
            return p.getPrice();
        }
        return p.getSessions() != null && p.getPricePerSession() != null
                ? p.getPricePerSession().multiply(java.math.BigDecimal.valueOf(p.getSessions()))
                : null;
    }

    /**
     * Resolve landing copy override theo target lang.
     *
     * WHY pick tung key qua LocalizationHelper?
     *   → Moi key co i18n cache rieng (landingCopyI18n[key]). Fallback chain:
     *     i18n[targetLang] → i18n[sourceLang] → source raw (landingCopy[key]).
     *     Dong nhat voi cach introduction/slogan localize.
     */
    private Map<String, String> buildLandingCopy(TenantSetting ts, String targetLang, String sourceLang) {
        return buildLandingCopy(ts, targetLang, sourceLang, false);
    }

    /**
     * @param preview true → overlay landingCopyDraft (RAW, CHUA dich) len tren ket
     *   qua live da resolve theo targetLang. WHY overlay raw thay vi dich draft
     *   truoc?  publishDraft() moi trigger dich (tiet kiem Azure quota cho ban
     *   dang go do). Preview o lang khac source van hien dung NOI DUNG dang sua
     *   (chi chua muot 100% neu targetLang != sourceLang) — chap nhan duoc, uu
     *   tien "thay dung cai vua go" hon "cau chu muot o ngon ngu khac".
     */
    private Map<String, String> buildLandingCopy(TenantSetting ts, String targetLang, String sourceLang, boolean preview) {
        Map<String, String> live;
        if (ts == null || ts.getLandingCopy() == null || ts.getLandingCopy().isEmpty()) {
            live = Map.of();
        } else {
            Map<String, Map<String, String>> i18n = ts.getLandingCopyI18n();
            Map<String, String> out = new java.util.HashMap<>();
            for (Map.Entry<String, String> e : ts.getLandingCopy().entrySet()) {
                Map<String, String> perKey = i18n != null ? i18n.get(e.getKey()) : null;
                out.put(e.getKey(), LocalizationHelper.pick(perKey, e.getValue(), targetLang, sourceLang));
            }
            live = out;
        }

        if (!preview || ts == null || ts.getLandingCopyDraft() == null || ts.getLandingCopyDraft().isEmpty()) {
            return live;
        }
        Map<String, String> merged = new java.util.HashMap<>(live);
        for (Map.Entry<String, String> e : ts.getLandingCopyDraft().entrySet()) {
            if (e.getValue() == null || e.getValue().isBlank()) {
                merged.remove(e.getKey());
            } else {
                merged.put(e.getKey(), e.getValue());
            }
        }
        return merged;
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
        return toBrandingTheme(ts, targetLang, sourceLang, false);
    }

    /** @param preview true → dùng layoutConfigDraft thay vì layoutConfig khi draft có giá trị. */
    private BrandingTheme toBrandingTheme(TenantSetting ts, String targetLang, String sourceLang, boolean preview) {
        if (ts == null) {
            return new BrandingTheme(
                    null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    null, // layoutConfig
                    null, null, null, null, // topBar
                    null, // navConfig
                    null, // contentBlocks
                    null, // heroVariant
                    null, // pageConfigs
                    null  // legalPages
            );
        }
        // Slogan la translatable — pick theo target lang.
        String localizedSlogan = LocalizationHelper.pick(
                ts.getSloganI18n(), ts.getSlogan(), targetLang, sourceLang);
        // Top bar text/link label cung translatable — cung pattern voi slogan.
        String localizedTopBarText = LocalizationHelper.pick(
                ts.getTopBarTextI18n(), ts.getTopBarText(), targetLang, sourceLang);
        String localizedTopBarLinkLabel = LocalizationHelper.pick(
                ts.getTopBarLinkLabelI18n(), ts.getTopBarLinkLabel(), targetLang, sourceLang);
        // Nav config: moi item translatable rieng (label/desc) qua composite key
        // "<itemId>.label" — mirror content_blocks, khac slogan (1 field flat).
        // preview (Pha D4): uu tien draft giong layoutConfig — chua dich draft (chi
        // dich luc publishDraft), nen preview hien label RAW (sourceLang) cho item
        // moi/sua trong draft. Chap nhan duoc: preview la cong cu cho CHINH tenant do
        // xem, ho doc duoc source lang cua minh.
        List<com.moovpark.moovparkbackend.models.NavItem> navSource =
                (preview && ts.getNavConfigDraft() != null)
                        ? ts.getNavConfigDraft()
                        : ts.getNavConfig();
        List<com.moovpark.moovparkbackend.models.NavItem> localizedNavConfig =
                (preview && ts.getNavConfigDraft() != null)
                        ? navSource
                        : localizeNavConfig(navSource, ts.getNavConfigI18n(), targetLang, sourceLang);
        // Content blocks (Pha C1): cung nguyen tac preview-uu-tien-draft-RAW nhu navConfig.
        Map<String, com.moovpark.moovparkbackend.models.ContentBlock> blocksSource =
                (preview && ts.getContentBlocksDraft() != null) ? ts.getContentBlocksDraft() : ts.getContentBlocks();
        Map<String, com.moovpark.moovparkbackend.models.ContentBlock> localizedContentBlocks =
                (preview && ts.getContentBlocksDraft() != null)
                        ? blocksSource
                        : localizeContentBlocks(blocksSource, ts.getContentBlocksI18n(), targetLang, sourceLang);
        // Legal pages: KHONG co nhanh preview/draft — soan o tenant-content va ghi
        // LIVE ngay (xem comment cot legal_pages_i18n trong TenantSetting), nen ban
        // dang hien thi luon la ban that.
        Map<String, com.moovpark.moovparkbackend.models.LegalDoc> localizedLegalPages =
                localizeLegalPages(ts.getLegalPages(), ts.getLegalPagesI18n(), targetLang, sourceLang);
        TenantTemplateDraft templateDefaults = preview
                && ts.getTemplateDraft() != null
                && Boolean.TRUE.equals(ts.getTemplateDraft().applyDefaults())
                ? ts.getTemplateDraft()
                : null;
        return new BrandingTheme(
                localizedSlogan,
                templateDefaults != null ? templateDefaults.primaryColor() : ts.getPrimaryColor(),
                templateDefaults != null ? templateDefaults.secondaryColor() : ts.getSecondaryColor(),
                templateDefaults != null ? templateDefaults.accentColor() : ts.getAccentColor(),
                templateDefaults != null ? templateDefaults.paleColor() : ts.getPaleColor(),
                templateDefaults != null ? templateDefaults.headerColor() : ts.getHeaderColor(),
                templateDefaults != null ? templateDefaults.headerTextColor() : ts.getHeaderTextColor(),
                templateDefaults != null ? templateDefaults.headerTransparentOnHero() : ts.getHeaderTransparentOnHero(),
                templateDefaults != null ? templateDefaults.footerColor() : ts.getFooterColor(),
                templateDefaults != null ? templateDefaults.footerTextColor() : ts.getFooterTextColor(),
                templateDefaults != null ? templateDefaults.sectionColor() : ts.getSectionColor(),
                templateDefaults != null ? templateDefaults.sectionDarkColor() : ts.getSectionDarkColor(),
                templateDefaults != null ? templateDefaults.sectionAltColor() : ts.getSectionAltColor(),
                templateDefaults != null ? templateDefaults.bodyTextColor() : ts.getBodyTextColor(),
                templateDefaults != null ? templateDefaults.headingColor() : ts.getHeadingColor(),
                templateDefaults != null ? templateDefaults.linkColor() : ts.getLinkColor(),
                templateDefaults != null ? templateDefaults.mutedTextColor() : ts.getMutedTextColor(),
                templateDefaults != null ? templateDefaults.buttonColor() : ts.getButtonColor(),
                templateDefaults != null ? templateDefaults.buttonTextColor() : ts.getButtonTextColor(),
                templateDefaults != null ? templateDefaults.ctaButtonColor() : ts.getCtaButtonColor(),
                templateDefaults != null ? templateDefaults.ctaButtonTextColor() : ts.getCtaButtonTextColor(),
                templateDefaults != null ? templateDefaults.fontFamily() : ts.getFontFamily(),
                templateDefaults != null ? templateDefaults.headingFontFamily() : ts.getHeadingFontFamily(),
                templateDefaults != null ? templateDefaults.fontScale() : ts.getFontScale(),
                templateDefaults != null ? templateDefaults.borderRadius() : ts.getBorderRadius(),
                templateDefaults != null ? templateDefaults.logoSize() : ts.getLogoSize(),
                templateDefaults != null ? templateDefaults.heroOverlayColor() : ts.getHeroOverlayColor(),
                templateDefaults != null ? templateDefaults.heroOverlayOpacity() : ts.getHeroOverlayOpacity(),
                ts.getFacebookUrl(),
                ts.getInstagramUrl(),
                ts.getYoutubeUrl(),
                ts.getTiktokUrl(),
                ts.getZaloUrl(),
                ts.getLinkedinUrl(),
                ts.getCustomCss(),
                (preview && ts.getLayoutConfigDraft() != null) ? ts.getLayoutConfigDraft() : ts.getLayoutConfig(),
                localizedTopBarText,
                localizedTopBarLinkLabel,
                ts.getTopBarLinkUrl(),
                ts.getTopBarTone(),
                localizedNavConfig,
                localizedContentBlocks,
                ts.getHeroVariant(),
                (preview && ts.getPageConfigsDraft() != null) ? ts.getPageConfigsDraft() : ts.getPageConfigs(),
                localizedLegalPages
        );
    }

    /**
     * Ap i18n cho tung LegalDoc — khoa i18n LAM PHANG "<pageKey>.<compositeKey>" de
     * dung chung shape Map<fieldName, Map<lang,text>> voi contentBlocksI18n
     * (TranslationListener chi biet 1 shape duy nhat).
     */
    private Map<String, com.moovpark.moovparkbackend.models.LegalDoc> localizeLegalPages(
            Map<String, com.moovpark.moovparkbackend.models.LegalDoc> pages,
            Map<String, Map<String, String>> i18n,
            String targetLang, String sourceLang) {
        if (pages == null) return null;
        Map<String, com.moovpark.moovparkbackend.models.LegalDoc> out = new java.util.LinkedHashMap<>();
        for (var entry : pages.entrySet()) {
            com.moovpark.moovparkbackend.models.LegalDoc doc = entry.getValue() == null ? null : entry.getValue().copy();
            if (doc == null) { out.put(entry.getKey(), null); continue; }
            // Chup danh sach khoa TRUOC khi ghi: setText() co the doi chinh gia tri ma
            // translatableTexts() dua tren, duyet truc tiep se vua doc vua sua.
            for (String field : new java.util.ArrayList<>(doc.translatableTexts().keySet())) {
                Map<String, String> perKey = i18n != null ? i18n.get(entry.getKey() + "." + field) : null;
                doc.setText(field, LocalizationHelper.pick(perKey, doc.getText(field), targetLang, sourceLang));
            }
            out.put(entry.getKey(), doc);
        }
        return out;
    }

    /** Ap i18n cho tung ContentBlock theo id (composite key "<id>.label"/"<id>.desc"...). */
    private Map<String, com.moovpark.moovparkbackend.models.ContentBlock> localizeContentBlocks(
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> blocks,
            Map<String, Map<String, String>> i18n,
            String targetLang, String sourceLang) {
        if (blocks == null) return null;
        Map<String, com.moovpark.moovparkbackend.models.ContentBlock> out = new java.util.LinkedHashMap<>();
        for (var entry : blocks.entrySet()) {
            com.moovpark.moovparkbackend.models.ContentBlock b = entry.getValue().copy();
            for (var field : b.translatableTexts().keySet()) {
                String key = b.getId() + "." + field;
                Map<String, String> perKey = i18n != null ? i18n.get(key) : null;
                b.setText(field, LocalizationHelper.pick(perKey, b.getText(field), targetLang, sourceLang));
            }
            out.put(entry.getKey(), b);
        }
        return out;
    }

    /** Ap i18n cho tung NavItem theo id (composite key "<id>.label"/"<id>.desc") — de quy qua children. */
    private List<com.moovpark.moovparkbackend.models.NavItem> localizeNavConfig(
            List<com.moovpark.moovparkbackend.models.NavItem> items,
            Map<String, Map<String, String>> i18n,
            String targetLang, String sourceLang) {
        if (items == null) return null;
        return items.stream().map(item -> new com.moovpark.moovparkbackend.models.NavItem(
                item.id(),
                LocalizationHelper.pick(
                        i18n != null ? i18n.get(item.id() + ".label") : null, item.label(), targetLang, sourceLang),
                item.type(),
                item.target(),
                item.icon(),
                item.desc() == null ? null : LocalizationHelper.pick(
                        i18n != null ? i18n.get(item.id() + ".desc") : null, item.desc(), targetLang, sourceLang),
                item.newTab(),
                localizeNavConfig(item.children(), i18n, targetLang, sourceLang)
        )).toList();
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
                LocalizationHelper.pick(e.getTagI18n(), e.getTag(), targetLang, sourceLang),
                e.getStartDate() != null ? e.getStartDate().toString() : null,
                e.getEndDate() != null ? e.getEndDate().toString() : null,
                LocalizationHelper.pick(e.getLocationI18n(), e.getLocation(), targetLang, sourceLang),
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
        return buildAdminInfo(findPartner(partnerId));
    }

    /**
     * Builder thuan cho TenantAdminInfo — tach khoi getAdminInfo() de saveDraft/
     * publishDraft/discardDraft (B1) tai dung sau khi mutate TenantSetting, thay vi
     * lap lai 15 dong construct DTO o ca 4 noi.
     */
    private TenantAdminInfo buildAdminInfo(Partner partner) {
        boolean isTrial = partner.isTrialPlan();
        boolean isTenantRoot = TENANT_ROOT_TYPES.contains(partner.getType());

        // Chỉ CENTER/COMPLEX mới đếm con; PARTNER thường không có children logic.
        int subPartnerCount = isTenantRoot
                ? partnerRepository.findIdsByParentId(partner.getId()).size()
                : 0;

        TenantSetting ts = tenantSettingOf(partner);
        String complexModel = resolveTemplateModel(partner, ts);

        // WHY chỉ build subdomainUrl cho tenant root + không trial?
        // -> Partner/MoovPass không có subdomain riêng; Trial chưa trả tiền.
        String subdomainUrl = (isTenantRoot && partner.getSlug() != null && !isTrial)
                ? "https://" + partner.getSlug() + "." + baseDomain
                : null;

        // Admin xem source nguyen ban (khong dich) — sourceLang == targetLang ⇒ pick tra source.
        String adminLang = partner.getSourceLang() != null ? partner.getSourceLang() : LocalizationHelper.DEFAULT_LANG;
        BrandingTheme theme = toBrandingTheme(ts, adminLang, adminLang);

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
                // Resolve qua service (khong doc tho cot) → tenant chua cau hinh van nhan
                // danh sach dung, va form admin khong phai tu doan gia tri mac dinh.
                tenantLanguageService.enabledLangsFor(partner.getId()),
                partner.isRequireTranslationApproval(),
                partner.getCountry(),
                // Admin form sua o source lang → tra raw source map (khong localize).
                ts != null && ts.getLandingCopy() != null ? ts.getLandingCopy() : Map.of(),
                buildDraftInfo(ts)
        );
    }

    /** NULL = khong co draft dang cho xuat ban (draftUpdatedAt null). */
    private TenantDraftInfo buildDraftInfo(TenantSetting ts) {
        if (ts == null || ts.getDraftUpdatedAt() == null) return null;
        return new TenantDraftInfo(
                ts.getLayoutConfigDraft(),
                ts.getLandingCopyDraft() != null ? ts.getLandingCopyDraft() : Map.of(),
                ts.getNavConfigDraft(),
                ts.getContentBlocksDraft(),
                ts.getPageConfigsDraft(),
                ts.getTemplateDraft(),
                ts.getDraftUpdatedAt().toString()
        );
    }

    // ==========================================
    // DRAFT (B1) — sua khong dung len live, xem truoc roi moi xuat ban
    // ==========================================

    @Override
    @Transactional
    public TenantAdminInfo saveDraft(Integer partnerId, List<LayoutSection> layoutConfig, Map<String, String> landingCopy,
                                      List<com.moovpark.moovparkbackend.models.NavItem> navConfig,
                                      Map<String, com.moovpark.moovparkbackend.models.ContentBlock> contentBlocks,
                                      Map<String, List<LayoutSection>> pageConfigs,
                                      com.moovpark.moovparkbackend.models.TenantTemplateDraft template) {
        Partner partner = findPartner(partnerId);
        assertCanManageTenantPage(partnerId);

        TenantSetting setting = tenantSettingRepository.findByPartnerId(partnerId).orElseGet(() -> {
            TenantSetting fresh = new TenantSetting();
            fresh.setPartnerId(partnerId);
            return fresh;
        });

        // PATCH semantics — null = khong dung field draft do. navConfig KHONG validate
        // o day (chi validate luc publishDraft) — cho phep luu trang thai dang do dang
        // sua (vd item moi chua dat target) ma khong bi chan autosave giua chung.
        boolean touched = false;
        if (layoutConfig != null) {
            setting.setLayoutConfigDraft(layoutConfig);
            touched = true;
        }
        if (landingCopy != null) {
            setting.setLandingCopyDraft(landingCopy);
            touched = true;
        }
        if (navConfig != null) {
            setting.setNavConfigDraft(navConfig);
            touched = true;
        }
        if (contentBlocks != null) {
            setting.setContentBlocksDraft(contentBlocks);
            touched = true;
        }
        if (pageConfigs != null) {
            setting.setPageConfigsDraft(pageConfigs);
            touched = true;
        }
        if (template != null) {
            validateTemplateDraft(template);
            setting.setTemplateDraft(template);
            touched = true;
        }
        if (touched) {
            setting.setDraftUpdatedAt(java.time.LocalDateTime.now());
            tenantSettingRepository.save(setting);
        }

        return buildAdminInfo(partner);
    }

    @Override
    @Transactional
    public TenantAdminInfo publishDraft(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        assertCanManageTenantPage(partnerId);

        TenantSetting setting = tenantSettingRepository.findByPartnerId(partnerId).orElse(null);
        if (setting == null || setting.getDraftUpdatedAt() == null) {
            // Khong co draft nao dang cho — no-op, tra ve state hien tai (khong throw,
            // FE co the goi publish "cho chac" ma khong can biet truoc co draft hay khong).
            return buildAdminInfo(partner);
        }

        // Validate navConfig TRUOC KHI mutate bat ky field nao — throw giua chung se
        // rollback ca layoutConfig/landingCopy da publish (transaction chung), tranh
        // publish-mot-nua.
        if (setting.getNavConfigDraft() != null) {
            com.moovpark.moovparkbackend.utils.NavConfigValidator.validate(setting.getNavConfigDraft());
        }
        if (setting.getContentBlocksDraft() != null) {
            com.moovpark.moovparkbackend.utils.ContentBlockValidator.validate(setting.getContentBlocksDraft());
        }
        if (setting.getTemplateDraft() != null) {
            validateTemplateDraft(setting.getTemplateDraft());
        }

        Map<String, String> changedCopy = new java.util.HashMap<>();
        boolean publishedSomething = false;

        if (setting.getTemplateDraft() != null) {
            applyTemplateDraft(setting, setting.getTemplateDraft());
            setting.setTemplateDraft(null);
            publishedSomething = true;
        }

        if (setting.getLayoutConfigDraft() != null) {
            setting.setLayoutConfig(setting.getLayoutConfigDraft());
            setting.setLayoutConfigDraft(null);
            publishedSomething = true;
        }
        if (setting.getPageConfigsDraft() != null) {
            setting.setPageConfigs(setting.getPageConfigsDraft());
            setting.setPageConfigsDraft(null);
            publishedSomething = true;
        }
        if (setting.getLandingCopyDraft() != null) {
            if (!setting.getLandingCopyDraft().isEmpty()) {
                changedCopy.putAll(LandingCopyDiff.apply(setting, setting.getLandingCopyDraft()));
                publishedSomething = true;
            }
            setting.setLandingCopyDraft(null);
        }
        Map<String, String> changedNav = new java.util.HashMap<>();
        if (setting.getNavConfigDraft() != null) {
            changedNav.putAll(diffNavConfigLabels(setting.getNavConfig(), setting.getNavConfigDraft()));
            setting.setNavConfig(setting.getNavConfigDraft());
            setting.setNavConfigDraft(null);
            publishedSomething = true;
        }
        Map<String, String> changedBlocks = new java.util.HashMap<>();
        if (setting.getContentBlocksDraft() != null) {
            changedBlocks.putAll(diffContentBlockTexts(setting.getContentBlocks(), setting.getContentBlocksDraft()));
            setting.setContentBlocks(setting.getContentBlocksDraft());
            setting.setContentBlocksDraft(null);
            publishedSomething = true;
        }
        setting.setDraftUpdatedAt(null);
        tenantSettingRepository.save(setting);

        // Cùng 2 side-effect với updateProfile (PartnerServiceImpl) sau khi live thay đổi:
        // bust cache (Caffeine BE + Vercel webhook) + fanout dịch key landingCopy vừa đổi.
        if (publishedSomething && partner.getSlug() != null && !partner.getSlug().isBlank()) {
            revalidationService.invalidate(partner.getSlug());
        }
        if (!changedCopy.isEmpty()) {
            for (Map.Entry<String, String> e : changedCopy.entrySet()) {
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_landing_copy", setting.getId(), e.getKey(),
                        e.getValue(), partner.getSourceLang(), partner.getId()));
            }
        }
        if (!changedNav.isEmpty()) {
            for (Map.Entry<String, String> e : changedNav.entrySet()) {
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_nav_config", setting.getId(), e.getKey(),
                        e.getValue(), partner.getSourceLang(), partner.getId()));
            }
        }
        if (!changedBlocks.isEmpty()) {
            for (Map.Entry<String, String> e : changedBlocks.entrySet()) {
                eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                        "tenant_content_blocks", setting.getId(), e.getKey(),
                        e.getValue(), partner.getSourceLang(), partner.getId()));
            }
        }

        return buildAdminInfo(partner);
    }

    /** Apply the template draft atomically inside publishDraft's transaction. */
    private void applyTemplateDraft(TenantSetting setting, TenantTemplateDraft draft) {
        setting.setTemplateKey(draft.templateKey().toUpperCase());
        if (!Boolean.TRUE.equals(draft.applyDefaults())) return;

        setting.setPrimaryColor(draft.primaryColor());
        setting.setSecondaryColor(draft.secondaryColor());
        setting.setAccentColor(draft.accentColor());
        setting.setPaleColor(draft.paleColor());
        setting.setHeaderColor(draft.headerColor());
        setting.setHeaderTextColor(draft.headerTextColor());
        setting.setHeaderTransparentOnHero(draft.headerTransparentOnHero());
        setting.setFooterColor(draft.footerColor());
        setting.setFooterTextColor(draft.footerTextColor());
        setting.setSectionColor(draft.sectionColor());
        setting.setSectionDarkColor(draft.sectionDarkColor());
        setting.setSectionAltColor(draft.sectionAltColor());
        setting.setBodyTextColor(draft.bodyTextColor());
        setting.setHeadingColor(draft.headingColor());
        setting.setLinkColor(draft.linkColor());
        setting.setMutedTextColor(draft.mutedTextColor());
        setting.setButtonColor(draft.buttonColor());
        setting.setButtonTextColor(draft.buttonTextColor());
        setting.setCtaButtonColor(draft.ctaButtonColor());
        setting.setCtaButtonTextColor(draft.ctaButtonTextColor());
        setting.setFontFamily(draft.fontFamily());
        setting.setHeadingFontFamily(draft.headingFontFamily());
        setting.setFontScale(draft.fontScale());
        setting.setBorderRadius(draft.borderRadius());
        setting.setLogoSize(draft.logoSize());
        setting.setHeroOverlayColor(draft.heroOverlayColor());
        setting.setHeroOverlayOpacity(draft.heroOverlayOpacity());
        // Navigation belongs to the tenant's content model, not its visual skin.
        // Applying a template palette must never erase or replace the live menu.
    }

    private void validateTemplateDraft(TenantTemplateDraft draft) {
        if (!com.moovpark.moovparkbackend.utils.TenantTemplateKeys.isValid(draft.templateKey())) {
            throw new BusinessException("Template khong hop le: " + draft.templateKey());
        }
        if (Boolean.TRUE.equals(draft.applyDefaults()) && java.util.stream.Stream.of(
                draft.primaryColor(), draft.secondaryColor(), draft.accentColor(), draft.paleColor(),
                draft.headerColor(), draft.headerTextColor(), draft.headerTransparentOnHero(),
                draft.footerColor(), draft.footerTextColor(), draft.sectionColor(), draft.sectionDarkColor(),
                draft.sectionAltColor(), draft.bodyTextColor(), draft.headingColor(), draft.linkColor(),
                draft.mutedTextColor(), draft.buttonColor(), draft.buttonTextColor(), draft.ctaButtonColor(),
                draft.ctaButtonTextColor(), draft.fontFamily(), draft.headingFontFamily(), draft.fontScale(),
                draft.borderRadius(), draft.logoSize(), draft.heroOverlayColor(), draft.heroOverlayOpacity()
        ).anyMatch(Objects::isNull)) {
            throw new BusinessException("Bang mau mac dinh cua template khong day du.");
        }
    }

    // ==========================================
    // LEGAL PAGES — ghi LIVE ngay (khong qua draft)
    // ==========================================

    /**
     * WHY khong di qua draft nhu contentBlocks/navConfig/layoutConfig:
     *   Man soan legal nam o trang "Noi dung website" (tenant-content) — noi KHONG co
     *   {@code <DraftStatusBar>} (chi trang "Giao dien website" moi co). Ma
     *   {@link #publishDraft} xuat ban MOI field draft cung luc, nen neu legal cung
     *   di qua draft thi hoac tenant luu xong khong thay gi doi (nut Xuat ban nam o
     *   man khac), hoac them nut publish o day va bam vao se xuat ban luon layout/nav
     *   dang sua do ben tenant-page. Ghi live ngay = dung ky vong cua man hinh do va
     *   giong moi tab khac trong tenant-content (blog/faq/about/franchise).
     */
    @Override
    @Transactional
    public TenantAdminInfo updateLegalPages(
            Integer partnerId, Map<String, com.moovpark.moovparkbackend.models.LegalDoc> legalPages) {
        Partner partner = findPartner(partnerId);
        assertCanManageTenantPage(partnerId);
        com.moovpark.moovparkbackend.utils.LegalPageValidator.validate(legalPages);

        TenantSetting setting = tenantSettingRepository.findByPartnerId(partnerId).orElseGet(() -> {
            TenantSetting fresh = new TenantSetting();
            fresh.setPartnerId(partnerId);
            return fresh;
        });

        // Diff TRUOC khi ghi de — sau khi set thi ban cu khong con de so.
        Map<String, String> changed = diffLegalPageTexts(setting.getLegalPages(), legalPages);
        setting.setLegalPages(legalPages);
        tenantSettingRepository.save(setting);

        // Cung 2 side-effect voi publishDraft: bust cache (Caffeine BE + Vercel webhook)
        // + fanout dich rieng tung key THAY DOI (tiet kiem Azure quota).
        if (partner.getSlug() != null && !partner.getSlug().isBlank()) {
            revalidationService.invalidate(partner.getSlug());
        }
        for (Map.Entry<String, String> e : changed.entrySet()) {
            eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                    "tenant_legal_pages", setting.getId(), e.getKey(),
                    e.getValue(), partner.getSourceLang(), partner.getId()));
        }

        return buildAdminInfo(partner);
    }

    /** Ban RAW theo source lang (chua localize) — admin sua o chinh ngon ngu goc cua tenant. */
    @Override
    @Transactional(readOnly = true)
    public Map<String, com.moovpark.moovparkbackend.models.LegalDoc> getLegalPages(Integer partnerId) {
        assertCanManageTenantPage(partnerId);
        return tenantSettingRepository.findByPartnerId(partnerId)
                .map(TenantSetting::getLegalPages)
                .orElse(null);
    }

    /**
     * So sanh legalPages CU vs MOI — tra ve Map&lt;"<pageKey>.<compositeKey>", textMoi&gt;
     * cho MOI field THAY DOI. Mirror diffContentBlockTexts — chi dich khi thay doi,
     * tiet kiem Azure quota.
     */
    private Map<String, String> diffLegalPageTexts(
            Map<String, com.moovpark.moovparkbackend.models.LegalDoc> oldPages,
            Map<String, com.moovpark.moovparkbackend.models.LegalDoc> newPages) {
        Map<String, String> changed = new java.util.HashMap<>();
        if (newPages == null) return changed;
        for (var entry : newPages.entrySet()) {
            com.moovpark.moovparkbackend.models.LegalDoc doc = entry.getValue();
            if (doc == null) continue;
            com.moovpark.moovparkbackend.models.LegalDoc prev = oldPages != null ? oldPages.get(entry.getKey()) : null;
            Map<String, String> prevTexts = prev != null ? prev.translatableTexts() : Map.of();
            for (Map.Entry<String, String> field : doc.translatableTexts().entrySet()) {
                if (!field.getValue().equals(prevTexts.get(field.getKey()))) {
                    changed.put(entry.getKey() + "." + field.getKey(), field.getValue());
                }
            }
        }
        return changed;
    }

    /**
     * So sanh contentBlocks CU (live truoc publish) vs MOI (draft sap publish) —
     * tra ve Map<"<id>.<field>", textMoi> cho MOI field THAY DOI. Mirror
     * diffNavConfigLabels — chi publish khi thay doi, tiet kiem Azure quota.
     */
    private Map<String, String> diffContentBlockTexts(
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> oldBlocks,
            Map<String, com.moovpark.moovparkbackend.models.ContentBlock> newBlocks) {
        Map<String, String> changed = new java.util.HashMap<>();
        if (newBlocks == null) return changed;
        for (com.moovpark.moovparkbackend.models.ContentBlock b : newBlocks.values()) {
            com.moovpark.moovparkbackend.models.ContentBlock prev = oldBlocks != null ? oldBlocks.get(b.getId()) : null;
            for (Map.Entry<String, String> field : b.translatableTexts().entrySet()) {
                String prevVal = prev != null ? prev.getText(field.getKey()) : null;
                if (!field.getValue().equals(prevVal)) {
                    changed.put(b.getId() + "." + field.getKey(), field.getValue());
                }
            }
        }
        return changed;
    }

    /**
     * So sanh navConfig CU (live truoc publish) vs MOI (draft sap publish) — de quy
     * qua children — tra ve Map<"<id>.label"|"<id>.desc", textMoi> cho MOI item co
     * label/desc thay doi. Mirror LandingCopyDiff nhung khong the tai dung thang vi
     * shape khac han (list long nhau, khong phai flat map).
     *
     * WHY chi publish khi THAY DOI (khong publish toan bo moi lan)?
     *   → Tiet kiem Azure quota — item khong sua van giu nguyen i18n cache cu, dung
     *     y het nguyen tac LandingCopyDiff.
     */
    private Map<String, String> diffNavConfigLabels(
            List<com.moovpark.moovparkbackend.models.NavItem> oldItems,
            List<com.moovpark.moovparkbackend.models.NavItem> newItems) {
        Map<String, String> changed = new java.util.HashMap<>();
        Map<String, com.moovpark.moovparkbackend.models.NavItem> oldById = flattenNavItems(oldItems);
        for (com.moovpark.moovparkbackend.models.NavItem item : flattenNavItems(newItems).values()) {
            com.moovpark.moovparkbackend.models.NavItem prev = oldById.get(item.id());
            if (item.label() != null && !item.label().isBlank()
                    && (prev == null || !item.label().equals(prev.label()))) {
                changed.put(item.id() + ".label", item.label());
            }
            if (item.desc() != null && !item.desc().isBlank()
                    && (prev == null || !item.desc().equals(prev.desc()))) {
                changed.put(item.id() + ".desc", item.desc());
            }
        }
        return changed;
    }

    private Map<String, com.moovpark.moovparkbackend.models.NavItem> flattenNavItems(
            List<com.moovpark.moovparkbackend.models.NavItem> items) {
        Map<String, com.moovpark.moovparkbackend.models.NavItem> out = new java.util.HashMap<>();
        if (items == null) return out;
        for (com.moovpark.moovparkbackend.models.NavItem item : items) {
            out.put(item.id(), item);
            if (item.children() != null) {
                for (com.moovpark.moovparkbackend.models.NavItem child : item.children()) {
                    out.put(child.id(), child);
                }
            }
        }
        return out;
    }

    @Override
    @Transactional
    public TenantAdminInfo discardDraft(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        assertCanManageTenantPage(partnerId);

        tenantSettingRepository.findByPartnerId(partnerId).ifPresent(setting -> {
            setting.setLayoutConfigDraft(null);
            setting.setLandingCopyDraft(null);
            setting.setNavConfigDraft(null);
            setting.setContentBlocksDraft(null);
            setting.setPageConfigsDraft(null);
            setting.setTemplateDraft(null);
            setting.setDraftUpdatedAt(null);
            tenantSettingRepository.save(setting);
        });

        return buildAdminInfo(partner);
    }

    @Override
    @Transactional(readOnly = true)
    public PublicLandingResponse getPublicLandingPreview(Integer requesterPartnerId, String slug, String lang) {
        Partner partner = resolveTenantRoot(slug);
        // Chi chinh tenant do moi xem duoc draft cua minh — KHONG hierarchy/staff o
        // ban dau (xem TENANT_TEMPLATE_BUILDER_PLAN B1). Sai slug (vd admin dang xem
        // preview cua tenant khac do gui nham link) → 403, khong ro draft nguoi khac.
        if (requesterPartnerId == null || !partner.getId().equals(requesterPartnerId)) {
            throw new BusinessException("You do not have permission to preview another tenant's page.");
        }
        return new PublicLandingResponse(
                buildPublicTenant(partner, lang, true),
                buildPublicCourses(partner, lang),
                buildPublicTeachers(partner, lang)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Integer> getContentCounts(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        Map<String, Integer> counts = new java.util.HashMap<>();

        // Teachers — CUNG filter voi buildPublicTeachers (isActive + isShowOnWeb),
        // khong phai tong so GV trong pool (co the co GV an khoi web).
        counts.put("teachers", (int) teacherRepository.findByRootTenantId(partner.getId()).stream()
                .filter(t -> t.isActive() && t.isShowOnWeb())
                .count());

        // Programs (signature) — PHAI cung filter voi buildPublicTenant.signaturePrograms,
        // ke ca isVisible. Dem ca chuong trinh dang an se hien "8 chuong trinh" trong khi
        // trang chi liet ke 5 — con so tu to cao la sai.
        counts.put("programs", (int) programRepository.findByPartnerId(partner.getId()).stream()
                .filter(AcademicProgram::isVisible)
                .count());

        // Tickets — cung query voi buildPublicTenant.tickets (effectiveTo null = dang ban).
        counts.put("tickets", keyConfigRepository.findByPartnerIdAndEffectiveToIsNull(partner.getId()).size());

        // Events — cung scope (root + sub-partners) + cung filter con-hieu-luc voi buildPublicTenant.
        List<Integer> eventPartnerIds = new ArrayList<>();
        eventPartnerIds.add(partner.getId());
        eventPartnerIds.addAll(partnerRepository.findIdsByParentId(partner.getId()));
        java.time.LocalDateTime todayStart = java.time.LocalDateTime
                .now(java.time.ZoneOffset.UTC).plusHours(7)
                .toLocalDate().atStartOfDay();
        counts.put("events", eventRepository.findVisibleByPartnerIds(eventPartnerIds, todayStart).size());

        // Faq/Testimonials/Gallery/Safety/Stats — isActive=true, dung cung method
        // Faq/Testimonial/GalleryImage/SafetyPillar/StatServiceImpl da dung cho public.
        counts.put("faq", faqRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partner.getId(), true).size());
        counts.put("testimonials", testimonialRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partner.getId(), true).size());
        counts.put("gallery", galleryImageRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partner.getId(), true).size());
        counts.put("safety", safetyPillarRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partner.getId(), true).size());
        counts.put("stats", statRepository.findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partner.getId(), true).size());

        // Blog — isPublished=true, cung filter voi trang public /blog.
        counts.put("blog", blogPostRepository
                .findByPartnerIdAndIsPublishedOrderByDisplayOrderAscPublishedAtDesc(partner.getId(), true)
                .size());

        return counts;
    }

    /** Ownership-only guard for tenant-scoped settings available on every plan. */
    @Override
    @Transactional(readOnly = true)
    public void assertCanManageTenant(Integer partnerId) {
        findPartner(partnerId);
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new BusinessException("Authentication is required to manage tenant content.");
        }
        Integer callerPartnerId = partnerRepository.findByUserId(user.getId())
                .map(Partner::getId)
                .orElseGet(() -> staffRepository.findByUserId(user.getId())
                        .map(Staff::getPartnerId)
                        .orElse(null));
        if (!partnerId.equals(callerPartnerId)) {
            throw new BusinessException("Khong co quyen quan ly noi dung cua tenant khac.");
        }
    }

    /**
     * Guard COMPLEX-only cho mọi thao tác trang public (subdomain + content).
     * Dùng bởi Faq/Testimonial/Gallery service + nội bộ ensureSlug/assignSlug.
     */
    @Override
    @Transactional(readOnly = true)
    public void assertCanManageTenantPage(Integer partnerId) {
        Partner partner = findPartner(partnerId);
        if (!canHaveTenantPage(partner)) {
            throw new BusinessException(
                    "The public website requires the Website + Custom Domain add-on. "
                    + "Open Subscription to activate or renew it.");
        }

        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new BusinessException("Authentication is required to manage tenant content.");
        }
        Integer callerPartnerId = partnerRepository.findByUserId(user.getId())
                .map(Partner::getId)
                .orElseGet(() -> staffRepository.findByUserId(user.getId())
                        .map(Staff::getPartnerId)
                        .orElse(null));
        if (!partnerId.equals(callerPartnerId)) {
            throw new BusinessException("Khong co quyen quan ly noi dung cua tenant khac.");
        }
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

        if (!canHaveTenantPage(partner)) {
            throw new BusinessException(
                    "A subdomain requires the Website + Custom Domain add-on. "
                    + "Open Subscription to activate or renew it.");
        }

        if (partner.isTrialPlan()) {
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

        if (!canHaveTenantPage(partner)) {
            throw new BusinessException(
                    "A subdomain requires the Website + Custom Domain add-on. "
                    + "Open Subscription to activate or renew it.");
        }
        if (partner.isTrialPlan()) {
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
    @Cacheable(value = CacheConfig.PUBLIC_COURSES, key = "#slug + ':' + (#lang ?: 'default')",
               unless = "#result == null")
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

        // COMPLEX (zones) va CENTER (chi nhanh nhuong quyen) đều gộp program của con
        //   → landing hien ca khoa cua chi nhanh; FE loc theo partnerId.
        if (partner.getType() == PartnerType.COMPLEX || partner.getType() == PartnerType.CENTER) {
            partnerIds.addAll(partnerRepository.findIdsByParentId(partner.getId()));
        }

        // Loc isVisible o CA BA cap. WHY khong chi loc o cap chuong trinh? An mot chuong
        // trinh khong dong nghia voi an tung khoa trong do, va nguoc lai — center phai an
        // duoc rieng mot khoa hoac rieng mot bai hoc ma van giu phan con lai tren web.
        List<AcademicProgram> programs = programRepository.findByPartnerIdIn(partnerIds).stream()
                .filter(AcademicProgram::isVisible)
                .toList();
        if (programs.isEmpty()) return Collections.emptyList();

        List<Course> allCourses = courseRepository.findByPartnerIdIn(partnerIds).stream()
                .filter(Course::isVisible)
                .toList();
        List<CourseData> allCourseData = courseDataRepository.findByPartnerIdInAndIsActiveTrue(partnerIds);

        Map<Integer, CourseData> courseDataMap = allCourseData.stream()
                .collect(Collectors.toMap(CourseData::getCourseId, cd -> cd, (a, b) -> a));

        // Batch lesson theo courseId (tranh N+1). Group id+title theo course.
        List<Integer> courseIds = allCourses.stream().map(Course::getId).toList();
        Map<Integer, List<PublicLessonBrief>> lessonsByCourse = courseIds.isEmpty()
                ? Collections.emptyMap()
                : lessonRepository.findByCourseIdIn(courseIds).stream()
                        .filter(Lesson::isVisible)
                        .collect(Collectors.groupingBy(
                                Lesson::getCourseId,
                                Collectors.mapping(
                                        l -> new PublicLessonBrief(l.getId(),
                                                LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), targetLang, sourceLang)),
                                        Collectors.toList())));

        return programs.stream()
                .map(program -> {
                    List<PublicCourseResponse> courses = allCourses.stream()
                            .filter(c -> c.getProgramId() == program.getId())
                            .map(course -> {
                                CourseData cd = courseDataMap.get(course.getId());
                                return new PublicCourseResponse(
                                        course.getId(),
                                        LocalizationHelper.pick(course.getTitleI18n(), course.getTitle(), targetLang, sourceLang),
                                        LocalizationHelper.pick(course.getLevelI18n(), course.getLevel(), targetLang, sourceLang),
                                        course.getTotalLessons(),
                                        cd != null ? cd.getImageUrl() : null,
                                        cd != null ? cd.getGallery() : null,
                                        cd != null ? LocalizationHelper.pick(
                                                cd.getIntroductionI18n(), cd.getIntroduction(), targetLang, sourceLang) : null,
                                        cd != null ? com.moovpark.moovparkbackend.utils.CourseExtraFieldsI18n.localize(
                                                cd.getExtraFields(), cd.getExtraFieldsI18n(), targetLang, sourceLang) : null,
                                        lessonsByCourse.getOrDefault(course.getId(), List.of())
                                );
                            })
                            .toList();
                    return new PublicProgramResponse(
                            program.getId(),
                            LocalizationHelper.pick(program.getNameI18n(), program.getName(), targetLang, sourceLang),
                            LocalizationHelper.pick(program.getDescriptionI18n(), program.getDescription(), targetLang, sourceLang),
                            program.getImageUrl(),
                            courses,
                            program.getPartnerId()
                    );
                })
                .filter(p -> !p.courses().isEmpty())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = CacheConfig.PUBLIC_TEACHERS, key = "#slug + ':' + (#lang ?: 'default')",
               unless = "#result == null")
    public List<PublicTeacherResponse> getPublicTeachers(String slug, String lang) {
        return buildPublicTeachers(resolveTenantRoot(slug), lang);
    }

    /**
     * Aggregated endpoint — gop tenant + programs + teachers vao 1 transaction read-only.
     * WHY @Transactional(readOnly=true) bao trum?
     *   → 1 connection acquisition, 1 Hibernate Session, share entity cache giua 3 builder.
     *     resolveTenantRoot chi chay 1 lan thay vi 3 → tiet kiem 2 query findBySlug.
     */
    /**
     * WHY cache cả landing aggregate (du đã cache 3 phần con)?
     *   → Khi cache hit landing, skip luôn resolveTenantRoot + 3 lần serialize/merge.
     *     Hot-path public homepage có thể ~10K req/min → mỗi µs đếm.
     *     Trade-off: tốn thêm RAM (response landing ~30KB × 1000 entries = 30MB)
     *     nhưng đáng vì giảm CPU cho LocalizationHelper.pick (chạy trên hầu hết field).
     */
    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = CacheConfig.PUBLIC_LANDING, key = "#slug + ':' + (#lang ?: 'default')",
               unless = "#result == null")
    public PublicLandingResponse getPublicLanding(String slug, String lang) {
        Partner partner = resolveTenantRoot(slug);
        return new PublicLandingResponse(
                buildPublicTenant(partner, lang),
                buildPublicCourses(partner, lang),
                buildPublicTeachers(partner, lang)
        );
    }

    private List<PublicTeacherResponse> buildPublicTeachers(Partner partner, String lang) {
        // WHY don gian sau V20260514?
        //   -> Cu phai aggregate teacher tu CENTER + tat ca PARTNER con vi teacher.partnerId
        //      tro vao leaf. Gio teacher.rootTenantId LUON la root -> 1 query la xong.
        //   -> COMPLEX root + CENTER root behavior dong nhat — teacher pool nam o root.
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = partner.getSourceLang();
        return teacherRepository.findByRootTenantId(partner.getId()).stream()
                .filter(t -> t.isActive() && t.isShowOnWeb())
                .map(t -> new PublicTeacherResponse(
                        t.getId(),
                        t.getFullName(),
                        t.getAvatar(),
                        LocalizationHelper.pick(t.getDegreeI18n(), t.getDegree(), targetLang, sourceLang),
                        LocalizationHelper.pick(t.getAreaOfExpertiseI18n(), t.getAreaOfExpertise(), targetLang, sourceLang),
                        LocalizationHelper.pick(t.getYearsOfExperienceI18n(), t.getYearsOfExperience(), targetLang, sourceLang),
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
     *
     * WHY thêm canHaveTenantPage() ở đây (không chỉ dựa vào "có slug thì có trang")?
     * -> Slug KHÔNG bị thu hồi khi add-on Website hết hạn (khoá vĩnh viễn sau
     *    assignSlug), nên "có slug" không còn nghĩa là "đang được hiển thị". Gate
     *    trực tiếp theo entitlement hiện tại. Visitor không thấy 404 trần: FE hỏi
     *    {@link #getPublicAvailability} trước và hiện trang "tạm ngưng".
     */
    /**
     * Luật "trang public còn mở" nằm trọn ở {@link PublicWebsitePolicy#requireOpenPublicSite}
     * — không còn bản sao ở đây. Trước đó chỉ TenantService biết luật này, nên vé cổng /
     * form tư vấn / đăng ký sự kiện vẫn chạy sau khi add-on Website hết hạn.
     */
    private Partner resolveTenantRoot(String slug) {
        return publicWebsitePolicy.requireOpenPublicSite(slug);
    }

    /**
     * Được cấu hình + hiển thị trang public: COMPLEX, hoặc CENTER đang có add-on
     * Website (gói Hyper License gồm sẵn). Luật nằm ở {@link PublicWebsitePolicy}.
     */
    private boolean canHaveTenantPage(Partner partner) {
        return publicWebsitePolicy.isActive(partner);
    }

    /**
     * Model template trang public (chuỗi FE dùng chọn Directory component).
     *   1. Tenant đã TỰ CHỌN (TenantSetting.templateKey) → ưu tiên tuyệt đối. Cho phép
     *      CENTER chọn STANDARD/FLAGSHIP/RESORT và COMPLEX chọn "CENTER" — templateKey
     *      tách hẳn khỏi partner.type/complexModel kể từ đây (xem TenantTemplateKeys).
     *   2. NULL (chưa từng chọn) → fallback logic cũ, GIỮ NGUYÊN để không đổi hành vi
     *      render của tenant hiện tại:
     *      - CENTER → "CENTER" (CenterDirectory, palette Academic Modern). ComplexModel
     *        enum KHÔNG có CENTER → tổng hợp chuỗi tại đây; page.tsx default 'STANDARD'
     *        nếu null nên BẮT BUỘC trả "CENTER" cho type CENTER.
     *      - COMPLEX → STANDARD/FLAGSHIP/RESORT theo complexModel; null nếu chưa set.
     */
    private String resolveTemplateModel(Partner partner, TenantSetting setting) {
        String chosen = setting != null ? setting.getTemplateKey() : null;
        if (com.moovpark.moovparkbackend.utils.TenantTemplateKeys.isValid(chosen)) {
            return chosen.toUpperCase();
        }

        if (partner.getType() == PartnerType.CENTER) {
            return "CENTER";
        }
        return partner.getType() == PartnerType.COMPLEX && partner.getComplexModel() != null
                ? partner.getComplexModel().name()
                : null;
    }

    /** Preview uses the staged template while every public/live response stays unchanged. */
    private String resolveTemplateModel(Partner partner, TenantSetting setting, boolean preview) {
        String staged = preview && setting != null && setting.getTemplateDraft() != null
                ? setting.getTemplateDraft().templateKey()
                : null;
        if (com.moovpark.moovparkbackend.utils.TenantTemplateKeys.isValid(staged)) {
            return staged.toUpperCase();
        }
        return resolveTemplateModel(partner, setting);
    }

    /** Branding của partner; null nếu partner chưa từng lưu cài đặt (chưa có dòng tenant_settings). */
    private TenantSetting tenantSettingOf(Partner partner) {
        return tenantSettingRepository.findByPartnerId(partner.getId()).orElse(null);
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

    /**
     * Batch builder cho list sub-partners — replace cho loop N+1 cu.
     *
     * WHY batch?
     *   → Truoc: moi child goi 3 query (courses, teachers, programs) → 10 zones = 30 query.
     *   → Sau:  3 batch query duy nhat — 30 → 3, regardless of children count.
     *
     * WHY in-memory join (groupingBy) thay vi 1 SQL JOIN to?
     *   → Ban kinh data nho (count + program rows) → fetch flat roi groupingBy o JVM
     *     don gian hon, khong yeu cau custom DTO projection. JPQL GROUP BY chay 1 lan,
     *     in-memory groupingBy chay sub-millisecond.
     *
     * WHY giu sourceLang per-child?
     *   → Chuoi franchise da quoc gia: branch o SG nhap EN, branch o VN nhap VI.
     *     Pick localized field phai dung sourceLang cua chinh child, khong phai parent.
     */
    private List<SubPartnerBrief> buildSubPartnerBriefs(List<Partner> children, String targetLang) {
        if (children.isEmpty()) return List.of();

        List<Integer> childIds = children.stream().map(Partner::getId).toList();

        // Batch 1: course count per partnerId.
        Map<Integer, Long> courseCounts = courseRepository.countGroupedByPartnerIdIn(childIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        // Batch 2: active teacher count per partnerId.
        Map<Integer, Long> teacherCounts = teacherRepository.countActiveGroupedByRootTenantIdIn(childIds).stream()
                .collect(Collectors.toMap(
                        row -> (Integer) row[0],
                        row -> (Long) row[1]));

        // Batch 3: programs per partnerId — load flat, group in-memory.
        Map<Integer, List<AcademicProgram>> programsByPartner =
                programRepository.findByPartnerIdIn(childIds).stream()
                        .collect(Collectors.groupingBy(AcademicProgram::getPartnerId));

        return children.stream()
                .map(child -> {
                    String childSourceLang = child.getSourceLang();
                    List<SignatureProgramBrief> programBriefs =
                            programsByPartner.getOrDefault(child.getId(), List.of()).stream()
                                    .filter(AcademicProgram::isVisible)
                                    .map(p -> toSignatureProgramBrief(p, targetLang, childSourceLang))
                                    .toList();
                    return new SubPartnerBrief(
                            child.getId(), child.getSlug(), child.getName(),
                            LocalizationHelper.pick(child.getIntroductionI18n(), child.getIntroduction(),
                                    targetLang, childSourceLang),
                            child.getAvatarUrl(), child.getCoverUrl(),
                            child.getAddress(), child.getPhone(), child.getEmail(),
                            courseCounts.getOrDefault(child.getId(), 0L).intValue(),
                            teacherCounts.getOrDefault(child.getId(), 0L).intValue(),
                            programBriefs,
                            child.getLatitude(), child.getLongitude(),
                            child.getProvince(), child.getDistrict(), child.getMapAddress()
                    );
                })
                .toList();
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
