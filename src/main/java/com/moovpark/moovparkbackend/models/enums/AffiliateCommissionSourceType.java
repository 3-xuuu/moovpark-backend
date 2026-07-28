package com.moovpark.moovparkbackend.models.enums;

/** Nguồn phát sinh 1 dòng affiliate_commissions — quyết định cách tính base_amount. */
public enum AffiliateCommissionSourceType {
    /** invoice_subscriptions.id — hoá đơn Professional PAID. period luôn NULL. */
    SAAS_INVOICE,
    /** royalty_periods.id (P4/P5) — royalty tháng đã COLLECTED. period = 'YYYY-MM'. */
    FRANCHISE_ROYALTY
}
