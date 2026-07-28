package com.moovpark.moovparkbackend.services.affiliate;

/** Domain event — 1 affiliate_payouts chuyển DRAFT → PAID (đã chi tiền thật). */
public record AffiliatePayoutPaidEvent(Long payoutId) {}
