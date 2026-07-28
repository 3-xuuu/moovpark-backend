package com.moovpark.moovparkbackend.models.enums;

/**
 * Loại chủ thể đứng sau 1 {@code affiliate_accounts} row.
 *
 * P1 chỉ wire PARTNER (Center/Complex giới thiệu nhau qua subscription).
 * INVESTMENT/STANDALONE giữ chỗ cho affiliate là nhà đầu tư portal hoặc cá
 * nhân không gắn tenant nào — tránh phải migrate lại schema khi mở rộng.
 */
public enum AffiliateReferrerType {
    PARTNER,
    INVESTMENT,
    STANDALONE
}
