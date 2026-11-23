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
    /**
     * Additive multi-currency reader. Existing single-currency summary stays
     * unchanged; this endpoint never converts FX and keeps NULL as its own group
     * so unknown evidence cannot disappear into a total.
     */
    public record PartnerRevenueCurrencyGroups(
            LocalDate from,
            LocalDate to,
            String scope,
            Integer tenantId,
            String tenantName,
            List<PartnerRevenueCurrencyGroup> groups
    ) {}

    /**
     * @param currencyCode null means unknown currency; the caller must reconcile
     *                     evidence and must not render it as zero.
     * @param reviewRequired true for the NULL group or any non-ISO label.
     */
    public record PartnerRevenueCurrencyGroup(
            String currencyCode,
            BigDecimal grossTotal,
            BigDecimal netTotal,
            long entryCount,
            boolean reviewRequired
    ) {}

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
            /**
             * Break-down theo TUNG PARTNER (chieu khac voi {@code breakdown} theo source).
             * <p>
             * Chi co y nghia o scope=COMPLEX: moi Zone con la 1 dong, cong them 1 dong
             * "root" cho doanh thu truc tiep cua Complex (MoovPass standalone/top-up
             * do chinh Complex phat hanh, zone_id NULL). Scope=ZONE -> list rong (Zone
             * khong co partner con).
             */
            List<PartnerBreakdown> partnerBreakdown,
            /** Daily trend cho bieu do (length = so ngay trong range, co the rong). */
            List<DailyPoint> dailyTrend,
            String currencyCode,
            /**
             * L5 — tien do chi nhanh ban dang nam o dau. Scope=COMPLEX: 1 dong / chi nhanh
             * co doanh thu trong range. Scope=ZONE: 1 dong cho chinh chi nhanh (rong neu
             * chua thu gi).
             */
            List<CustodyRow> custody,
            /**
             * P3 (§5.1) — phần ROOT TỰ BÁN trong range, tách theo nguồn: tab "Bán tại tổ hợp"
             * của trang Doanh thu. Đây là {@code zone_id IS NULL} — vé cổng, MoovPass bán lẻ,
             * sự kiện toàn khu (§2.4 phương án A). Scope=ZONE → rỗng (chi nhánh không có
             * khái niệm "root tự bán"); CENTER thường cũng thường rỗng vì không tự bán gì.
             */
            List<SourceBreakdown> rootOwnSales
    ) {}

    /**
     * L5 — tien 1 chi nhanh BAN, chia theo noi dang GIU. Loai reversal (huy khong
     * dong nghia hoan tien, tien van nam o node giu).
     * C12/A11-04 includes verified REFUNDED_OUTSIDE payouts as signed custody reductions.
     *
     * @param collected    tong tien chi nhanh ban trong range = 3 cot sau cong lai
     * @param heldByBranch vao STK/cong/quay cua chinh chi nhanh
     * @param heldByRoot   vao STK/cong/quay cua root → root dang giu ho (nen doi soat P3)
     * @param unknown      chua ghi noi giu (du lieu truoc V7)
     */
    public record CustodyRow(
            Integer branchId,
            String branchName,
            BigDecimal collected,
            BigDecimal heldByBranch,
            BigDecimal heldByRoot,
            BigDecimal unknown,
            /** Unclassified cash rows exist in this period; the page still renders but must be reconciled. */
            boolean reviewRequired
    ) {}

    /**
     * 1 dong breakdown theo partner — dung cho bang "Partner Breakdown" o trang
     * /admin/revenue. Tong hop tu revenue_ledger, LOAI reversal (he thong hien
     * tai khong xu ly hoan tien).
     *
     * @param partnerId   id Zone (hoac id Complex root khi {@code isRoot}=true)
     * @param partnerName ten hien thi
     * @param isRoot      true = doanh thu truc tiep cua Complex root (MoovPass), false = Zone con
     * @param revenue     tong gross chay qua partner nay trong range (>= 0)
     * @param entryCount  so entry ledger thuoc partner nay
     * @param contributionPercentage % dong gop tren tong revenue tat ca partner (1 chu so thap phan)
     */
    public record PartnerBreakdown(
            Integer partnerId,
            String partnerName,
            boolean isRoot,
            BigDecimal revenue,
            long entryCount,
            double contributionPercentage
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

    /**
     * 1 diem tren bieu do daily trend.
     * @param net   net theo scope (complex_net hoac zone_net) — widget dung basis net.
     * @param gross tong gross trong ngay — trang /admin/revenue ve theo gross cho
     *              dong bo voi KPI + breakdown.
     */
    public record DailyPoint(LocalDate date, BigDecimal net, BigDecimal gross) {}

    /** TC-E-13: one read-only ledger row. A DTO on purpose: the entity carries nets, custodian and notes callers must not see. */
    public record LedgerRowView(
            Integer id,
            java.time.LocalDateTime date,
            String sourceType,
            BigDecimal amount,
            String currencyCode,
            Integer partnerId,
            String reference
    ) {}

    public record LedgerPage(java.util.List<LedgerRowView> items, int page, int size, long totalElements, int totalPages) {}
}
