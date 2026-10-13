package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.dto.response.AiContextSlice;
import com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.KeyConfigSummary;
import com.moovpark.moovparkbackend.dto.response.ReviewResponses.ReviewItem;
import com.moovpark.moovparkbackend.dto.response.ReviewResponses.ReviewList;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicCourseResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicLandingResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicProgramResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicTeacherResponse;
import com.moovpark.moovparkbackend.dto.response.KidsmoovResponses.PublicScheduleDto;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.Event;
import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.TestimonialRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.AiSuggestedQuestionService;
import com.moovpark.moovparkbackend.services.ClassService;
import com.moovpark.moovparkbackend.services.EventService;
import com.moovpark.moovparkbackend.services.FaqService;
import com.moovpark.moovparkbackend.services.KeyConfigService;
import com.moovpark.moovparkbackend.services.ReviewService;
import com.moovpark.moovparkbackend.services.ScheduleService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.services.quota.AiCreditEntitlementResolver;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import com.moovpark.moovparkbackend.utils.TimeZoneResolver;
import com.moovpark.moovparkbackend.models.enums.CustomDomainStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * AiContextServiceImpl — assemble gói kiến thức public theo partnerId.
 *
 * WHY tái dùng {@link TenantService#getPublicLanding} thay vì query mới?
 *   → getPublicLanding đã gom + localize tenant/programs/teachers trong 1 read-only
 *     transaction (đã tối ưu N+1, đã kiểm thử). Ta chỉ map slim + thêm FAQ. DRY,
 *     không nhân đôi logic localize/ẩn field.
 *
 * WHY yêu cầu partner có slug?
 *   → Không có slug = chưa có trang public → không có gì cho AI trả lời. Chatbot
 *     chỉ hiển thị trên trang tenant (đã có slug) nên điều kiện này luôn thoả khi
 *     widget chạy; nếu AI gọi nhầm partner chưa mở trang → 404 rõ ràng.
 */
@Service
@RequiredArgsConstructor
public class AiContextServiceImpl implements AiContextService {

    private final PartnerRepository partnerRepository;
    private final AiCreditEntitlementResolver aiCreditEntitlementResolver;
    private final TenantService tenantService;
    private final FaqService faqService;
    private final KeyConfigService keyConfigService;
    private final ReviewService reviewService;
    private final LessonRepository lessonRepository;
    private final com.moovpark.moovparkbackend.repositories.CourseRepository courseRepository;
    private final EventService eventService;
    private final ClassService classService;
    private final ScheduleService scheduleService;
    private final com.moovpark.moovparkbackend.services.TrialService trialService;
    /**
     * Đọc repo trực tiếp (không qua TestimonialService.getAdminTestimonials): method đó gate
     * assertCanManageTenantPage → cần JWT, mà ai-context là server-to-server không auth → 400.
     */
    private final TestimonialRepository testimonialRepository;
    private final AiSuggestedQuestionService aiSuggestedQuestionService;
    /**
     * Học phí lớp (docs/TUITION_PLAN.md) — trước 2026-09-17 AI chỉ thấy MoovPass
     * (`getPricing`) và tự gán "Gói 12 buổi" cho mọi lớp. Đọc repo trực tiếp vì
     * TuitionPlanService gate theo partnerId của JWT (server-to-server không có).
     */
    private final TuitionPlanRepository tuitionPlanRepository;
    private final ClassTuitionPlanRepository classTuitionPlanRepository;
    private final com.moovpark.moovparkbackend.services.PassTypePolicy passTypePolicy;

    /** Base domain build subdomain URL: {slug}.{base-domain}. Blank khi chưa cấu hình env. */
    @Value("${app.tenant.base-domain:}")
    private String tenantBaseDomain;

    /** Trần số review đưa vào context — đủ đại diện, tránh phình token LLM. */
    private static final int MAX_REVIEWS = 20;

    /** Trần số lớp trả về slice classes — 1 partner hiếm khi vượt. */
    private static final int MAX_CLASSES = 200;

    /** Cửa sổ mặc định cho slice schedule khi caller không truyền from/to. */
    private static final int DEFAULT_SCHEDULE_DAYS = 30;

    @Override
    @Transactional(readOnly = true)
    public AiContextResponse getContext(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);

        PublicLandingResponse landing = tenantService.getPublicLanding(partner.getSlug(), resolvedLang);
        List<Faq> faqs = faqService.getPublicFaqs(partnerId, resolvedLang);
        List<KeyConfigSummary> pricing = sellablePasses(partner);
        ReviewList reviews = reviewService.forPartner(partnerId);
        List<Testimonial> testimonials = testimonialRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
        List<String> suggestedQuestions = aiSuggestedQuestionService.getPublic(partnerId, resolvedLang).stream()
                .map(com.moovpark.moovparkbackend.models.AiSuggestedQuestion::getQuestion)
                .toList();

        Map<Integer, List<AiContextResponse.Lesson>> lessonsByCourse =
                buildLessonsByCourse(landing, resolvedLang, partner.getSourceLang());

        return new AiContextResponse(
                partner.getId(),
                partner.getName(),
                partner.getIntroduction(),
                partner.getPhone(),
                partner.getEmail(),
                partner.getAddress(),
                resolvedLang,
                mapPrograms(landing.programs(), lessonsByCourse),
                mapTeachers(landing.teachers()),
                mapFaqs(faqs),
                mapPricing(pricing),
                mapReviews(reviews, testimonials, resolvedLang, partner.getSourceLang()),
                suggestedQuestions
        );
    }

    /**
     * Giá trị cố định cho field {@code aiMonthlyTurns} đã deprecate.
     *
     * WHY vẫn trả -1 thay vì trả số credit: ai-service bản ĐANG CHẠY dùng field này
     * làm trần lượt. Trả số credit vào đó sẽ thành gate kép — lượt bị chặn bởi hạn
     * mức tính theo đơn vị khác, với thông báo sai. Giữ -1 cho tới khi ai-service
     * chuyển hẳn sang {@code aiMonthlyCredits}, rồi mới xoá field.
     */
    private static final int AI_MONTHLY_TURNS_DEPRECATED = -1;

    /** Root của cây (zone → root). Khớp cách Profile.rootTenantId được tính bên dưới. */
    private Partner resolveRoot(Partner partner) {
        Integer rootId = partner.getParentId();
        if (rootId == null || rootId.equals(partner.getId())) return partner;
        return partnerRepository.findById(rootId).orElse(partner);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<AiContextResponse.Profile> getProfile(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);

        // Hạn mức AI khoá theo ROOT, không theo node: widget của zone/chi nhánh tiêu
        // chung ví với root (ai-service gom chats.root_id / usage_daily cùng cách).
        Partner root = resolveRoot(partner);
        int credits = aiCreditEntitlementResolver.monthlyCreditsFor(root);
        boolean aiEnabled = credits == AiCreditEntitlementResolver.UNLIMITED || credits > 0;
        java.time.LocalDate creditPeriodStart = aiCreditEntitlementResolver.creditPeriodStartFor(
                root, java.time.LocalDate.now(TimeZoneResolver.fromCountry(root.getCountry())));

        AiContextResponse.Profile profile = new AiContextResponse.Profile(
                partner.getId(), partner.getName(), partner.getIntroduction(),
                partner.getPhone(), partner.getEmail(), partner.getAddress(), resolvedLang,
                partner.getSlug(), buildSubdomain(partner.getSlug()), activeCustomDomain(partner),
                partner.getParentId() != null ? partner.getParentId() : partner.getId(),
                TimeZoneResolver.fromCountry(partner.getCountry()).getId(),
                aiEnabled, AI_MONTHLY_TURNS_DEPRECATED, credits, creditPeriodStart.toString());
        return new AiContextSlice<>(partnerId, resolvedLang, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.Program>> getPrograms(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);

        PublicLandingResponse landing = tenantService.getPublicLanding(partner.getSlug(), resolvedLang);
        // Lesson kèm nội dung/hoạt động — batch theo courseId (tránh N+1), lấy trực
        // tiếp từ LessonRepository vì landing chỉ trả title (PublicLessonBrief).
        Map<Integer, List<AiContextResponse.Lesson>> lessonsByCourse =
                buildLessonsByCourse(landing, resolvedLang, partner.getSourceLang());
        return new AiContextSlice<>(partnerId, resolvedLang,
                mapPrograms(landing.programs(), lessonsByCourse));
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.Teacher>> getTeachers(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        PublicLandingResponse landing = tenantService.getPublicLanding(partner.getSlug(), resolvedLang);
        return new AiContextSlice<>(partnerId, resolvedLang, mapTeachers(landing.teachers()));
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.Faq>> getFaqs(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        List<Faq> faqs = faqService.getPublicFaqs(partnerId, resolvedLang);
        return new AiContextSlice<>(partnerId, resolvedLang, mapFaqs(faqs));
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.Pricing>> getPricing(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        List<KeyConfigSummary> pricing = sellablePasses(partner);
        return new AiContextSlice<>(partnerId, resolvedLang, mapPricing(pricing));
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.TuitionPlanItem>> getTuitionPlans(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        List<AiContextResponse.TuitionPlanItem> items = tuitionPlanRepository
                .findByPartnerIdAndEffectiveToIsNullOrderByCreatedAtDesc(partnerId).stream()
                .map(p -> new AiContextResponse.TuitionPlanItem(
                        p.getName(), p.getChargeType().name(), p.getSessions(),
                        // PER_SESSION không khai số buổi → giá phụ thuộc lớp → null (ClassInfo.tuition có giá thật).
                        p.getChargeType() == TuitionChargeType.ONE_TIME || p.getSessions() != null
                                ? p.resolveAmount(null) : null,
                        p.getPricePerSession(), p.getCurrencyCode(),
                        !isCenterTree(partner) || p.isShowOnWebsite()))
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, items);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<AiContextResponse.Reviews> getReviews(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        ReviewList reviews = reviewService.forPartner(partnerId);
        // getAdminTestimonials = TẤT CẢ (kể cả pending isActive=false), raw chưa localize.
        List<Testimonial> testimonials = testimonialRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
        return new AiContextSlice<>(partnerId, resolvedLang,
                mapReviews(reviews, testimonials, resolvedLang, partner.getSourceLang()));
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.Event>> getEvents(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        // getPartnerEvents trả TẤT CẢ (kể cả tắt/hết hạn) → lọc isVisible cho public.
        List<AiContextResponse.Event> events = eventService.getPartnerEvents(partnerId).stream()
                .filter(Event::isVisible)
                .map(e -> mapEvent(e, resolvedLang, partner.getSourceLang()))
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, events);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.ClassInfo>> getClasses(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        boolean centerTree = isCenterTree(partner);
        // Chỉ lớp đang mở (closedAt == null) — lớp đóng không nhận HS mới nên AI
        // không nên mời đăng ký.
        var openClasses = classService
                .pageClasses(partnerId, null, PageRequest.of(0, MAX_CLASSES))
                .getContent().stream()
                .filter(c -> c.closedAt() == null)
                .toList();
        // Gói học phí của mọi lớp: 1 câu (trước: 1 câu mỗi lớp — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.9).
        java.util.Map<Integer, List<ClassTuitionPlan>> plansByClass = openClasses.isEmpty() ? java.util.Map.of()
                : classTuitionPlanRepository.findActiveByClassIdIn(openClasses.stream().map(c -> c.id()).toList())
                        .stream().collect(java.util.stream.Collectors.groupingBy(ClassTuitionPlan::getClassId));
        List<AiContextResponse.ClassInfo> classes = openClasses.stream()
                .map(c -> new AiContextResponse.ClassInfo(
                        c.className(), c.teacherName(), c.capacity(), c.numberOfSessions(),
                        c.capacity() == null || c.capacity() <= 0 || c.studentCount() < c.capacity(),
                        c.studentCount(),
                        classTuition(plansByClass.getOrDefault(c.id(), List.of()), c.numberOfSessions(), centerTree)))
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, classes);
    }

    /** Trần số buổi trả cho AI: đủ để chọn, không nhồi cả tháng lịch vào prompt. */
    private static final int MAX_TRIAL_SLOTS = 30;

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.TrialSlotItem>> getTrialSlots(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        Integer rootId = partner.resolveTenantRootId();
        Integer branchId = partner.getId().equals(rootId) ? null : partner.getId();
        java.util.Map<Integer, String> branchNames = new java.util.HashMap<>();
        List<AiContextResponse.TrialSlotItem> items = trialService.slots(rootId, branchId, null).stream()
                .limit(MAX_TRIAL_SLOTS)
                .map(s -> new AiContextResponse.TrialSlotItem(s.scheduleId(), s.className(), s.courseTitle(),
                        branchNames.computeIfAbsent(s.partnerId(),
                                id -> partnerRepository.findById(id).map(Partner::getName).orElse(null)),
                        s.date(), s.startTime(), s.endTime(), s.seatsLeft()))
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, items);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<AiContextResponse.ScheduleItem>> getSchedule(
            Integer partnerId, String lang, LocalDate from, LocalDate to) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);

        // Default window: [hôm nay theo TZ partner, +30 ngày]. TZ theo country để
        // "hôm nay" khớp giờ địa phương (server chạy UTC).
        LocalDate start = (from != null) ? from
                : LocalDate.now(TimeZoneResolver.fromCountry(partner.getCountry()));
        LocalDate end = (to != null) ? to : start.plusDays(DEFAULT_SCHEDULE_DAYS);

        // getPublicSchedulesByPartner = biến thể KHÔNG kèm PII học sinh (compile-time
        // guarantee qua PublicScheduleDto).
        List<AiContextResponse.ScheduleItem> items = scheduleService
                .getPublicSchedulesByPartner(partnerId, start, end).stream()
                .map(this::mapSchedule)
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, items);
    }

    @Override
    @Transactional(readOnly = true)
    public AiContextSlice<List<String>> getSuggestedQuestions(Integer partnerId, String lang) {
        Partner partner = requirePublicPartner(partnerId);
        String resolvedLang = resolveLang(partner, lang);
        List<String> questions = aiSuggestedQuestionService.getPublic(partnerId, resolvedLang).stream()
                .map(com.moovpark.moovparkbackend.models.AiSuggestedQuestion::getQuestion)
                .toList();
        return new AiContextSlice<>(partnerId, resolvedLang, questions);
    }

    /** Map Event entity → slice slim, localize title/description theo lang. */
    private AiContextResponse.Event mapEvent(Event e, String targetLang, String sourceLang) {
        return new AiContextResponse.Event(
                LocalizationHelper.pick(e.getTitleI18n(), e.getTitle(), targetLang, sourceLang),
                LocalizationHelper.pick(e.getDescriptionI18n(), e.getDescription(), targetLang, sourceLang),
                e.getTag(),
                e.getStartDate(),
                e.getEndDate(),
                e.getLocation(),
                e.getPrice(),
                e.isFull());
    }

    private AiContextResponse.ScheduleItem mapSchedule(PublicScheduleDto s) {
        return new AiContextResponse.ScheduleItem(
                s.date(), s.startTime(), s.endTime(),
                s.className(), s.courseTitle(), s.teacherName(), s.status());
    }

    /**
     * Load partner + guard phải có trang public (slug). Dùng chung mọi slice.
     * WHY yêu cầu slug: không có slug = chưa mở trang public → không có gì cho AI trả lời.
     */
    /**
     * Vé MoovPass AI được phép nhắc tới như hàng đang bán — cùng luật với trang tenant (chốt
     * 2026-10-01): chỉ tổ hợp rao vé. Trước đây chatbot website trung tâm vẫn đọc vé cổng cũ và
     * thẻ buổi học (giá nạp buổi nội bộ) như hàng đang bán.
     */
    private List<KeyConfigSummary> sellablePasses(Partner partner) {
        return keyConfigService.listByPartnerId(partner.getId()).stream()
                .filter(c -> passTypePolicy.sellsOnWebsite(partner, c.passType()))
                .toList();
    }

    /** Cây trung tâm (CENTER, kể cả chi nhánh của nó) — nơi có công tắc "Hiện trên website" của học phí. */
    private boolean isCenterTree(Partner partner) {
        if (partner.isCenter()) return true;
        return partner.getParentId() != null
                && partnerRepository.findById(partner.getParentId()).map(Partner::isCenter).orElse(false);
    }

    private Partner requirePublicPartner(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));
        String slug = partner.getSlug();
        if (slug == null || slug.isBlank()) {
            throw new ResourceNotFoundException("Partner has no public page: " + partnerId);
        }
        return partner;
    }

    /**
     * Build host subdomain {slug}.{base-domain}. Null khi thiếu slug hoặc chưa cấu
     * hình base-domain (dev/local) → consumer không dựng link sai.
     */
    private String buildSubdomain(String slug) {
        if (slug == null || slug.isBlank() || tenantBaseDomain == null || tenantBaseDomain.isBlank()) {
            return null;
        }
        return slug + "." + tenantBaseDomain;
    }

    /** Chỉ trả customDomain khi đã ACTIVE (verify + Edge Config xong) → tránh chỉ link chưa phục vụ. */
    private String activeCustomDomain(Partner partner) {
        return partner.getCustomDomainStatus() == CustomDomainStatus.ACTIVE
                ? partner.getCustomDomain()
                : null;
    }

    /** lang null/blank → suy theo country partner (khớp LanguageResolver lúc tạo account). */
    private String resolveLang(Partner partner, String lang) {
        return (lang != null && !lang.isBlank())
                ? lang
                : LanguageResolver.fromCountry(partner.getCountry());
    }

    private List<AiContextResponse.Program> mapPrograms(
            List<PublicProgramResponse> programs,
            Map<Integer, List<AiContextResponse.Lesson>> lessonsByCourse) {
        if (programs == null) return List.of();
        // Metadata tuổi/cấp độ/khóa tiếp theo (AI_INSIGHTS_PROPOSAL §3) không có trong DTO landing công khai
        // → 1 query batch theo id, để consultant lọc khóa theo tuổi bằng dữ liệu thật thay vì đoán từ tên khóa.
        List<Integer> courseIds = programs.stream()
                .flatMap(p -> p.courses() == null ? java.util.stream.Stream.empty() : p.courses().stream())
                .map(c -> c.id()).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Integer, com.moovpark.moovparkbackend.models.Course> metaById = courseIds.isEmpty() ? Map.of()
                : courseRepository.findAllById(courseIds).stream()
                .collect(java.util.stream.Collectors.toMap(com.moovpark.moovparkbackend.models.Course::getId, c -> c));
        return programs.stream()
                .map(p -> new AiContextResponse.Program(
                        p.id(),
                        p.name(),
                        p.description(),
                        p.courses() == null ? List.of() : p.courses().stream()
                                .map(c -> {
                                    var meta = metaById.get(c.id());
                                    return new AiContextResponse.Course(
                                            c.id(), c.title(), c.level(), c.totalLessons(), c.introduction(),
                                            lessonsByCourse.getOrDefault(c.id(), List.of()),
                                            meta == null ? null : meta.getMinAge(),
                                            meta == null ? null : meta.getMaxAge(),
                                            meta == null ? null : meta.getLevelOrder(),
                                            meta == null || meta.getNextCourseIds() == null ? List.of() : List.copyOf(meta.getNextCourseIds()));
                                })
                                .toList()
                ))
                .toList();
    }

    /** Gom lesson (title + activities) theo courseId, đã localize theo lang. */
    private Map<Integer, List<AiContextResponse.Lesson>> buildLessonsByCourse(
            PublicLandingResponse landing, String targetLang, String sourceLang) {
        if (landing.programs() == null) return Map.of();
        List<Integer> courseIds = landing.programs().stream()
                .filter(p -> p.courses() != null)
                .flatMap(p -> p.courses().stream())
                .map(PublicCourseResponse::id)
                .toList();
        if (courseIds.isEmpty()) return Map.of();

        return lessonRepository.findByCourseIdIn(courseIds).stream()
                .collect(Collectors.groupingBy(
                        Lesson::getCourseId,
                        Collectors.mapping(
                                l -> new AiContextResponse.Lesson(
                                        l.getId(),
                                        LocalizationHelper.pick(l.getTitleI18n(), l.getTitle(), targetLang, sourceLang),
                                        lessonActivities(l, targetLang, sourceLang)),
                                Collectors.toList())));
    }

    /** Nội dung/hoạt động buổi học đã localize: ưu tiên content, fallback description. */
    private String lessonActivities(Lesson l, String targetLang, String sourceLang) {
        String content = LocalizationHelper.pick(l.getContentI18n(), l.getContent(), targetLang, sourceLang);
        if (content != null && !content.isBlank()) return content;
        return LocalizationHelper.pick(l.getDescriptionI18n(), l.getDescription(), targetLang, sourceLang);
    }

    private List<AiContextResponse.Teacher> mapTeachers(List<PublicTeacherResponse> teachers) {
        if (teachers == null) return List.of();
        return teachers.stream()
                .map(t -> new AiContextResponse.Teacher(
                        t.fullName(), t.degree(), t.areaOfExpertise(), t.yearsOfExperience()))
                .toList();
    }

    private List<AiContextResponse.Faq> mapFaqs(List<Faq> faqs) {
        if (faqs == null) return List.of();
        return faqs.stream()
                .map(f -> new AiContextResponse.Faq(f.getQuestion(), f.getAnswer()))
                .toList();
    }

    private List<AiContextResponse.Pricing> mapPricing(List<KeyConfigSummary> configs) {
        if (configs == null) return List.of();
        return configs.stream()
                .map(c -> new AiContextResponse.Pricing(
                        // Tên marketing nếu có, fallback tên loại pass.
                        (c.marketingName() != null && !c.marketingName().isBlank())
                                ? c.marketingName() : c.passTypeName(),
                        c.price(),
                        c.currencyCode(),
                        pricingUnit(c),
                        pricingUnitType(c),
                        pricingUnitCount(c)))
                .toList();
    }

    /** Gói học phí gắn vào lớp, giá đã resolve (override thắng, PER_SESSION ăn theo số buổi lớp). */
    private List<AiContextResponse.ClassTuition> classTuition(List<ClassTuitionPlan> links, Integer classSessions,
                                                              boolean centerTree) {
        return links.stream()
                .map(link -> {
                    TuitionPlan p = link.getTuitionPlan();
                    java.math.BigDecimal amount = link.getPriceOverride() != null
                            ? link.getPriceOverride() : p.resolveAmount(classSessions);
                    Integer sessions = p.getChargeType() == TuitionChargeType.PER_SESSION
                            ? (p.getSessions() != null ? p.getSessions() : classSessions) : p.getSessions();
                    return new AiContextResponse.ClassTuition(
                            p.getName(), p.getChargeType().name(), sessions, amount, p.getCurrencyCode(),
                            !centerTree || p.isShowOnWebsite());
                })
                .toList();
    }

    /** Loại đơn vị pass theo passType — ai-service format theo ngôn ngữ ("lượt/ngày/buổi" chỉ là bản VI). */
    private static String pricingUnitType(KeyConfigSummary c) {
        return switch (c.passType()) {
            case 1 -> "ENTRY";
            case 2 -> "DAY";
            case 3 -> "SESSION";
            default -> null;
        };
    }

    private static Integer pricingUnitCount(KeyConfigSummary c) {
        return switch (c.passType()) {
            case 1 -> c.defaultUsageCount() != null ? c.defaultUsageCount() : 1;
            case 2 -> c.durationDays() != null ? c.durationDays() : 1;
            case 3 -> c.defaultSessions() != null ? c.defaultSessions() : 1;
            default -> null;
        };
    }

    /** Đơn vị theo loại pass: 1=Entry (lượt), 2=Day (ngày), 3=Session (buổi). Chuỗi VI — consumer cũ. */
    private String pricingUnit(KeyConfigSummary c) {
        return switch (c.passType()) {
            case 1 -> (c.defaultUsageCount() != null ? c.defaultUsageCount() : 1) + " lượt";
            case 2 -> (c.durationDays() != null ? c.durationDays() : 1) + " ngày";
            case 3 -> (c.defaultSessions() != null ? c.defaultSessions() : 1) + " buổi";
            default -> null;
        };
    }

    private AiContextResponse.Reviews mapReviews(ReviewList reviews, List<Testimonial> testimonials,
                                                 String targetLang, String sourceLang) {
        List<AiContextResponse.Testimonial> mappedTestimonials =
                mapTestimonials(testimonials, targetLang, sourceLang);
        if (reviews == null || reviews.summary() == null) {
            return new AiContextResponse.Reviews(0, 0, List.of(), mappedTestimonials);
        }
        // Chỉ lấy review có nhận xét, cap MAX_REVIEWS; average/count giữ TOÀN BỘ.
        List<AiContextResponse.Review> items = (reviews.items() == null ? List.<ReviewItem>of() : reviews.items())
                .stream()
                .filter(r -> r.comment() != null && !r.comment().isBlank())
                .limit(MAX_REVIEWS)
                .map(r -> new AiContextResponse.Review(
                        r.rating(),
                        r.comment(),
                        maskName(r.parentName()),
                        r.targetLabel()))
                .toList();
        return new AiContextResponse.Reviews(
                reviews.summary().average(), reviews.summary().count(), items, mappedTestimonials);
    }

    /**
     * Map testimonial → slim, localize thủ công (getAdminTestimonials trả raw entity).
     * customerName GIỮ nguyên (không mask): partner tự curate/đồng ý public, khác
     * review khách submit (mask chống lộ PII). `pending` = chưa admin duyệt.
     */
    private List<AiContextResponse.Testimonial> mapTestimonials(
            List<Testimonial> testimonials, String targetLang, String sourceLang) {
        if (testimonials == null) return List.of();
        return testimonials.stream()
                .map(t -> new AiContextResponse.Testimonial(
                        t.getCustomerName(),
                        LocalizationHelper.pick(t.getCustomerRoleI18n(), t.getCustomerRole(), targetLang, sourceLang),
                        t.getRating() == null ? 5 : t.getRating(),
                        LocalizationHelper.pick(t.getContentI18n(), t.getContent(), targetLang, sourceLang),
                        t.getProgram(),
                        !Boolean.TRUE.equals(t.getIsActive())))
                .toList();
    }

    /**
     * Mask tên phụ huynh → chống lộ PII qua bot public.
     * "Nguyễn Văn An" → "Nguyễn V.A" (giữ họ + viết tắt phần còn lại).
     */
    private String maskName(String name) {
        if (name == null || name.isBlank()) return "Phụ huynh";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0];
        StringBuilder sb = new StringBuilder(parts[0]).append(' ');
        for (int i = 1; i < parts.length; i++) {
            sb.append(Character.toUpperCase(parts[i].charAt(0)));
            if (i < parts.length - 1) sb.append('.');
        }
        return sb.toString();
    }
}
