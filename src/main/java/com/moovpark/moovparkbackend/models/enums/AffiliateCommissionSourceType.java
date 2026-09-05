package com.moovpark.moovparkbackend.models.enums;

/** Nguồn phát sinh 1 dòng affiliate_commissions — quyết định cách tính base_amount. */
public enum AffiliateCommissionSourceType {
    /** invoice_subscriptions.id — hoá đơn Professional PAID. period luôn NULL. */
    SAAS_INVOICE,
    /** royalty_periods.id (P4/P5) — royalty tháng đã COLLECTED. period = 'YYYY-MM'. */
    FRANCHISE_ROYALTY,
    /**
     * Dòng do SYSTEM_ADMIN tạo tay — thưởng, bù dòng bị từ chối nhầm, hoặc
     * CLAWBACK (số âm) khi khách được hoàn tiền/chargeback sau lúc đã chi.
     *
     * <p>source_ref_id/referral_id NULL (không đến từ invoice/royalty nào),
     * base_amount = 0 và commission_percent = 0 vì số tiền do người nhập quyết
     * định trực tiếp, không suy ra từ tỷ lệ nào. Bị LOẠI khỏi unique index
     * chống-ghi-trùng của accrual tự động — xem migration V20260905_13.</p>
     */
    MANUAL_ADJUSTMENT
}
