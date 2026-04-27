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
 * @param entityType  ten entity ("partner" | "tenant_setting"). De listener route den repo dung.
 * @param entityId    primary key.
 * @param fieldName   ten field source ("introduction" | "slogan"). Listener biet column nao
 *                    update i18n tuong ung.
 * @param sourceText  noi dung nguon vua duoc save.
 * @param sourceLang  lang code nguon. Null → listener default "vi".
 */
public record TranslatableContentSavedEvent(
        String entityType,
        Integer entityId,
        String fieldName,
        String sourceText,
        String sourceLang
) {
}
