package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Container DTO cho cac response cua Revenue API (tách khoi StatisticsResponses
 * legacy — StatisticsResponses query truc tiep Invoice/MoovPassKey, RevenueResponses
 * query revenue_ledger).
 *
 * <p><b>WHY tach file rieng:</b> 2 nguon doanh thu (Statistics legacy vs Ledger)
 * co lifecycle khac nhau. Khi deprecate /api/statistics/center/revenue trong
 * tuong lai chi can xoa file cu, khong dong vao Revenue DTO.
 */
public final class RevenueResponses {

    private RevenueResponses() {}

    /**
     * Roll-up summary cho 1 tenant (Complex hoac Zone) trong time range.
     * <p>
     * Net = phan tenant THUC SU giu sau commission split:
     *   - Complex scope -> sum(complex_net).
     *   - Zone scope    -> sum(zone_net).
     * <p>
     * Gross = tong dong tien gross qua tenant (truoc commission split).
     */
    public record PartnerRevenueSummary(
            LocalDate from,
            LocalDate to,
            /** "COMPLEX" hoac "ZONE" — quyet dinh ngu nghia cua netTotal. */
            String scope,
            /** ID tenant (complex_id neu scope=COMPLEX, zone_id neu scope=ZONE). */
            Integer tenantId,
            String tenantName,
            /** Tong gross trong range — co the AM neu reversal vuot fee moi. */
            BigDecimal grossTotal,
            /** Phan tenant giu lai sau COMMISSION split (sum complex_net hoac zone_net). */
            BigDecimal netTotal,
            /**
             * Phi nen tang MoovPark thu — KHAC commission split o tren.
             * CHI COMPLEX chiu 5% (theo type, KHONG theo scope: CENTER cung co scope=COMPLEX
             * vi parentId=null, nhung CENTER mua goi → fee=0). ZONE → 0.
             */
            BigDecimal platformFeeRate,
            /** platformFee = grossTotal * platformFeeRate. */
            BigDecimal platformFee,
            /** Doanh thu thuc giu lai sau phi nen tang = grossTotal - platformFee. */
            BigDecimal netAfterPlatformFee,
            /** Break-down theo source_type. */
            List<SourceBreakdown> breakdown,
            /** Daily trend cho bieu do (length = so ngay trong range, co the rong). */
            List<DailyPoint> dailyTrend,
            String currencyCode
    ) {}

    /**
     * 1 dong breakdown — mot loai dong tien (REGISTRATION_FEE / MOOVPASS_STANDALONE /
     * REGISTRATION_REVERSAL).
     *
     * @param sourceType enum string cua RevenueSourceType
     * @param gross      tong gross_amount cua entries thuoc loai nay (co the AM voi REVERSAL)
     * @param net        tong net (complex hoac zone net tuy scope)
     * @param entryCount so entry trong range — dung de hien thi badge "12 transactions"
     */
    public record SourceBreakdown(
            String sourceType,
            BigDecimal gross,
            BigDecimal net,
            long entryCount
    ) {}

    /** 1 diem tren bieu do daily trend. */
    public record DailyPoint(LocalDate date, BigDecimal net) {}
}
