package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.Testimonial;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TestimonialRepository;
import com.moovpark.moovparkbackend.services.TenantService;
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
    // Luật "trang public còn mở" — dùng chung với trang tenant và claim JWT hasWebsite.
    private final com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    private final PartnerRepository partnerRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final TenantService tenantService;

    @Override
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
    public List<Testimonial> getAdminTestimonials(Integer partnerId) {
        tenantService.assertCanManageTenantPage(partnerId);
        return testimonialRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId);
    }

    @Override
    @Transactional
    public Testimonial createTestimonial(Testimonial testimonial) {
        if (testimonial.getCustomerName() == null || testimonial.getCustomerName().isBlank()
                || testimonial.getContent() == null || testimonial.getContent().isBlank()) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(
                    "Customer name and content are required.");
        }
        // Tenant-page gate: chỉ COMPLEX được đăng testimonial lên trang public.
        // (submitCustomerReview — khách public gửi review — KHÔNG gate, actor khác.)
        tenantService.assertCanManageTenantPage(testimonial.getPartnerId());
        // Defensive: rating phai trong [1,5] de tranh hien sai sao tren UI.
        clampRating(testimonial);

        Testimonial saved = testimonialRepository.save(testimonial);

        // Tao moi → fanout dich customerRole + content.
        String srcLang = resolveSourceLang(saved.getPartnerId());
        publishTranslate(saved.getId(), "customerRole", saved.getCustomerRole(), srcLang, saved.getPartnerId());
        publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public Testimonial updateTestimonial(Integer id, Testimonial testimonial) {
        Testimonial existing = testimonialRepository.findById(id)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Testimonial not found: " + id));
        // Tenant-page gate: record chỉ thuộc COMPLEX → chặn sửa nếu owner không phải COMPLEX.
        tenantService.assertCanManageTenantPage(existing.getPartnerId());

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
        if (roleChanged) publishTranslate(saved.getId(), "customerRole", saved.getCustomerRole(), srcLang, saved.getPartnerId());
        if (contentChanged) publishTranslate(saved.getId(), "content", saved.getContent(), srcLang, saved.getPartnerId());
        return saved;
    }

    @Override
    @Transactional
    public void deleteTestimonial(Integer id) {
        Testimonial existing = testimonialRepository.findById(id)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Testimonial not found: " + id));
        tenantService.assertCanManageTenantPage(existing.getPartnerId());
        testimonialRepository.delete(existing);
    }

    @Override
    @Transactional
    public Testimonial submitCustomerReview(Integer partnerId, Testimonial review) {
        // Form gửi đánh giá nằm trên website của tenant → website tạm ngưng thì không nhận
        // nữa (cùng luật với vé cổng / form tư vấn / đăng ký sự kiện).
        publicWebsitePolicy.requireOpenPublicSiteForNode(partnerId);

        // ===== Sanitize input — KHONG TRUST client =====
        // WHY override field? Visitor co the gui isActive=true, source=ADMIN trong
        // payload de cheat. Server force lai cac field nay.
        Testimonial entity = new Testimonial();
        entity.setPartnerId(partnerId);
        entity.setSource("CUSTOMER");
        entity.setIsActive(false); // → can admin approve
        entity.setDisplayOrder(0);

        // Validation cap toi thieu — RestControllerAdvice se bat IllegalArgumentException
        // va tra ProblemDetail cho client.
        if (review.getCustomerName() == null || review.getCustomerName().isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        if (review.getContent() == null || review.getContent().trim().length() < 10) {
            throw new IllegalArgumentException("Review content must be at least 10 characters");
        }
        if (review.getRating() == null || review.getRating() < 1 || review.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        // Trim + length cap de tranh DB overflow / payload abuse.
        entity.setCustomerName(trimMax(review.getCustomerName(), 255));
        entity.setCustomerRole(trimMax(review.getCustomerRole(), 255));
        entity.setRating(review.getRating());
        entity.setContent(trimMax(review.getContent(), 2000));
        entity.setProgram(trimMax(review.getProgram(), 255));
        entity.setCustomerEmail(trimMax(review.getCustomerEmail(), 255));
        // KHONG cho phep customer upload avatar (bao mat: file upload tu chua auth).

        Testimonial saved = testimonialRepository.save(entity);

        // Tranh dich ngay khi submit — content dang pending. Khi admin approve,
        // updateTestimonial se trigger publishTranslate.
        return saved;
    }

    private String trimMax(String s, int max) {
        if (s == null) return null;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > max ? trimmed.substring(0, max) : trimmed;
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

    private void publishTranslate(Integer testimonialId, String field, String text, String sourceLang, Integer partnerId) {
        if (text == null || text.isBlank()) return;
        eventPublisher.publishEvent(new TranslatableContentSavedEvent(
                "testimonial", testimonialId, field, text, sourceLang, partnerId));
    }
}
