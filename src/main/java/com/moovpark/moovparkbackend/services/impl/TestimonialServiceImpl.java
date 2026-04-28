package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TestimonialRepository;
import com.moovpark.moovparkbackend.services.TestimonialService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * TestimonialServiceImpl — clone pattern tu FaqServiceImpl de dam bao consistency
 * trong codebase (cung approach i18n, cung event-driven translation).
 */
@Service
@RequiredArgsConstructor
public class TestimonialServiceImpl implements TestimonialService {

    private final TestimonialRepository testimonialRepository;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public List<Testimonial> getPublicTestimonials(Integer partnerId, String lang) {
        String targetLang = (lang == null || lang.isBlank()) ? LocalizationHelper.DEFAULT_LANG : lang;
        String sourceLang = resolveSourceLang(partnerId);

        // WHY clone vao Testimonial moi thay vi mutate?
        //   → entity Hibernate-managed; mutate trong transaction se trigger UPDATE
        //     dirty checking → ghi de DB voi gia tri da localize. Clone tach detached.
        return testimonialRepository
                .findByPartnerIdAndIsActiveOrderByDisplayOrderAsc(partnerId, true)
                .stream()
                .map(t -> {
                    Testimonial dto = new Testimonial();
                    dto.setId(t.getId());
                    dto.setPartnerId(t.getPartnerId());
                    dto.setCustomerName(t.getCustomerName());
                    dto.setCustomerRole(LocalizationHelper.pick(
                            t.getCustomerRoleI18n(), t.getCustomerRole(), targetLang, sourceLang));
                    dto.setAvatar(t.getAvatar());
                    dto.setRating(t.getRating());
                    dto.setContent(LocalizationHelper.pick(
                            t.getContentI18n(), t.getContent(), targetLang, sourceLang));
                    dto.setProgram(t.getProgram());
                    dto.setDisplayOrder(t.getDisplayOrder());
                    dto.setIsActive(t.getIsActive());
                    return dto;
                })
                .toList();
    }

    @Override
    public List<Testimonial> getAdminTestimonials(Integer partnerId) {
        return testimonialRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public Testimonial createTestimonial(Testimonial testimonial) {
        // Defensive: rating phai trong [1,5] de tranh hien sai sao tren UI.
        clampRating(testimonial);

        Testimonial saved = testimonialRepository.save(testimonial);

        // Tao moi → fanout dich customerRole + content.
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "customerRole", saved.getCustomerRole(), srcLang);
        publishTranslate(saved.getId(), "content", saved.getContent(), srcLang);
        return saved;
    }

    @Override
    @Transactional
    public Testimonial updateTestimonial(Integer id, Testimonial testimonial) {
        Testimonial existing = testimonialRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Testimonial not found: " + id));

        // Track changed → chi publish translation event khi value thuc su doi → tiet kiem call API dich.
        boolean roleChanged = testimonial.getCustomerRole() != null
                && !testimonial.getCustomerRole().equals(existing.getCustomerRole())
                && !testimonial.getCustomerRole().isBlank();
        boolean contentChanged = testimonial.getContent() != null
                && !testimonial.getContent().equals(existing.getContent())
                && !testimonial.getContent().isBlank();

        if (testimonial.getCustomerName() != null) existing.setCustomerName(testimonial.getCustomerName());
        if (testimonial.getCustomerRole() != null) existing.setCustomerRole(testimonial.getCustomerRole());
        if (testimonial.getAvatar() != null) existing.setAvatar(testimonial.getAvatar());
        if (testimonial.getRating() != null) existing.setRating(testimonial.getRating());
        if (testimonial.getContent() != null) existing.setContent(testimonial.getContent());
        if (testimonial.getProgram() != null) existing.setProgram(testimonial.getProgram());
        if (testimonial.getDisplayOrder() != null) existing.setDisplayOrder(testimonial.getDisplayOrder());
        if (testimonial.getIsActive() != null) existing.setIsActive(testimonial.getIsActive());
        clampRating(existing);

        Testimonial saved = testimonialRepository.save(existing);
        String srcLang = resolveSourceLang(saved.getPartnerId());
        if (roleChanged) publishTranslate(saved.getId(), "customerRole", saved.getCustomerRole(), srcLang);
        if (contentChanged) publishTranslate(saved.getId(), "content", saved.getContent(), srcLang);
        return saved;
    }

    @Override
    @Transactional
    public void deleteTestimonial(Integer id) {
        testimonialRepository.deleteById(id);
    }

    // ===== Helpers =====

    /** Clamp rating ve [1,5] de tranh edge case admin nhap nham. */
    private void clampRating(Testimonial t) {
        if (t.getRating() == null) {
            t.setRating(5);
            return;
        }
        if (t.getRating() < 1) t.setRating(1);
        if (t.getRating() > 5) t.setRating(5);
    }

    private String resolveSourceLang(Integer partnerId) {
        return partnerRepository.findById(partnerId).map(p -> p.getSourceLang()).orElse(null);
    }

    private void publishTranslate(Integer testimonialId, String field, String text, String sourceLang) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "testimonial", testimonialId, field, text, sourceLang));
    }
}
