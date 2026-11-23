package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.TranslationStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.TranslatableContentSavedEvent;
import com.moovpark.moovparkbackend.services.TranslationService;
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
 * Listener bat su kien {@link TranslatableContentSavedEvent} → goi Azure dich sang cac
 * ngon ngu TENANT DA BAT → cap nhat field i18n tuong ung → upsert TranslationReview row
 * cho admin xem va sua.
 *
 * <p>Danh sach ngon ngu dich KHONG con la hang so toan cuc: no do
 * {@link TenantLanguageService} quyet dinh theo tung tenant. Neu tenant bat cong duyet
 * thi ban dich khong ghi thang vao entity ma nam o {@code TranslationReview.draftI18n}
 * cho duyet. Xem docs/TRANSLATION_OPT_IN_PLAN.md.</p>
 *
 * WHY @Async?
 *   → Translate ~300ms-1s. Save flow se cham + giu transaction lau. Xu ly o
 *     thread pool rieng giup save tra ve cho client ngay, i18n cache eventually
 *     consistent.
 *
 * WHY @Transactional rieng?
 *   → Async chay ngoai transaction goc. Update i18n + insert review row can
 *     transaction moi de persist. readOnly=false vi co write.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TranslationListener {

    /** Default source lang khi resolve toan bo chain ra null. Moovpark home market = VN. */
    private static final String DEFAULT_SOURCE_LANG = "vi";

    private final TranslationService translationService;
    private final TenantLanguageService tenantLanguageService;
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
     * WHY @TransactionalEventListener(AFTER_COMMIT)?
     *   → Caller publishEvent trong @Transactional method. Neu fire ngay (default
     *     EventListener), listener chay truoc khi outer tx commit → doc tu DB se
     *     thay state cu. AFTER_COMMIT dam bao listener chi chay sau khi save thanh cong.
     *   → Ket hop voi @Async → fire-after-commit, run-on-separate-thread.
     *
     * WHY Propagation.REQUIRES_NEW?
     *   → Spring bat buoc: @TransactionalEventListener fire SAU khi tx goc da commit
     *     → khong con tx active → @Transactional default (REQUIRED) khong co gi de
     *     join. REQUIRES_NEW khoi tao tx moi cho moi event → save i18n bang tx
     *     rieng, isolated voi tx goc.
     */
    @Async("translationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onContentSaved(TranslatableContentSavedEvent event) {
        if (event.sourceText() == null || event.sourceText().isBlank()) {
            // Ban goc rong = tenant vua XOA noi dung → khong dich, nhung PHAI don rac:
            // cot i18n con giu ban dich cu va hang review con tro vao noi dung khong
            // ton tai. Truoc day chi return → Announcement bar xoa xong van hien mai
            // vi LocalizationHelper.pick doc i18n truoc raw.
            clearI18n(event);
            return;
        }

        // Fallback chain: explicit event.sourceLang → resolve qua Partner.sourceLang → "vi".
        // WHY them step Partner lookup? Truoc kia caller co the truyen null → silent fallback "vi".
        // Tenant nhap tieng Anh quen set sourceLang → Azure dich sai. Resolve qua partnerId
        // dam bao Partner.sourceLang la canonical truth, fallback "vi" chi ap dung khi
        // partner cung null (which mean DB chua migrate).
        String fromLang = resolveSourceLang(event);

        // Academy la noi dung he thong dung chung cho Academy UI, nen phai dich du
        // moi ngon ngu giao dien. Cac entity tenant van ton trong cau hinh opt-in
        // rieng de khong phat sinh chi phi dich cho thi truong ho khong su dung.
        List<String> toLangs = event.entityType().startsWith("academy_")
                ? LanguageResolver.supportedLangs().stream()
                        .filter(lang -> !lang.equalsIgnoreCase(fromLang))
                        .toList()
                : tenantLanguageService.targetLangsFor(event.partnerId(), fromLang);

        if (toLangs.isEmpty()) {
            // Tenant chi bat dung ngon ngu nguon → khong co gi de dich. Van ghi i18n
            // source-only de FE doc dong nhat, va KHONG tao hang review (khong co gi duyet).
            log.debug("Skip translate — tenant partner#{} khong bat ngon ngu dich nao ngoai '{}' ({}#{})",
                    event.partnerId(), fromLang, event.entityType(), event.entityId());
            applyI18n(event, Map.of(fromLang, event.sourceText()));
            return;
        }

        // Hang review cu (neu co) giu snapshot source text luc dich lan truoc → dung de biet
        // ban goc CO doi hay khong.
        TranslationReview existing = reviewRepository
                .findByEntityTypeAndEntityIdAndFieldName(
                        event.entityType(), event.entityId(), event.fieldName())
                .orElse(null);

        // Neu ban goc KHONG doi thi chi can dich cac ngon ngu CON THIEU.
        //
        // WHY? Hai kich ban rat hay xay ra deu dang phi tien:
        //   1. Tenant vua bat them 1 ngon ngu → "dich bo sung" khong nen dich lai ca 6 thu
        //      tieng da co.
        //   2. Admin bam Luu ma khong sua gi (hoac sua field khac cung form) → truoc day
        //      van goi Azure day du.
        // Ban goc DOI thi moi ban dich cu deu lac hau → phai dich lai tat ca.
        boolean sourceUnchanged = existing != null
                && event.sourceText().equals(existing.getSourceText());
        List<String> langsToTranslate = toLangs;
        if (sourceUnchanged) {
            Map<String, String> alreadyHave = new HashMap<>(
                    readCurrentI18n(event.entityType(), event.entityId(), event.fieldName()));
            if (existing.getDraftI18n() != null) {
                // Ban nhap cho duyet cung tinh la "da dich roi" — dich lai chi tao ban nhap
                // y het, ton tien va lam admin phai duyet hai lan.
                alreadyHave.putAll(existing.getDraftI18n());
            }
            langsToTranslate = toLangs.stream()
                    .filter(l -> {
                        String v = alreadyHave.get(l);
                        return v == null || v.isBlank();
                    })
                    .toList();

            if (langsToTranslate.isEmpty()) {
                log.debug("Skip translate — {}#{} field={} da du ban dich cho {} ngon ngu, source khong doi",
                        event.entityType(), event.entityId(), event.fieldName(), toLangs.size());
                return;
            }
            log.info("Dich bo sung {}/{} ngon ngu con thieu cho {}#{} field={}",
                    langsToTranslate.size(), toLangs.size(),
                    event.entityType(), event.entityId(), event.fieldName());
        }

        Map<String, String> translations = translationService.translateToMany(
                event.sourceText(), fromLang, langsToTranslate);

        if (sourceUnchanged && !translations.isEmpty()) {
            // Dich bo sung: gop vao ban DANG co thay vi ghi de, kẻo cac ngon ngu khac
            // (gom ca ban admin da sua tay) bi xoa sach.
            Map<String, String> merged = new HashMap<>(
                    readCurrentI18n(event.entityType(), event.entityId(), event.fieldName()));
            if (existing.getDraftI18n() != null) merged.putAll(existing.getDraftI18n());
            merged.putAll(translations);
            merged.put(fromLang, event.sourceText());

            if (tenantLanguageService.requiresApproval(event.partnerId())) {
                upsertReview(event, fromLang, TranslationStatus.NEEDS_REVIEW, merged);
            } else {
                applyI18n(event, merged);
                upsertReview(event, fromLang, TranslationStatus.NEEDS_REVIEW, null);
            }
            return;
        }

        if (translations.isEmpty()) {
            log.warn("Translate returned empty for {}#{} field={} — fallback to source-only i18n + review FAILED",
                    event.entityType(), event.entityId(), event.fieldName());
            // WHY van applyI18n voi source-only thay vi return som?
            //   → Truoc kia: Azure loi/chua cau hinh key → return → field i18n KHONG
            //     update → admin edit "tang hinh" (FE uu tien i18n[locale], van doc
            //     ban cu/seed). Ghi it nhat {sourceLang: sourceText} → noi dung vua
            //     sua hien o source lang, cac lang khac FE fallback ve raw field.
            //   → Van upsert review FAILED de admin retry dich sau.
            applyI18n(event, Map.of(fromLang, event.sourceText()));
            upsertReview(event, fromLang, TranslationStatus.FAILED, null);
            return;
        }

        // Bao gom source lang vao map i18n → FE doc 1 cach dong nhat
        // (khong can fallback "neu lang == sourceLang lay raw field").
        Map<String, String> i18n = new HashMap<>(translations);
        i18n.put(fromLang, event.sourceText());

        if (tenantLanguageService.requiresApproval(event.partnerId())) {
            // Cong duyet BAT: ban dich may la BAN NHAP, chua duoc xuat ban.
            //
            // WHY van ghi {sourceLang: sourceText} vao entity?
            //   → Ban goc vua sua PHAI hien dung ngay lap tuc; no khong phai ban dich nen
            //     khong can duyet. Cac ngon ngu khac roi vao fallback san co cua
            //     LocalizationHelper.pick (i18n[sourceLang] → sourceText) nen hien ban goc,
            //     khong bao gio trang trang.
            //
            // WHY khong dung merge de "ghi de" ban da duyet truoc do?
            //   → Quyet dinh da chot: ban dich CU DA DUYET van hien thi cho toi khi duyet
            //     ban moi. applyI18n ghi de ca cot nen o day chi ghi khi entity CHUA co gi
            //     cho ngon ngu nguon; xem mergeSourceOnly().
            mergeSourceOnly(event, fromLang);
            upsertReview(event, fromLang, TranslationStatus.NEEDS_REVIEW, i18n);
            return;
        }

        applyI18n(event, i18n);

        // Sau khi i18n cache da save thanh cong, upsert review row → admin co the
        // vao /admin/translation-review xem va sua.
        // WHY upsert sau applyI18n? Neu applyI18n fail (entity da bi xoa) → khong tao
        // review row "mo coi". Order matter.
        upsertReview(event, fromLang, TranslationStatus.NEEDS_REVIEW, null);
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
     * Cap nhat RIENG ban goc vao i18n cua entity, giu nguyen moi ngon ngu da duyet truoc do.
     *
     * <p>Dung khi tenant bat cong duyet: sua noi dung goc phai thay ngay, nhung ban dich cu
     * (da duyet) khong duoc bien mat chi vi co ban nhap moi dang cho.</p>
     */
    private void mergeSourceOnly(TranslatableContentSavedEvent event, String sourceLang) {
        Map<String, String> current = readCurrentI18n(
                event.entityType(), event.entityId(), event.fieldName());
        Map<String, String> merged = new HashMap<>(current == null ? Map.of() : current);
        merged.put(sourceLang, event.sourceText());
        applyI18n(event, merged);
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
     * Upsert TranslationReview row.
     *
     * WHY upsert thay vi chi insert?
     *   → Listener co the chay nhieu lan cho cung 1 (entity, field) khi admin sua source
     *     repeated. Insert moi lan → bloat queue. Upsert giu 1 row, reset status ve
     *     NEEDS_REVIEW, clear reviewed_at/by → admin co the review lai bang dich moi.
     */
    private void upsertReview(TranslatableContentSavedEvent event, String resolvedLang,
                              TranslationStatus status, Map<String, String> draftI18n) {
        TranslationReview row = reviewRepository
                .findByEntityTypeAndEntityIdAndFieldName(
                        event.entityType(), event.entityId(), event.fieldName())
                .orElseGet(() -> TranslationReview.builder()
                        .entityType(event.entityType())
                        .entityId(event.entityId())
                        .fieldName(event.fieldName())
                        .build());

        row.setPartnerId(event.partnerId());
        row.setSourceLang(resolvedLang);
        row.setSourceText(event.sourceText());
        row.setStatus(status);
        // draftI18n != null ↔ tenant bat cong duyet. Ghi de ban nhap cu: ban nhap dung voi
        // source text moi nhat, ban nhap truoc do da lac hau.
        row.setDraftI18n(draftI18n);
        // Reset review state — dich moi → admin can review lai.
        row.setReviewedAt(null);
        row.setReviewedBy(null);
        // A system re-save (no signed-in user) must not erase who originally submitted the text.
        if (event.submittedByUserId() != null) {
            row.setSubmittedByUserId(event.submittedByUserId());
        }

        reviewRepository.save(row);
        log.info("TranslationReview upsert {}#{} field={} status={} draft={}",
                event.entityType(), event.entityId(), event.fieldName(), status,
                draftI18n == null ? "none" : draftI18n.size() + " langs");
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
