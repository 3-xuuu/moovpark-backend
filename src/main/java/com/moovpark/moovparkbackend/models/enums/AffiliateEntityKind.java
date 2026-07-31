package com.moovpark.moovparkbackend.models.enums;

/**
 * Tư cách pháp lý của 1 affiliate — TRỤC ĐỘC LẬP với {@link AffiliateReferrerType}.
 * referrerType trả lời "chủ thể này là ai trong hệ thống" (PARTNER/INVESTMENT/
 * STANDALONE), entityKind trả lời "tư cách pháp lý gì" — 1 Partner vẫn có thể
 * là công ty, 1 STANDALONE vẫn có thể là agency. Quyết định bộ field pháp lý
 * nào bắt buộc (xem AffiliateAccount) và mức khấu trừ thuế gợi ý mặc định.
 */
public enum AffiliateEntityKind {
    INDIVIDUAL,
    ORGANIZATION
}
