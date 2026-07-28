package com.moovpark.moovparkbackend.models.enums;

/**
 * Vòng đời 1 dòng affiliate_commissions.
 *
 * HOLD → APPROVED → PAID là đường đi bình thường. REJECTED khi admin từ chối
 * (vd phát hiện gian lận trước duyệt). CLAWBACK giữ chỗ cho trường hợp hoàn
 * tiền/chargeback ngân hàng cưỡng chế — hiện tại subscription KHÔNG hỗ trợ
 * hoàn tiền chủ động nên trạng thái này chưa có luồng kích hoạt ở P1.
 */
public enum AffiliateCommissionStatus {
    HOLD,
    APPROVED,
    PAID,
    REJECTED,
    CLAWBACK
}
