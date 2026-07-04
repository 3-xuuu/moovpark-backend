package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.KeyConfigSummary;
import com.moovpark.moovparkbackend.dto.response.ReviewResponses.ReviewItem;
import com.moovpark.moovparkbackend.dto.response.ReviewResponses.ReviewList;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicCourseResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicLandingResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicProgramResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicTeacherResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.models.Lesson;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.LessonRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.FaqService;
import com.moovpark.moovparkbackend.services.KeyConfigService;
import com.moovpark.moovparkbackend.services.ReviewService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final TenantService tenantService;
    private final FaqService faqService;
    private final KeyConfigService keyConfigService;
    private final ReviewService reviewService;
    private final LessonRepository lessonRepository;

    /** Trần số review đưa vào context — đủ đại diện, tránh phình token LLM. */
    private static final int MAX_REVIEWS = 20;

    @Override
    @Transactional(readOnly = true)
    public AiContextResponse getContext(Integer partnerId, String lang) {
        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + partnerId));

        String slug = partner.getSlug();
        if (slug == null || slug.isBlank()) {
            throw new ResourceNotFoundException("Partner has no public page: " + partnerId);
        }

        // lang null → suy theo country partner (khớp LanguageResolver dùng lúc tạo account).
        String resolvedLang = (lang != null && !lang.isBlank())
                ? lang
                : LanguageResolver.fromCountry(partner.getCountry());

        PublicLandingResponse landing = tenantService.getPublicLanding(slug, resolvedLang);
        List<Faq> faqs = faqService.getPublicFaqs(partnerId, resolvedLang);
        List<KeyConfigSummary> pricing = keyConfigService.listByPartnerId(partnerId);
        ReviewList reviews = reviewService.forPartner(partnerId);

        // Lesson kèm nội dung/hoạt động — batch theo courseId (tránh N+1), lấy trực
        // tiếp từ LessonRepository vì landing chỉ trả title (PublicLessonBrief).
        // Localize title/content theo lang (i18n cache của Lesson).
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
                mapReviews(reviews)
        );
    }

    private List<AiContextResponse.Program> mapPrograms(
            List<PublicProgramResponse> programs,
            Map<Integer, List<AiContextResponse.Lesson>> lessonsByCourse) {
        if (programs == null) return List.of();
        return programs.stream()
                .map(p -> new AiContextResponse.Program(
                        p.name(),
                        p.description(),
                        p.courses() == null ? List.of() : p.courses().stream()
                                .map(c -> new AiContextResponse.Course(
                                        c.title(), c.level(), c.totalLessons(), c.introduction(),
                                        lessonsByCourse.getOrDefault(c.id(), List.of())))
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
                        pricingUnit(c)))
                .toList();
    }

    /** Đơn vị theo loại pass: 1=Entry (lượt), 2=Day (ngày), 3=Session (buổi). */
    private String pricingUnit(KeyConfigSummary c) {
        return switch (c.passType()) {
            case 1 -> (c.defaultUsageCount() != null ? c.defaultUsageCount() : 1) + " lượt";
            case 2 -> (c.durationDays() != null ? c.durationDays() : 1) + " ngày";
            case 3 -> (c.defaultSessions() != null ? c.defaultSessions() : 1) + " buổi";
            default -> null;
        };
    }

    private AiContextResponse.Reviews mapReviews(ReviewList reviews) {
        if (reviews == null || reviews.summary() == null) {
            return new AiContextResponse.Reviews(0, 0, List.of());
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
                reviews.summary().average(), reviews.summary().count(), items);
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
