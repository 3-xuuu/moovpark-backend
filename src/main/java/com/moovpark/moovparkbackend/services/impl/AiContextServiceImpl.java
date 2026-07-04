package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.AiContextResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicLandingResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicLessonBrief;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicProgramResponse;
import com.moovpark.moovparkbackend.dto.response.TenantResponses.PublicTeacherResponse;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Faq;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.AiContextService;
import com.moovpark.moovparkbackend.services.FaqService;
import com.moovpark.moovparkbackend.services.TenantService;
import com.moovpark.moovparkbackend.utils.LanguageResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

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

        return new AiContextResponse(
                partner.getId(),
                partner.getName(),
                partner.getIntroduction(),
                partner.getPhone(),
                partner.getEmail(),
                partner.getAddress(),
                resolvedLang,
                mapPrograms(landing.programs()),
                mapTeachers(landing.teachers()),
                mapFaqs(faqs)
        );
    }

    private List<AiContextResponse.Program> mapPrograms(List<PublicProgramResponse> programs) {
        if (programs == null) return List.of();
        return programs.stream()
                .map(p -> new AiContextResponse.Program(
                        p.name(),
                        p.description(),
                        p.courses() == null ? List.of() : p.courses().stream()
                                .map(c -> new AiContextResponse.Course(
                                        c.title(), c.level(), c.totalLessons(), c.introduction(),
                                        c.lessons() == null ? List.of() : c.lessons().stream()
                                                .map(PublicLessonBrief::title)
                                                .toList()))
                                .toList()
                ))
                .toList();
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
}
