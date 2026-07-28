package com.moovpark.moovparkbackend.services.affiliate;

/**
 * Domain event — 1 dòng affiliate_commissions chuyển HOLD → APPROVED.
 * Mang commissionId thay vì entity (xem SubscriptionPaidEvent — lý do giống hệt:
 * AFTER_COMMIT listener re-load fresh state, tránh LazyInitializationException).
 */
public record AffiliateCommissionApprovedEvent(Long commissionId) {}
