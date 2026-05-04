package com.moovpark.moovparkbackend.dto.request;

import java.util.Map;

/**
 * Body PATCH /api/translation-reviews/{id}.
 *
 * @param i18n   Full map lang code → text. Admin sua text trong tung lang roi submit.
 *               Service se ghi de toan bo entity.xxx_i18n bang map nay → status=APPROVED.
 *
 * WHY full map thay vi partial diff?
 *   → Don gian, idempotent. Admin sua 2 lang nhung gui ca 6 → server khong can merge
 *     phuc tap. FE state da co full map (load tu GET detail) → submit lai chi viec.
 */
public record UpdateTranslationReviewRequest(
        Map<String, String> i18n
) {}
