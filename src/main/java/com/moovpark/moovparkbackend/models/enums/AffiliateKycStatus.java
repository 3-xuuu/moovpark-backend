package com.moovpark.moovparkbackend.models.enums;

/**
 * Trạng thái thẩm định hồ sơ affiliate — TÁCH KHỎI {@code status} (ACTIVE/
 * SUSPENDED/PENDING/REJECTED). {@code status} quyết định được giới thiệu
 * khách + ăn hoa hồng; kycStatus chỉ quyết định được CHI TIỀN (gate ở
 * AdminAffiliateController#markPayoutPaid). Gộp chung sẽ buộc chọn 1 trong 2:
 * chặn KOL kiếm tiền khi thiếu giấy tờ, hoặc chi tiền mù — tách ra thì KOL vẫn
 * chạy chương trình bình thường trong lúc bổ sung hồ sơ, chỉ riêng payout bị
 * khoá.
 */
public enum AffiliateKycStatus {
    NONE,
    SUBMITTED,
    VERIFIED,
    REJECTED
}
