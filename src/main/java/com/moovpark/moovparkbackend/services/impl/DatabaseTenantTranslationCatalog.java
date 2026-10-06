package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.TenantTranslationCatalog;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.CourseExtraFieldsI18n;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Scans source tables directly; translation_reviews is a workflow log, not a content catalog. */
@Component
@RequiredArgsConstructor
public class DatabaseTenantTranslationCatalog implements TenantTranslationCatalog {
    private final PartnerRepository partnerRepository;
    private final TenantSettingRepository tenantSettingRepository;
    private final EventRepository eventRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final CourseDataRepository courseDataRepository;
    private final LessonRepository lessonRepository;
    private final FaqRepository faqRepository;
    private final BlogPostRepository blogPostRepository;
    private final AboutPageRepository aboutPageRepository;
    private final FranchisePageRepository franchisePageRepository;
    private final TestimonialRepository testimonialRepository;
    private final SafetyPillarRepository safetyPillarRepository;
    private final GalleryImageRepository galleryImageRepository;
    private final StatRepository statRepository;
    private final AiSuggestedQuestionRepository aiSuggestedQuestionRepository;
    private final CenterKeyConfigRepository centerKeyConfigRepository;
    private final TeacherRepository teacherRepository;
    private final TenantMapRepository tenantMapRepository;
    private final PointProgramRepository pointProgramRepository;
    private final PointTopupPackageRepository pointTopupPackageRepository;
    private final PointCatalogItemRepository pointCatalogItemRepository;
    private final PointTopupCampaignRepository pointTopupCampaignRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TranslatableContentSavedEvent> scan(Integer partnerId) {
        Partner partner = partnerRepository.findById(partnerId).orElseThrow();
        String sourceLang = partner.getSourceLang();
        List<TranslatableContentSavedEvent> out = new ArrayList<>();
        add(out, "partner", partnerId, "introduction", partner.getIntroduction(), sourceLang, partnerId);
        tenantSettingRepository.findByPartnerId(partnerId).ifPresent(s -> addSettings(out, s, sourceLang, partnerId));
        eventRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId).forEach(e -> {
            add(out, "event", e.getId(), "title", e.getTitle(), sourceLang, partnerId);
            add(out, "event", e.getId(), "description", e.getDescription(), sourceLang, partnerId);
            add(out, "event", e.getId(), "ctaText", e.getCtaText(), sourceLang, partnerId);
            add(out, "event", e.getId(), "tag", e.getTag(), sourceLang, partnerId);
            add(out, "event", e.getId(), "location", e.getLocation(), sourceLang, partnerId);
        });
        programRepository.findByPartnerId(partnerId).forEach(p -> {
            add(out, "academic_program", p.getId(), "name", p.getName(), sourceLang, partnerId);
            add(out, "academic_program", p.getId(), "description", p.getDescription(), sourceLang, partnerId);
        });
        List<Course> courses = courseRepository.findByPartnerIdIn(List.of(partnerId));
        courses.forEach(c -> {
            add(out, "course", c.getId(), "title", c.getTitle(), sourceLang, partnerId);
            add(out, "course", c.getId(), "level", c.getLevel(), sourceLang, partnerId);
        });
        List<Integer> courseIds = courses.stream().map(Course::getId).toList();
        if (!courseIds.isEmpty()) lessonRepository.findByCourseIdIn(courseIds).forEach(l -> {
            add(out, "lesson", l.getId(), "title", l.getTitle(), sourceLang, partnerId);
            add(out, "lesson", l.getId(), "content", l.getContent(), sourceLang, partnerId);
            add(out, "lesson", l.getId(), "description", l.getDescription(), sourceLang, partnerId);
        });
        courseDataRepository.findByPartnerId(partnerId).forEach(c -> {
            add(out, "course_data", c.getId(), "introduction", c.getIntroduction(), sourceLang, partnerId);
            CourseExtraFieldsI18n.translatableTexts(c.getExtraFields()).forEach((field, text) ->
                    add(out, "course_data", c.getId(), field, text, sourceLang, partnerId));
        });
        teacherRepository.findByRootTenantId(partnerId).forEach(t -> {
            add(out, "teacher", t.getId(), "degree", t.getDegree(), sourceLang, partnerId);
            add(out, "teacher", t.getId(), "areaOfExpertise", t.getAreaOfExpertise(), sourceLang, partnerId);
            add(out, "teacher", t.getId(), "yearsOfExperience", t.getYearsOfExperience(), sourceLang, partnerId);
        });
        tenantMapRepository.findByPartnerId(partnerId).ifPresent(map -> map.getPins().forEach(pin ->
                add(out, "tenant_map_pin", pin.getId(), "customLabel", pin.getCustomLabel(), sourceLang, partnerId)));
        faqRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(f -> {
            add(out, "faq", f.getId(), "question", f.getQuestion(), sourceLang, partnerId);
            add(out, "faq", f.getId(), "answer", f.getAnswer(), sourceLang, partnerId);
        });
        blogPostRepository.findByPartnerIdOrderByDisplayOrderAscCreatedAtDesc(partnerId).forEach(b -> {
            add(out, "blog", b.getId(), "title", b.getTitle(), sourceLang, partnerId);
            add(out, "blog", b.getId(), "excerpt", b.getExcerpt(), sourceLang, partnerId);
            add(out, "blog", b.getId(), "content", b.getContent(), sourceLang, partnerId);
        });
        aboutPageRepository.findByPartnerId(partnerId).ifPresent(a -> addAbout(out, a, sourceLang, partnerId));
        franchisePageRepository.findByPartnerId(partnerId).ifPresent(f -> addFranchise(out, f, sourceLang, partnerId));
        testimonialRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(t -> {
            add(out, "testimonial", t.getId(), "customerRole", t.getCustomerRole(), sourceLang, partnerId);
            add(out, "testimonial", t.getId(), "content", t.getContent(), sourceLang, partnerId);
        });
        safetyPillarRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(s -> {
            add(out, "safetyPillar", s.getId(), "title", s.getTitle(), sourceLang, partnerId);
            add(out, "safetyPillar", s.getId(), "description", s.getDescription(), sourceLang, partnerId);
        });
        galleryImageRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(g -> {
            add(out, "galleryImage", g.getId(), "caption", g.getCaption(), sourceLang, partnerId);
            add(out, "galleryImage", g.getId(), "alt", g.getAlt(), sourceLang, partnerId);
        });
        statRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(s ->
                add(out, "stat", s.getId(), "label", s.getLabel(), sourceLang, partnerId));
        aiSuggestedQuestionRepository.findByPartnerIdOrderByDisplayOrderAsc(partnerId).forEach(q ->
                add(out, "ai_suggested_question", q.getId(), "question", q.getQuestion(), sourceLang, partnerId));
        centerKeyConfigRepository.findByPartnerIdAndEffectiveToIsNull(partnerId).forEach(c -> {
            add(out, "center_key_config", c.getId(), "marketingName", c.getMarketingName(), sourceLang, partnerId);
            add(out, "center_key_config", c.getId(), "marketingFeatures", c.getMarketingFeatures(), sourceLang, partnerId);
        });
        // Ví điểm (§7.16): bảng khoá theo root, nút con trả rỗng nên không lặp.
        pointProgramRepository.findByRootPartnerId(partnerId).ifPresent(p ->
                add(out, "point_program", p.getId(), "unitName", p.getUnitName(), sourceLang, partnerId));
        pointTopupPackageRepository.findByRootPartnerIdOrderBySortOrderAscIdAsc(partnerId).forEach(p ->
                add(out, "point_topup_package", p.getId(), "name", p.getName(), sourceLang, partnerId));
        pointCatalogItemRepository.findByRootPartnerIdOrderBySortOrderAscIdAsc(partnerId).forEach(i ->
                add(out, "point_catalog_item", i.getId(), "name", i.getName(), sourceLang, partnerId));
        pointTopupCampaignRepository.findByRootPartnerIdOrderByStartsAtDescIdDesc(partnerId).forEach(c ->
                add(out, "point_topup_campaign", c.getId(), "name", c.getName(), sourceLang, partnerId));
        // Landing page cua root aggregate noi dung cac chi nhanh/zone con.
        partnerRepository.findByParentId(partnerId).forEach(child -> out.addAll(scan(child.getId())));
        return out;
    }

    private void addSettings(List<TranslatableContentSavedEvent> out, TenantSetting s, String lang, Integer pid) {
        add(out, "tenant_setting", s.getId(), "slogan", s.getSlogan(), lang, pid);
        add(out, "tenant_setting", s.getId(), "topBarText", s.getTopBarText(), lang, pid);
        add(out, "tenant_setting", s.getId(), "topBarLinkLabel", s.getTopBarLinkLabel(), lang, pid);
        addMap(out, "tenant_landing_copy", s.getId(), s.getLandingCopy(), lang, pid);
        addNav(out, s.getId(), s.getNavConfig(), lang, pid);
        if (s.getContentBlocks() != null) s.getContentBlocks().forEach((id, block) ->
                block.translatableTexts().forEach((field, text) -> add(out, "tenant_content_blocks", s.getId(), id + "." + field, text, lang, pid)));
        if (s.getLegalPages() != null) s.getLegalPages().forEach((page, doc) ->
                doc.translatableTexts().forEach((field, text) -> add(out, "tenant_legal_pages", s.getId(), page + "." + field, text, lang, pid)));
    }

    private void addNav(List<TranslatableContentSavedEvent> out, Integer id, List<NavItem> items, String lang, Integer pid) {
        if (items == null) return;
        for (NavItem item : items) {
            add(out, "tenant_nav_config", id, item.id() + ".label", item.label(), lang, pid);
            add(out, "tenant_nav_config", id, item.id() + ".desc", item.desc(), lang, pid);
            addNav(out, id, item.children(), lang, pid);
        }
    }

    private void addAbout(List<TranslatableContentSavedEvent> out, AboutPage page, String lang, Integer pid) {
        if (page.getBlocks() != null) page.getBlocks().forEach(block -> block.translatableTexts().forEach((field, text) ->
                add(out, "about_page", page.getId(), block.getId() + "." + field, text, lang, pid)));
    }

    private void addFranchise(List<TranslatableContentSavedEvent> out, FranchisePage page, String lang, Integer pid) {
        add(out, "franchise_page", page.getId(), "heroTitle", page.getHeroTitle(), lang, pid);
        add(out, "franchise_page", page.getId(), "heroSubtitle", page.getHeroSubtitle(), lang, pid);
        add(out, "franchise_page", page.getId(), "content", page.getContent(), lang, pid);
        add(out, "franchise_page", page.getId(), "ctaHeading", page.getCtaHeading(), lang, pid);
        add(out, "franchise_section", page.getId(), "video.heading", page.getVideoHeading(), lang, pid);
        add(out, "franchise_section", page.getId(), "video.body", page.getVideoBody(), lang, pid);
        List.of(safe(page.getStats()), safe(page.getFeatures()), safe(page.getSteps()), safe(page.getTestimonials()))
                .forEach(items -> items.forEach(item -> item.translatableTexts().forEach((field, text) ->
                        add(out, "franchise_section", page.getId(), item.getId() + "." + field, text, lang, pid))));
    }

    private static <T> List<T> safe(List<T> values) { return values == null ? List.of() : values; }
    private void addMap(List<TranslatableContentSavedEvent> out, String type, Integer id, Map<String, String> values, String lang, Integer pid) {
        if (values != null) values.forEach((field, text) -> add(out, type, id, field, text, lang, pid));
    }
    private void add(List<TranslatableContentSavedEvent> out, String type, Integer id, String field, String text, String lang, Integer pid) {
        if (text != null && !text.isBlank()) out.add(new TranslatableContentSavedEvent(type, id, field, text, lang, pid));
    }
}
