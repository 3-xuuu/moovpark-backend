package com.moovpark.moovparkbackend.services;

/**
 * Domain event — phat hanh khi 1 field translatable cua tenant duoc save.
 *
 * WHY dung Spring ApplicationEvent thay vi goi truc tiep TranslationService trong service?
 *   → Tach concern: PartnerService chi lo persist, khong can biet co translate hay khong.
 *     Sau co the them listener moi (search index, ML embedding) ma khong sua PartnerService.
 *   → @Async listener khong block save flow (Azure latency ~300ms × N field).
 *   → Khi Azure down, save van thanh cong; chi i18n tre — graceful degradation.
 *
 * @param entityType  ten entity ("partner" | "tenant_setting" | "event" | "faq" | ...).
 *                    De listener route den repo dung va luu vao TranslationReview.
 * @param entityId    primary key.
 * @param fieldName   ten field source ("introduction" | "slogan" | "title" | ...).
 *                    Listener biet column nao update i18n tuong ung.
 * @param sourceText  noi dung nguon vua duoc save.
 * @param sourceLang  lang code nguon (vi/en/zh/th/id/ms). Null → listener resolve qua
 *                    partnerId fallback chain → "vi".
 * @param partnerId   tenant chu — denorm cho TranslationReview.partner_id de FE filter
 *                    "review cua tenant X" qua 1 query. Cung lam fallback chain de resolve
 *                    sourceLang khi null (Partner.sourceLang la canonical truth).
 */
public record TranslatableContentSavedEvent(
        String entityType,
        Integer entityId,
        String fieldName,
        String sourceText,
        String sourceLang,
        Integer partnerId,
        Integer submittedByUserId
) {

    /**
     * WHY the submitter is captured HERE, in the constructor, instead of passing it through ~40 publish sites:
     * events are built on the request thread inside the save call, where the SecurityContext is still the user who
     * pressed Save. The listener runs @Async on another thread with an empty context, so this is the last moment the
     * identity is knowable. Jobs/system saves have no authenticated {@link User}, giving null (owner-only notice).
     */
    public TranslatableContentSavedEvent(String entityType, Integer entityId, String fieldName,
                                         String sourceText, String sourceLang, Integer partnerId) {
        this(entityType, entityId, fieldName, sourceText, sourceLang, partnerId, currentUserId());
    }

    private static Integer currentUserId() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof com.moovpark.moovparkbackend.models.User user
                ? user.getId() : null;
    }
}
