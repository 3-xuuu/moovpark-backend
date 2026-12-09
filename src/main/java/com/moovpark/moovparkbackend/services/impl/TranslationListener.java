package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.utils.LanguageResolver;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cầu nối giữa nội dung tenant và các cột {@code *_i18n} của entity.
 *
 * <p>Hai việc:</p>
 * <ul>
 *   <li>{@link #onContentSaved}: mỗi lần lưu, đồng bộ bản gốc vào {@code i18n[ngôn ngữ nguồn]} (không dịch).</li>
 *   <li>{@link #readCurrentI18n} / {@link #writeI18n}: đọc/ghi map i18n của MỌI loại entity theo (entityType, fieldName).
 *       Dùng chung cho job dịch ({@code TranslationJobStore}) và duyệt bản dịch ({@code TranslationReviewServiceImpl});
 *       gom về một chỗ để bảng routing entity → cột chỉ tồn tại một bản.</li>
 * </ul>
 *
 * <p>Dịch bằng AI KHÔNG còn chạy ở đây: tenant bấm ngôn ngữ nào mới dịch ngôn ngữ đó ({@code TranslationJobController}).
 * Trước đây listener tự gọi Azure mỗi lần lưu cho mọi ngôn ngữ tenant bật, tốn tiền cả khi chỉ sửa một dấu chấm.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TranslationListener {

    /** Default source lang khi resolve toan bo chain ra null. Moovpark home market = VN. */
    private static final String DEFAULT_SOURCE_LANG = "vi";

    private final com.moovpark.moovparkbackend.services.RevalidationService revalidationService;
    private final TranslationReviewRepository reviewRepository;
    private final PartnerRepository partnerRepository;
    private final TenantSettingRepository tenantSettingRepository;
    private final EventRepository eventRepository;
    private final AcademicProgramRepository programRepository;
    private final CourseRepository courseRepository;
    private final CourseDataRepository courseDataRepository;
    private final LessonRepository lessonRepository;
    private final FaqRepository faqRepository;
    private final BlogPostRepository blogPostRepository;
    private final FranchisePageRepository franchisePageRepository;
    private final AboutPageRepository aboutPageRepository;
    private final TestimonialRepository testimonialRepository;
    private final SafetyPillarRepository safetyPillarRepository;
    private final GalleryImageRepository galleryImageRepository;
    private final TeacherRepository teacherRepository;
    private final TenantMapPinRepository tenantMapPinRepository;
    private final StatRepository statRepository;
    private final CenterKeyConfigRepository centerKeyConfigRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final AiSuggestedQuestionRepository aiSuggestedQuestionRepository;
    private final AcademyCourseRepository academyCourseRepository;
    private final AcademyModuleRepository academyModuleRepository;
    private final AcademyLessonRepository academyLessonRepository;
    private final AcademyQuizQuestionRepository academyQuizQuestionRepository;
    private final com.moovpark.moovparkbackend.repositories.PointProgramRepository pointProgramRepository;
    private final com.moovpark.moovparkbackend.repositories.PointTopupPackageRepository pointTopupPackageRepository;
    private final com.moovpark.moovparkbackend.repositories.PointCatalogItemRepository pointCatalogItemRepository;
    private final com.moovpark.moovparkbackend.repositories.PointTopupCampaignRepository pointTopupCampaignRepository;
    private final ObjectMapper objectMapper;

    /**
     * Giữ đồng bộ BẢN GỐC vào cột {@code *_i18n} mỗi lần tenant lưu nội dung. KHÔNG dịch.
     *
     * <p>WHY vẫn còn listener này? {@code LocalizationHelper.pick} đọc {@code i18n[ngôn ngữ]} trước rồi mới tới cột gốc; nếu
     * {@code i18n[ngôn ngữ nguồn]} giữ chữ cũ thì trang public hiện chữ cũ cho khách xem bằng ngôn ngữ nguồn. Nên ghi bản gốc mới
     * vào đúng khoá ngôn ngữ nguồn, và GIỮ NGUYÊN các ngôn ngữ khác: bản dịch cũ tiếp tục hiện (không bao giờ trắng trang) và
     * được đánh dấu "lỗi thời" ({@code TranslationFreshness}) cho tới khi admin bấm dịch lại.</p>
     *
     * <p>Không đụng hàng {@code translation_reviews}: nó giữ snapshot bản gốc LÚC DỊCH, chính là mốc để biết bản gốc đã đổi
     * hay chưa. Ghi snapshot mới ở đây sẽ làm mọi bản dịch cũ trông như còn mới.</p>
     *
     * <p>WHY vẫn @Async + AFTER_COMMIT + REQUIRES_NEW? Đọc DB phải thấy dữ liệu đã commit; AFTER_COMMIT không còn transaction
     * để join nên cần transaction mới; @Async để việc ghi/xả cache không kéo dài request lưu.</p>
     */
    @Async("translationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onContentSaved(TranslatableContentSavedEvent event) {
        if (event.sourceText() == null || event.sourceText().isBlank()) {
            // Bản gốc rỗng = tenant vừa XÓA nội dung: dọn bản dịch cũ và hàng review (xem clearI18n).
            clearI18n(event);
            return;
        }

        String sourceLang = resolveSourceLang(event);
        Map<String, String> current = readCurrentI18n(event.entityType(), event.entityId(), event.fieldName());
        // Không đổi gì thì khỏi ghi: mỗi lần ghi là một lần xả cache trang public của tenant.
        if (event.sourceText().equals(current.get(sourceLang))) return;

        Map<String, String> merged = new HashMap<>(current);
        merged.put(sourceLang, event.sourceText());
        applyI18n(event, merged);
    }

    /**
     * Don sach ban dich cua mot field vua bi XOA.
     *
     * <p>Hai viec, deu bat buoc:
     * <ul>
     *   <li>Ghi i18n = map rong. Khong the de nguyen: {@code LocalizationHelper.pick}
     *       nay da chan raw rong nen trang public khong con hien ban cu, nhung cot van
     *       la rac se song lai neu sau nay co ai doc i18n truc tiep.</li>
     *   <li>Xoa hang {@code translation_reviews}. Khong xoa thi admin thay mot muc cho
     *       duyet cua noi dung khong con, va nut "dich bo sung" van ban lai event cho no.</li>
     * </ul>
     * {@code applyI18n} keo theo xa cache trang public — can, vi trang dang cache ban co text.</p>
     */
    private void clearI18n(TranslatableContentSavedEvent event) {
        applyI18n(event, Map.of());
        reviewRepository
                .findByEntityTypeAndEntityIdAndFieldName(
                        event.entityType(), event.entityId(), event.fieldName())
                .ifPresent(reviewRepository::delete);
        log.info("Xoa ban dich {}#{} field={} — noi dung goc da bi xoa",
                event.entityType(), event.entityId(), event.fieldName());
    }

    /**
     * Fallback chain de tim sourceLang:
     *   1. event.sourceLang (caller truyen explicit)
     *   2. Partner.sourceLang (canonical truth o tenant level)
     *   3. DEFAULT_SOURCE_LANG = "vi"
     *
     * WHY tach method? Logging duoc cap chinh xac neu fallback xay ra → ops debug
     * vi sao Azure dich sai huong.
     */
    private String resolveSourceLang(TranslatableContentSavedEvent event) {
        if (event.sourceLang() != null && !event.sourceLang().isBlank()) {
            return event.sourceLang();
        }
        if (event.partnerId() != null) {
            String fromPartner = partnerRepository.findById(event.partnerId())
                    .map(Partner::getSourceLang)
                    .filter(s -> s != null && !s.isBlank())
                    .orElse(null);
            if (fromPartner != null) {
                log.info("sourceLang resolved via Partner#{} = '{}' for {}#{}",
                        event.partnerId(), fromPartner, event.entityType(), event.entityId());
                return fromPartner;
            }
        }
        log.warn("sourceLang FALLBACK to '{}' for {}#{} (event.sourceLang=null, partner.sourceLang=null). "
                + "Verify Partner.sourceLang is set to avoid wrong-direction translation.",
                DEFAULT_SOURCE_LANG, event.entityType(), event.entityId());
        return DEFAULT_SOURCE_LANG;
    }

    /**
     * Route theo entityType + fieldName → repo dung → set field i18n tuong ung.
     *
     * WHY switch thay vi reflection?
     *   → Switch ro rang, type-safe, JIT inline tot. Reflection se kho debug + lo
     *     type-erasure cua Map.
     */
    /**
     * Ghi i18n vao entity RÔI xa cache trang public cua tenant.
     *
     * <p>WHY xa cache o day? Truoc kia pipeline dich ghi thang vao DB ma khong bao cho FE.
     * Luu noi dung thi service nghiep vu co goi xa cache, nhung ban dich chay BAT DONG BO
     * vai giay sau do — luc webhook da ban xong. Ket qua: ban dich nam trong DB nhung trang
     * public van phuc vu ban cu toi khi cache het han hoac tenant bam Luu lan nua. Loi nay
     * co san tu truoc, chi lo ro hon khi co nut "dich bo sung" va cong duyet, vi ca hai deu
     * ghi i18n SAU thoi diem luu.</p>
     *
     * <p>Dung ban GOP: mot lan luu trang landing sinh vai chuc su kien dich, moi cai goi mot
     * webhook la vo nghia vi cache xa theo tag ca tenant.</p>
     */
    private void applyI18n(TranslatableContentSavedEvent event, Map<String, String> i18n) {
        applyI18nInternal(event, i18n);
        revalidationService.invalidateByPartnerIdCoalesced(event.partnerId());
    }

    private void applyI18nInternal(TranslatableContentSavedEvent event, Map<String, String> i18n) {
        switch (event.entityType()) {
            case "partner" -> {
                Partner p = partnerRepository.findById(event.entityId()).orElse(null);
                if (p == null) { warnNotFound("Partner", event); return; }
                if ("introduction".equals(event.fieldName())) {
                    p.setIntroductionI18n(i18n);
                    partnerRepository.save(p);
                    logUpdated("introduction_i18n", "partner", event.entityId(), i18n.size());
                }
            }
            case "tenant_setting" -> {
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                switch (event.fieldName()) {
                    case "slogan" -> {
                        ts.setSloganI18n(i18n);
                        tenantSettingRepository.save(ts);
                        logUpdated("slogan_i18n", "tenant_setting", event.entityId(), i18n.size());
                    }
                    case "topBarText" -> {
                        ts.setTopBarTextI18n(i18n);
                        tenantSettingRepository.save(ts);
                        logUpdated("top_bar_text_i18n", "tenant_setting", event.entityId(), i18n.size());
                    }
                    case "topBarLinkLabel" -> {
                        ts.setTopBarLinkLabelI18n(i18n);
                        tenantSettingRepository.save(ts);
                        logUpdated("top_bar_link_label_i18n", "tenant_setting", event.entityId(), i18n.size());
                    }
                    default -> { }
                }
            }
            case "tenant_landing_copy" -> {
                // fieldName = dotted key (vd "flagship.map.heading"). Merge i18n vao
                // nested map landingCopyI18n[key], giu cac key khac nguyen ven.
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                Map<String, Map<String, String>> all = ts.getLandingCopyI18n() != null
                        ? new HashMap<>(ts.getLandingCopyI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                ts.setLandingCopyI18n(all);
                tenantSettingRepository.save(ts);
                logUpdated("landing_copy_i18n[" + event.fieldName() + "]",
                        "tenant_setting", event.entityId(), i18n.size());
            }
            case "tenant_nav_config" -> {
                // fieldName = "<navItemId>.label" hoac "<navItemId>.desc" (Pha D4) —
                // mirror tenant_landing_copy y het, chi khac ten cot dich.
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                Map<String, Map<String, String>> all = ts.getNavConfigI18n() != null
                        ? new HashMap<>(ts.getNavConfigI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                ts.setNavConfigI18n(all);
                tenantSettingRepository.save(ts);
                logUpdated("nav_config_i18n[" + event.fieldName() + "]",
                        "tenant_setting", event.entityId(), i18n.size());
            }
            case "tenant_content_blocks" -> {
                // fieldName = "<blockId>.label"/".body"/".caption" (Pha C1) — mirror tenant_nav_config.
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                Map<String, Map<String, String>> all = ts.getContentBlocksI18n() != null
                        ? new HashMap<>(ts.getContentBlocksI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                ts.setContentBlocksI18n(all);
                tenantSettingRepository.save(ts);
                logUpdated("content_blocks_i18n[" + event.fieldName() + "]",
                        "tenant_setting", event.entityId(), i18n.size());
            }
            case "tenant_legal_pages" -> {
                // fieldName = "<pageKey>.title"/".subtitle"/".badge" hoac
                // "<pageKey>.<sectionId>.header"/"<pageKey>.<sectionId>.i<index>" —
                // mirror tenant_content_blocks y het, chi khac ten cot dich.
                TenantSetting ts = tenantSettingRepository.findById(event.entityId()).orElse(null);
                if (ts == null) { warnNotFound("TenantSetting", event); return; }
                Map<String, Map<String, String>> all = ts.getLegalPagesI18n() != null
                        ? new HashMap<>(ts.getLegalPagesI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                ts.setLegalPagesI18n(all);
                tenantSettingRepository.save(ts);
                logUpdated("legal_pages_i18n[" + event.fieldName() + "]",
                        "tenant_setting", event.entityId(), i18n.size());
            }
            case "event" -> {
                // WHY partial UPDATE thay vi findById + setter + save?
                //   → Listener fan-out 2 thread cho title + description song song. Pattern
                //     load-modify-save-full-entity gay race: TX-A va TX-B cung load snapshot
                //     {title_i18n=null, desc_i18n=null} → moi TX set 1 field → save WHOLE
                //     entity → field con lai bi ghi de bang stale null.
                //   → Targeted UPDATE chi cham 1 cot. DB row-lock serialize 2 UPDATE nhung
                //     khong co data loss vi moi UPDATE chi touch column rieng.
                int rows = switch (event.fieldName()) {
                    case "title" -> eventRepository.updateTitleI18n(event.entityId(), i18n);
                    case "description" -> eventRepository.updateDescriptionI18n(event.entityId(), i18n);
                    case "ctaText" -> eventRepository.updateCtaTextI18n(event.entityId(), i18n);
                    case "tag" -> eventRepository.updateTagI18n(event.entityId(), i18n);
                    case "location" -> eventRepository.updateLocationI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on event", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Event", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "event", event.entityId(), i18n.size());
            }
            case "academic_program" -> {
                int rows = switch (event.fieldName()) {
                    case "name" -> programRepository.updateNameI18n(event.entityId(), i18n);
                    case "description" -> programRepository.updateDescriptionI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on academic_program", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AcademicProgram", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "academic_program", event.entityId(), i18n.size());
            }
            case "course" -> {
                // title + level use targeted updates because translation events run concurrently.
                int rows = switch (event.fieldName()) {
                    case "title" -> courseRepository.updateTitleI18n(event.entityId(), i18n);
                    case "level" -> courseRepository.updateLevelI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on course", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Course", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "course", event.entityId(), i18n.size());
            }
            case "course_data" -> {
                if (!"introduction".equals(event.fieldName())) {
                    CourseData cd = courseDataRepository.findByIdForTranslationUpdate(event.entityId()).orElse(null);
                    if (cd == null) { warnNotFound("CourseData", event); return; }
                    Map<String, Map<String, String>> all = cd.getExtraFieldsI18n() == null
                            ? new HashMap<>() : new HashMap<>(cd.getExtraFieldsI18n());
                    all.put(event.fieldName(), i18n);
                    cd.setExtraFieldsI18n(all);
                    courseDataRepository.save(cd);
                    logUpdated("extra_fields_i18n[" + event.fieldName() + "]", "course_data", event.entityId(), i18n.size());
                    return;
                }
                int rows = courseDataRepository.updateIntroductionI18n(event.entityId(), i18n);
                if (rows == 0) warnNotFound("CourseData", event);
                else if (rows > 0) logUpdated("introduction_i18n", "course_data", event.entityId(), i18n.size());
            }
            case "teacher" -> {
                int rows = switch (event.fieldName()) {
                    case "degree" -> teacherRepository.updateDegreeI18n(event.entityId(), i18n);
                    case "areaOfExpertise" -> teacherRepository.updateAreaOfExpertiseI18n(event.entityId(), i18n);
                    case "yearsOfExperience" -> teacherRepository.updateYearsOfExperienceI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on teacher", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Teacher", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "teacher", event.entityId(), i18n.size());
            }
            case "tenant_map_pin" -> {
                int rows = "customLabel".equals(event.fieldName())
                        ? tenantMapPinRepository.updateCustomLabelI18n(event.entityId(), i18n) : -1;
                if (rows == 0) warnNotFound("TenantMapPin", event);
                else if (rows > 0) logUpdated("custom_label_i18n", "tenant_map_pin", event.entityId(), i18n.size());
            }
            case "lesson" -> {
                // 3 field translatable → targeted UPDATE tránh race (như blog).
                int rows = switch (event.fieldName()) {
                    case "title" -> lessonRepository.updateTitleI18n(event.entityId(), i18n);
                    case "content" -> lessonRepository.updateContentI18n(event.entityId(), i18n);
                    case "description" -> lessonRepository.updateDescriptionI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on lesson", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Lesson", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "lesson", event.entityId(), i18n.size());
            }
            case "faq" -> {
                int rows = switch (event.fieldName()) {
                    case "question" -> faqRepository.updateQuestionI18n(event.entityId(), i18n);
                    case "answer" -> faqRepository.updateAnswerI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on faq", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Faq", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "faq", event.entityId(), i18n.size());
            }
            case "ai_suggested_question" -> {
                int rows = switch (event.fieldName()) {
                    case "question" -> aiSuggestedQuestionRepository.updateQuestionI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on ai_suggested_question", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AiSuggestedQuestion", event);
                else if (rows > 0) logUpdated("question_i18n", "ai_suggested_question", event.entityId(), i18n.size());
            }
            case "blog" -> {
                int rows = switch (event.fieldName()) {
                    case "title" -> blogPostRepository.updateTitleI18n(event.entityId(), i18n);
                    case "excerpt" -> blogPostRepository.updateExcerptI18n(event.entityId(), i18n);
                    case "content" -> blogPostRepository.updateContentI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on blog", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("BlogPost", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "blog", event.entityId(), i18n.size());
            }
            case "franchise_page" -> {
                int rows = switch (event.fieldName()) {
                    case "heroTitle" -> franchisePageRepository.updateHeroTitleI18n(event.entityId(), i18n);
                    case "heroSubtitle" -> franchisePageRepository.updateHeroSubtitleI18n(event.entityId(), i18n);
                    case "content" -> franchisePageRepository.updateContentI18n(event.entityId(), i18n);
                    case "ctaHeading" -> franchisePageRepository.updateCtaHeadingI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on franchise_page", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("FranchisePage", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "franchise_page", event.entityId(), i18n.size());
            }
            case "about_page" -> {
                // fieldName = composite "<blockId>.<field>". Merge vao nested map
                // blocksI18n[key], giu cac key khac nguyen ven (mirror tenant_landing_copy).
                AboutPage ap = aboutPageRepository.findById(event.entityId()).orElse(null);
                if (ap == null) { warnNotFound("AboutPage", event); return; }
                Map<String, Map<String, String>> all = ap.getBlocksI18n() != null
                        ? new HashMap<>(ap.getBlocksI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                ap.setBlocksI18n(all);
                aboutPageRepository.save(ap);
                logUpdated("blocks_i18n[" + event.fieldName() + "]",
                        "about_page", event.entityId(), i18n.size());
            }
            case "franchise_section" -> {
                // fieldName = composite "<itemId>.<field>" hoac "video.heading|body".
                // Merge vao sections_i18n (mirror about_page.blocks_i18n).
                FranchisePage fp = franchisePageRepository.findById(event.entityId()).orElse(null);
                if (fp == null) { warnNotFound("FranchisePage", event); return; }
                Map<String, Map<String, String>> all = fp.getSectionsI18n() != null
                        ? new HashMap<>(fp.getSectionsI18n())
                        : new HashMap<>();
                all.put(event.fieldName(), i18n);
                fp.setSectionsI18n(all);
                franchisePageRepository.save(fp);
                logUpdated("sections_i18n[" + event.fieldName() + "]",
                        "franchise_page", event.entityId(), i18n.size());
            }
            case "testimonial" -> {
                int rows = switch (event.fieldName()) {
                    case "customerRole" -> testimonialRepository.updateCustomerRoleI18n(event.entityId(), i18n);
                    case "content" -> testimonialRepository.updateContentI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on testimonial", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("Testimonial", event);
                else if (rows > 0) {
                    String col = "customerRole".equals(event.fieldName()) ? "customer_role_i18n" : "content_i18n";
                    logUpdated(col, "testimonial", event.entityId(), i18n.size());
                }
            }
            case "safetyPillar" -> {
                int rows = switch (event.fieldName()) {
                    case "title" -> safetyPillarRepository.updateTitleI18n(event.entityId(), i18n);
                    case "description" -> safetyPillarRepository.updateDescriptionI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on safetyPillar", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("SafetyPillar", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "safetyPillar", event.entityId(), i18n.size());
            }
            case "galleryImage" -> {
                int rows = switch (event.fieldName()) {
                    case "caption" -> galleryImageRepository.updateCaptionI18n(event.entityId(), i18n);
                    case "alt" -> galleryImageRepository.updateAltI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on galleryImage", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("GalleryImage", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "galleryImage", event.entityId(), i18n.size());
            }
            case "stat" -> {
                Stat st = statRepository.findById(event.entityId()).orElse(null);
                if (st == null) { warnNotFound("Stat", event); return; }
                if ("label".equals(event.fieldName())) {
                    st.setLabelI18n(i18n);
                    statRepository.save(st);
                    logUpdated("label_i18n", "stat", event.entityId(), i18n.size());
                }
            }
            case "center_key_config" -> {
                int rows = switch (event.fieldName()) {
                    case "marketingFeatures" -> centerKeyConfigRepository.updateMarketingFeaturesI18n(event.entityId(), i18n);
                    case "marketingName" -> centerKeyConfigRepository.updateMarketingNameI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on center_key_config", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("CenterKeyConfig", event);
                else if (rows > 0) {
                    String col = "marketingFeatures".equals(event.fieldName()) ? "marketing_features_i18n" : "marketing_name_i18n";
                    logUpdated(col, "center_key_config", event.entityId(), i18n.size());
                }
            }
            // Ví điểm (§7.16): mỗi bảng một cột tên. Ghi theo id; bản ghi đã xoá → 0 dòng.
            case "point_program", "point_topup_package", "point_catalog_item", "point_topup_campaign" -> {
                String expected = "point_program".equals(event.entityType()) ? "unitName" : "name";
                if (!expected.equals(event.fieldName())) {
                    log.warn("Unknown field '{}' on {}", event.fieldName(), event.entityType());
                    return;
                }
                int rows = switch (event.entityType()) {
                    case "point_program" -> pointProgramRepository.updateUnitNameI18n(event.entityId(), i18n);
                    case "point_topup_package" -> pointTopupPackageRepository.updateNameI18n(event.entityId(), i18n);
                    case "point_catalog_item" -> pointCatalogItemRepository.updateNameI18n(event.entityId(), i18n);
                    default -> pointTopupCampaignRepository.updateNameI18n(event.entityId(), i18n);
                };
                if (rows == 0) warnNotFound(event.entityType(), event);
                else logUpdated(expected + "_i18n", event.entityType(), event.entityId(), i18n.size());
            }
            case "subscription_plan" -> {
                SubscriptionPlan plan =
                    subscriptionPlanRepository.findById(event.entityId()).orElse(null);
                if (plan == null) { warnNotFound("SubscriptionPlan", event); return; }
                if ("features".equals(event.fieldName())) {
                    Map<String, List<String>> featuresI18n = new HashMap<>();
                    for (Map.Entry<String, String> entry : i18n.entrySet()) {
                        featuresI18n.put(entry.getKey(), Arrays.asList(entry.getValue().split("\n")));
                    }
                    plan.setFeaturesI18n(featuresI18n);
                    subscriptionPlanRepository.save(plan);
                    logUpdated("features_i18n", "subscription_plan", event.entityId(), i18n.size());
                }
            }
            case "academy_course" -> {
                int rows = switch (event.fieldName()) {
                    case "title" -> academyCourseRepository.updateTitleI18n(event.entityId(), i18n);
                    case "summary" -> academyCourseRepository.updateSummaryI18n(event.entityId(), i18n);
                    case "description" -> academyCourseRepository.updateDescriptionI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on academy_course", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AcademyCourse", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "academy_course", event.entityId(), i18n.size());
            }
            case "academy_module" -> {
                int rows = switch (event.fieldName()) {
                    case "title" -> academyModuleRepository.updateTitleI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on academy_module", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AcademyModule", event);
                else if (rows > 0) logUpdated("title_i18n", "academy_module", event.entityId(), i18n.size());
            }
            case "academy_lesson" -> {
                int rows = switch (event.fieldName()) {
                    case "title" -> academyLessonRepository.updateTitleI18n(event.entityId(), i18n);
                    case "contentHtml" -> academyLessonRepository.updateContentHtmlI18n(event.entityId(), i18n);
                    case "practiceLabel" -> academyLessonRepository.updatePracticeLabelI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on academy_lesson", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AcademyLesson", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "academy_lesson", event.entityId(), i18n.size());
            }
            case "academy_quiz_question" -> {
                // fieldName = "option.<key>" cho nội dung lựa chọn: merge vào MỘT khoá
                // con của options_i18n, giữ nguyên các lựa chọn khác (mirror about_page).
                // Tách khỏi nhánh switch bên dưới vì đây là ghi nested map, không phải
                // update một cột i18n phẳng.
                if (event.fieldName() != null && event.fieldName().startsWith(AcademyQuizQuestion.OPTION_FIELD_PREFIX)) {
                    int rows;
                    try {
                        rows = academyQuizQuestionRepository.mergeOptionI18n(
                                event.entityId(), event.fieldName(), objectMapper.writeValueAsString(i18n));
                    } catch (Exception exception) {
                        log.error("Cannot serialize/merge Academy option i18n for question #{} field={}",
                                event.entityId(), event.fieldName(), exception);
                        return;
                    }
                    if (rows == 0) { warnNotFound("AcademyQuizQuestion", event); return; }
                    logUpdated("options_i18n[" + event.fieldName() + "]",
                            "academy_quiz_question", event.entityId(), i18n.size());
                    return;
                }
                int rows = switch (event.fieldName()) {
                    case "question" -> academyQuizQuestionRepository.updateQuestionI18n(event.entityId(), i18n);
                    case "explanation" -> academyQuizQuestionRepository.updateExplanationI18n(event.entityId(), i18n);
                    default -> { log.warn("Unknown field '{}' on academy_quiz_question", event.fieldName()); yield -1; }
                };
                if (rows == 0) warnNotFound("AcademyQuizQuestion", event);
                else if (rows > 0) logUpdated(event.fieldName() + "_i18n", "academy_quiz_question", event.entityId(), i18n.size());
            }
            default -> log.warn("Unknown entityType '{}' in TranslatableContentSavedEvent",
                    event.entityType());
        }
    }

    /**
     * Lookup i18n map hien tai cua entity — dung cho TranslationReviewService khi
     * admin GET review detail hoac PATCH approve (can biet i18n cu de merge edit).
     *
     * WHY method static-style trong listener? Dat o day vi switch route da co san;
     * tach class moi se duplicate. Visibility package-private de service cung package
     * (impl) goi duoc.
     */
    public Map<String, String> readCurrentI18n(String entityType, Integer entityId, String fieldName) {
        return switch (entityType) {
            case "partner" -> partnerRepository.findById(entityId)
                    .filter(p -> "introduction".equals(fieldName))
                    .map(Partner::getIntroductionI18n).orElse(Map.of());
            case "tenant_setting" -> {
                TenantSetting ts = tenantSettingRepository.findById(entityId).orElse(null);
                Map<String, String> found = ts == null ? null : switch (fieldName) {
                    case "slogan" -> ts.getSloganI18n();
                    case "topBarText" -> ts.getTopBarTextI18n();
                    case "topBarLinkLabel" -> ts.getTopBarLinkLabelI18n();
                    default -> null;
                };
                yield found != null ? found : Map.of();
            }
            case "tenant_landing_copy" -> tenantSettingRepository.findById(entityId)
                    .map(ts -> ts.getLandingCopyI18n() != null ? ts.getLandingCopyI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "tenant_nav_config" -> tenantSettingRepository.findById(entityId)
                    .map(ts -> ts.getNavConfigI18n() != null ? ts.getNavConfigI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "tenant_content_blocks" -> tenantSettingRepository.findById(entityId)
                    .map(ts -> ts.getContentBlocksI18n() != null ? ts.getContentBlocksI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "tenant_legal_pages" -> tenantSettingRepository.findById(entityId)
                    .map(ts -> ts.getLegalPagesI18n() != null ? ts.getLegalPagesI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "about_page" -> aboutPageRepository.findById(entityId)
                    .map(ap -> ap.getBlocksI18n() != null ? ap.getBlocksI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "franchise_section" -> franchisePageRepository.findById(entityId)
                    .map(fp -> fp.getSectionsI18n() != null ? fp.getSectionsI18n().get(fieldName) : null)
                    .filter(java.util.Objects::nonNull)
                    .orElse(Map.of());
            case "event" -> eventRepository.findById(entityId).map(e -> switch (fieldName) {
                case "title" -> e.getTitleI18n();
                case "description" -> e.getDescriptionI18n();
                case "ctaText" -> e.getCtaTextI18n();
                case "tag" -> e.getTagI18n();
                case "location" -> e.getLocationI18n();
                default -> null;
            }).orElse(Map.of());
            case "academic_program" -> programRepository.findById(entityId).map(ap -> switch (fieldName) {
                case "name" -> ap.getNameI18n();
                case "description" -> ap.getDescriptionI18n();
                default -> null;
            }).orElse(Map.of());
            case "course" -> courseRepository.findById(entityId).map(c -> switch (fieldName) {
                case "title" -> c.getTitleI18n();
                case "level" -> c.getLevelI18n();
                default -> null;
            }).orElse(Map.of());
            case "course_data" -> courseDataRepository.findById(entityId).map(cd ->
                    "introduction".equals(fieldName) ? cd.getIntroductionI18n()
                            : cd.getExtraFieldsI18n() == null ? null : cd.getExtraFieldsI18n().get(fieldName)
            ).orElse(Map.of());
            case "teacher" -> teacherRepository.findById(entityId).map(t -> switch (fieldName) {
                case "degree" -> t.getDegreeI18n();
                case "areaOfExpertise" -> t.getAreaOfExpertiseI18n();
                case "yearsOfExperience" -> t.getYearsOfExperienceI18n();
                default -> null;
            }).orElse(Map.of());
            case "tenant_map_pin" -> tenantMapPinRepository.findById(entityId)
                    .filter(pin -> "customLabel".equals(fieldName))
                    .map(TenantMapPin::getCustomLabelI18n).orElse(Map.of());
            case "lesson" -> lessonRepository.findById(entityId).map(l -> switch (fieldName) {
                case "title" -> l.getTitleI18n();
                case "content" -> l.getContentI18n();
                case "description" -> l.getDescriptionI18n();
                default -> null;
            }).orElse(Map.of());
            case "faq" -> faqRepository.findById(entityId).map(f -> switch (fieldName) {
                case "question" -> f.getQuestionI18n();
                case "answer" -> f.getAnswerI18n();
                default -> null;
            }).orElse(Map.of());
            case "ai_suggested_question" -> aiSuggestedQuestionRepository.findById(entityId)
                    .filter(q -> "question".equals(fieldName))
                    .map(com.moovpark.moovparkbackend.models.AiSuggestedQuestion::getQuestionI18n)
                    .orElse(Map.of());
            case "academy_course" -> academyCourseRepository.findById(entityId).map(c -> switch (fieldName) {
                case "title" -> c.getTitleI18n();
                case "summary" -> c.getSummaryI18n();
                case "description" -> c.getDescriptionI18n();
                default -> null;
            }).orElse(Map.of());
            case "academy_module" -> academyModuleRepository.findById(entityId)
                    .filter(m -> "title".equals(fieldName))
                    .map(com.moovpark.moovparkbackend.models.AcademyModule::getTitleI18n)
                    .orElse(Map.of());
            case "academy_lesson" -> academyLessonRepository.findById(entityId).map(l -> switch (fieldName) {
                case "title" -> l.getTitleI18n();
                case "contentHtml" -> l.getContentHtmlI18n();
                case "practiceLabel" -> l.getPracticeLabelI18n();
                default -> null;
            }).orElse(Map.of());
            case "academy_quiz_question" -> academyQuizQuestionRepository.findById(entityId).map(q -> switch (fieldName) {
                case "question" -> q.getQuestionI18n();
                case "explanation" -> q.getExplanationI18n();
                // Thiếu nhánh này thì mọi lựa chọn bị coi là CHƯA từng dịch, và mỗi
                // lần lưu lại bộ câu hỏi sẽ gọi Azure lại từ đầu cho cả 6 ngôn ngữ.
                default -> fieldName != null && fieldName.startsWith(AcademyQuizQuestion.OPTION_FIELD_PREFIX) && q.getOptionsI18n() != null
                        ? q.getOptionsI18n().get(fieldName)
                        : null;
            }).orElse(Map.of());
            case "blog" -> blogPostRepository.findById(entityId).map(b -> switch (fieldName) {
                case "title" -> b.getTitleI18n();
                case "excerpt" -> b.getExcerptI18n();
                case "content" -> b.getContentI18n();
                default -> null;
            }).orElse(Map.of());
            case "franchise_page" -> franchisePageRepository.findById(entityId).map(fp -> switch (fieldName) {
                case "heroTitle" -> fp.getHeroTitleI18n();
                case "heroSubtitle" -> fp.getHeroSubtitleI18n();
                case "content" -> fp.getContentI18n();
                case "ctaHeading" -> fp.getCtaHeadingI18n();
                default -> null;
            }).orElse(Map.of());
            case "testimonial" -> testimonialRepository.findById(entityId).map(te -> switch (fieldName) {
                case "customerRole" -> te.getCustomerRoleI18n();
                case "content" -> te.getContentI18n();
                default -> null;
            }).orElse(Map.of());
            case "safetyPillar" -> safetyPillarRepository.findById(entityId).map(sp -> switch (fieldName) {
                case "title" -> sp.getTitleI18n();
                case "description" -> sp.getDescriptionI18n();
                default -> null;
            }).orElse(Map.of());
            case "galleryImage" -> galleryImageRepository.findById(entityId).map(gi -> switch (fieldName) {
                case "caption" -> gi.getCaptionI18n();
                case "alt" -> gi.getAltI18n();
                default -> null;
            }).orElse(Map.of());
            case "stat" -> statRepository.findById(entityId)
                    .filter(st -> "label".equals(fieldName))
                    .map(Stat::getLabelI18n).orElse(Map.of());
            case "center_key_config" -> centerKeyConfigRepository.findById(entityId).map(kc -> switch (fieldName) {
                case "marketingFeatures" -> kc.getMarketingFeaturesI18n();
                case "marketingName" -> kc.getMarketingNameI18n();
                default -> null;
            }).orElse(Map.of());
            case "point_program" -> pointProgramRepository.findById(entityId)
                    .filter(x -> "unitName".equals(fieldName)).map(x -> x.getUnitNameI18n()).orElse(Map.of());
            case "point_topup_package" -> pointTopupPackageRepository.findById(entityId)
                    .filter(x -> "name".equals(fieldName)).map(x -> x.getNameI18n()).orElse(Map.of());
            case "point_catalog_item" -> pointCatalogItemRepository.findById(entityId)
                    .filter(x -> "name".equals(fieldName)).map(x -> x.getNameI18n()).orElse(Map.of());
            case "point_topup_campaign" -> pointTopupCampaignRepository.findById(entityId)
                    .filter(x -> "name".equals(fieldName)).map(x -> x.getNameI18n()).orElse(Map.of());
            case "subscription_plan" -> subscriptionPlanRepository.findById(entityId)
                .filter(sp -> "features".equals(fieldName))
                .map(sp -> {
                    Map<String, String> res = new HashMap<>();
                    if (sp.getFeaturesI18n() != null) {
                        for (Map.Entry<String, List<String>> entry : sp.getFeaturesI18n().entrySet()) {
                            res.put(entry.getKey(), String.join("\n", entry.getValue()));
                        }
                    }
                    return res;
                }).orElse(Map.of());
            default -> Map.of();
        };
    }

    /**
     * Ghi de i18n map cua entity — dung khi admin approve voi cac edit. Khong fire event
     * lai (tranh loop dich). Khong update review row (caller TranslationReviewService quan ly).
     */
    // REQUIRES_NEW: nhiều repository con ghi bằng @Modifying(clearAutomatically = true), mà lệnh đó xoá persistence context của
    // transaction đang chạy. Gọi writeI18n nhiều lần trong MỘT transaction (duyệt hàng loạt) thì thay đổi chưa flush của các
    // entity ghi bằng save() (Partner, TenantSetting...) bị mất khi một field FAQ/Event ghi sau đó. Mỗi lần ghi một transaction
    // riêng (session riêng) thì không còn đụng nhau.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void writeI18n(String entityType, Integer entityId, String fieldName,
                          Map<String, String> i18n, Integer partnerId) {
        // Re-use applyI18n bang cach build event tam — i18n da co san, khong goi Azure.
        // partnerId PHAI truyen vao: duyet ban dich cung lam doi noi dung trang public nen
        // cung phai xa cache, ma o day khong co su kien that de lay partnerId ra.
        TranslatableContentSavedEvent fakeEvent = new TranslatableContentSavedEvent(
                entityType, entityId, fieldName, null, null, partnerId);
        applyI18n(fakeEvent, i18n);
    }

    private void warnNotFound(String entity, TranslatableContentSavedEvent ev) {
        log.warn("{} #{} not found when applying i18n field={}", entity, ev.entityId(), ev.fieldName());
    }

    private void logUpdated(String column, String entity, Integer id, int langs) {
        log.info("Updated {} for {} #{} ({} langs)", column, entity, id, langs);
    }
}
