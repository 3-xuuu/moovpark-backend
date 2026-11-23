package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.models.RoyaltyPeriod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * RoyaltyService — đối soát % phí nền tảng MoovPark thu của Complex/Center
 * Hyper License hàng tháng. Nguồn duy nhất tính {@code platform_fee_rules}
 * cho CẢ 2 nơi từng hardcode riêng ({@code RevenueLedgerServiceImpl},
 * {@code StatisticsServiceImpl}) — xem {@link #resolveFeeRate}.
 */
public interface RoyaltyService {

    /**
     * Tỷ lệ % phí hiệu lực tại {@code at} cho {@code partnerId}. Ưu tiên rule
     * riêng partner → rule mặc định (partnerId null) → fallback hằng số 5%
     * nếu DB trống hoàn toàn (giữ hành vi cũ, không phá vỡ dashboard hiện có).
     */
    BigDecimal resolveFeeRate(Integer partnerId, LocalDateTime at);

    /**
     * Lấy (hoặc tạo) kỳ đối soát DRAFT cho partner+tháng. Nếu đang DRAFT, TÍNH
     * LẠI gross_snapshot/fee_amount từ revenue_ledger + adjustments hiện có
     * (doanh thu trong tháng có thể còn phát sinh). CLOSED/COLLECTED trả
     * nguyên snapshot đã đóng băng, không tính lại.
     *
     * @param period định dạng "YYYY-MM"
     */
    RoyaltyPeriod getOrRefreshDraft(Integer partnerId, String period);

    /** Thêm bút toán điều chỉnh — chỉ khi period còn DRAFT. */
    RoyaltyPeriod addAdjustment(Long periodId, long amount, String reason, Integer adminUserId);

    /** Chốt sổ: DRAFT → CLOSED. Tính lại lần cuối rồi đóng băng snapshot. */
    RoyaltyPeriod closePeriod(Long periodId, Integer adminUserId);

    /**
     * Mở lại kỳ CLOSED về DRAFT (TC-E-14) và tính lại. Chỉ khi chưa COLLECTED: sau khi thu tiền,
     * hoa hồng affiliate đã sinh nên sửa phải làm ở kỳ sau. Bắt buộc có lý do; before/after được ghi
     * vào audit log của request.
     */
    RoyaltyPeriod reopenPeriod(Long periodId, String reason, Integer adminUserId);

    /**
     * Xác nhận đã thu tiền royalty thật: CLOSED → COLLECTED. Kích hoạt
     * AffiliateService.accrueRoyalty ngay trong CÙNG transaction (đúng nguyên
     * tắc "chỉ COLLECTED mới sinh hoa hồng").
     */
    RoyaltyPeriod markCollected(Long periodId, String proofUrl);
}
