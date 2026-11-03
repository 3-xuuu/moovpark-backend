package com.moovpark.moovparkbackend.services.royalty;

import com.moovpark.moovparkbackend.dto.response.AdminRevenueResponses.*;
import com.moovpark.moovparkbackend.models.AffiliateCommission;
import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionStatus;
import com.moovpark.moovparkbackend.repositories.AffiliateCommissionRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.RoyaltyPeriodRepository;
import com.moovpark.moovparkbackend.models.enums.AffiliateCommissionSourceType;
import com.moovpark.moovparkbackend.services.finance.AccountingScope;
import com.moovpark.moovparkbackend.services.royalty.PlatformFeeCalculator.FeeAccrual;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Báo cáo doanh thu toàn nền tảng cho SYSTEM_ADMIN (/admin/system/revenue).
 *
 * <p><b>3 dòng tiền:</b></p>
 * <ol>
 *   <li>THU — phí nền tảng thu của COMPLEX/CENTER Hyper (qua {@link PlatformFeeCalculator})</li>
 *   <li>THU — bán gói subscription cho CENTER (invoice_subscriptions đã PAID)</li>
 *   <li>CHI — hoa hồng affiliate phát sinh trong kỳ</li>
 * </ol>
 *
 * <p><b>WHY 2 nguồn THU tách bạch, không cộng thành 1 con số duy nhất?</b> Đây là
 * 2 mô hình kinh doanh khác nhau: COMPLEX trả % trên doanh thu vận hành, CENTER
 * trả tiền thuê phần mềm. Gộp lại sẽ che mất việc dòng nào đang nuôi công ty.</p>
 *
 * <p><b>WHY không cộng VND với SGD?</b> Không có tỷ giá nào được chốt trong hệ
 * thống; cộng bằng tỷ giá tạm sẽ tạo ra con số sai lệch theo thời gian. Mọi kết
 * quả tách theo currency, FE hiển thị song song.</p>
 */
@Service
@RequiredArgsConstructor
public class AdminRevenueService {

    private final PlatformFeeCalculator platformFeeCalculator;
    private final InvoiceSubscriptionRepository subscriptionRepository;
    private final AffiliateCommissionRepository commissionRepository;
    private final PartnerRepository partnerRepository;
    private final RoyaltyPeriodRepository royaltyPeriodRepository;

    /**
     * Toàn bộ nền tảng, không giới hạn nước. Cố ý package-private (chỉ test gọi): code mới phải truyền {@link AccountingScope}
     * của người xem, quên truyền là lỗi biên dịch thay vì rò dữ liệu nước khác.
     */
    @Transactional(readOnly = true)
    AdminRevenueReport build(LocalDate fromDate, LocalDate toDate) {
        return build(fromDate, toDate, AccountingScope.unrestricted());
    }

    /**
     * @param scope nước người xem được thấy. Kế toán theo vùng chỉ nhận doanh thu của tenant ở nước mình; nước của một khoản
     *              lấy từ nước của tenant sinh ra nó (phí nền tảng: complex; subscription: tenant mua gói; hoa hồng: tenant
     *              của hoá đơn hoặc kỳ royalty gốc). Khoản không xác định được nước (vd hoa hồng chỉnh tay không gắn nguồn)
     *              chỉ admin thấy:
     *              net của kế toán theo vùng vì thế không gồm các khoản chỉnh tay/clawback không gắn nguồn, và có thể
     *              khác số của admin cho cùng nước (số admin là số đối chiếu toàn nền tảng).
     */
    @Transactional(readOnly = true)
    public AdminRevenueReport build(LocalDate fromDate, LocalDate toDate, AccountingScope scope) {
        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atTime(23, 59, 59);

        List<FeeAccrual> accruals = platformFeeCalculator.computeAll(from, to);
        List<InvoiceSubscription> paidInvoices = subscriptionRepository.findPaidBetween(from, to);
        List<AffiliateCommission> commissionRows = commissionRepository.findAllByCreatedAtBetween(from, to);
        if (scope.restricted()) {
            accruals = filterAccruals(accruals, scope);
            paidInvoices = filterInvoices(paidInvoices, scope);
            commissionRows = filterCommissions(commissionRows, scope);
        }
        List<ComplexFeeRow> complexes = buildComplexRows(accruals);
        List<DailyPoint> daily = buildDaily(accruals);
        List<SubscriptionRow> subscriptions = buildSubscriptions(paidInvoices);
        List<CommissionRow> commissions = buildCommissions(commissionRows);

        return new AdminRevenueReport(
                fromDate, toDate,
                buildNet(complexes, subscriptions, commissions),
                complexes, subscriptions, commissions, daily);
    }

    // ───────────────────────── Phí nền tảng ─────────────────────────

    /**
     * Gộp accrual theo complex. feePercent lấy từ accrual đầu tiên của complex đó
     * — mọi accrual của cùng 1 complex trong 1 lần chạy đều dùng cùng rate (xem
     * PlatformFeeCalculator: resolve 1 lần/complex), nên không có chuyện lệch.
     */
    private List<ComplexFeeRow> buildComplexRows(List<FeeAccrual> accruals) {
        Map<Integer, ComplexAgg> byComplex = new LinkedHashMap<>();
        for (FeeAccrual a : accruals) {
            byComplex.computeIfAbsent(a.complexId(),
                    k -> new ComplexAgg(a.complexName(), a.complexType(), a.currency(), a.feeRate()))
                    .add(a);
        }
        return byComplex.entrySet().stream()
                .map(e -> {
                    ComplexAgg agg = e.getValue();
                    return new ComplexFeeRow(
                            e.getKey(), agg.name, agg.type, agg.currency,
                            agg.base.setScale(2, RoundingMode.HALF_UP),
                            // Đổi phân số (0.05) về percent (5.00) cho FE hiển thị thẳng.
                            agg.feeRate.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP),
                            agg.fee.setScale(2, RoundingMode.HALF_UP),
                            agg.count,
                            agg.reviewRequired);
                })
                .sorted(Comparator.comparing(ComplexFeeRow::feeAmount).reversed())
                .toList();
    }

    private static final class ComplexAgg {
        final String name;
        final String type;
        final String currency;
        final BigDecimal feeRate;
        BigDecimal base = BigDecimal.ZERO;
        BigDecimal fee = BigDecimal.ZERO;
        long count = 0;
        boolean reviewRequired = false;

        ComplexAgg(String name, String type, String currency, BigDecimal feeRate) {
            this.name = name;
            this.type = type;
            this.currency = currency;
            this.feeRate = feeRate;
        }

        void add(FeeAccrual a) {
            base = base.add(a.base());
            fee = fee.add(a.fee());
            count++;
            reviewRequired = reviewRequired || a.reviewRequired();
        }
    }

    /** TreeMap để điểm biểu đồ ra theo thứ tự ngày tăng dần, không cần sort lại. */
    private List<DailyPoint> buildDaily(List<FeeAccrual> accruals) {
        Map<LocalDate, Map<String, BigDecimal>> byDate = new TreeMap<>();
        for (FeeAccrual a : accruals) {
            // A reviewRequired row has no evidenced currency. It is kept in the complex table with its
            // flag, but a TreeMap cannot hold a null currency and the chart cannot label it (P3-1).
            if (a.currency() == null) continue;
            byDate.computeIfAbsent(a.date(), d -> new TreeMap<>())
                    .merge(a.currency(), a.fee(), BigDecimal::add);
        }
        List<DailyPoint> out = new ArrayList<>();
        byDate.forEach((date, byCur) -> byCur.forEach((cur, fee) ->
                out.add(new DailyPoint(date, cur, fee.setScale(2, RoundingMode.HALF_UP)))));
        return out;
    }

    // ───────────────────────── Subscription ─────────────────────────

    private List<SubscriptionRow> buildSubscriptions(List<InvoiceSubscription> paid) {

        Map<String, Map<String, BigDecimal>> amountByCurType = new LinkedHashMap<>();
        Map<String, Map<String, Long>> countByCurType = new LinkedHashMap<>();
        for (InvoiceSubscription i : paid) {
            String cur = i.getCurrency() != null ? i.getCurrency() : "VND";
            String type = i.getPurchaseType() != null ? i.getPurchaseType() : "UNKNOWN";
            // totalAmount lưu ĐƠN VỊ NHỎ NHẤT (plan_pricing.base_price_sgd_cents:
            // 24000 = S$240) — quy về đơn vị chính để cộng được với phí nền tảng.
            BigDecimal amt = i.getTotalAmount() != null
                    ? CurrencyResolver.minorToMajor(i.getTotalAmount().longValue(), cur)
                    : BigDecimal.ZERO;
            amountByCurType.computeIfAbsent(cur, k -> new LinkedHashMap<>()).merge(type, amt, BigDecimal::add);
            countByCurType.computeIfAbsent(cur, k -> new LinkedHashMap<>()).merge(type, 1L, Long::sum);
        }

        List<SubscriptionRow> out = new ArrayList<>();
        amountByCurType.forEach((cur, byType) -> {
            BigDecimal total = byType.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            long count = countByCurType.get(cur).values().stream().mapToLong(Long::longValue).sum();
            List<SubscriptionByType> types = byType.entrySet().stream()
                    .map(e -> new SubscriptionByType(e.getKey(), e.getValue(),
                            countByCurType.get(cur).getOrDefault(e.getKey(), 0L)))
                    .sorted(Comparator.comparing(SubscriptionByType::amount).reversed())
                    .toList();
            out.add(new SubscriptionRow(cur, total, count, types));
        });
        return out;
    }

    // ───────────────────────── Hoa hồng affiliate ─────────────────────────

    private List<CommissionRow> buildCommissions(List<AffiliateCommission> rows) {

        Map<String, long[]> byCurrency = new LinkedHashMap<>(); // [hold, approved, paid, rejected, count]
        for (AffiliateCommission c : rows) {
            String cur = c.getCurrency() != null ? c.getCurrency() : "VND";
            long[] agg = byCurrency.computeIfAbsent(cur, k -> new long[5]);
            long amount = c.getCommissionAmount() != null ? c.getCommissionAmount() : 0L;
            switch (c.getStatus()) {
                case HOLD -> agg[0] += amount;
                case APPROVED -> agg[1] += amount;
                case PAID -> agg[2] += amount;
                case REJECTED -> agg[3] += amount;
                // CLAWBACK mang giá trị ÂM — gộp vào paid để phản ánh dòng tiền ròng đã chi.
                case CLAWBACK -> agg[2] += amount;
            }
            agg[4]++;
        }

        // Quy về đơn vị chính — commission_amount lưu đơn vị nhỏ nhất giống invoice gốc.
        return byCurrency.entrySet().stream()
                .map(e -> {
                    String cur = e.getKey();
                    long[] v = e.getValue();
                    return new CommissionRow(cur,
                            CurrencyResolver.minorToMajor(v[0], cur),
                            CurrencyResolver.minorToMajor(v[1], cur),
                            CurrencyResolver.minorToMajor(v[2], cur),
                            CurrencyResolver.minorToMajor(v[3], cur),
                            v[4]);
                })
                .toList();
    }

    // ───────────────────────── Phạm vi theo nước ─────────────────────────

    private List<FeeAccrual> filterAccruals(List<FeeAccrual> accruals, AccountingScope scope) {
        Map<Integer, String> country = countriesOf(accruals.stream().map(FeeAccrual::complexId).toList());
        return accruals.stream().filter(a -> scope.allows(country.get(a.complexId()))).toList();
    }

    private List<InvoiceSubscription> filterInvoices(List<InvoiceSubscription> invoices, AccountingScope scope) {
        Map<Integer, String> country = countriesOf(invoices.stream().map(InvoiceSubscription::getPartnerId).toList());
        return invoices.stream().filter(i -> scope.allows(country.get(i.getPartnerId()))).toList();
    }

    /**
     * Hoa hồng → nước của tenant gốc: SAAS_INVOICE (và chỉnh tay có ghi hoá đơn) qua hoá đơn, FRANCHISE_ROYALTY qua kỳ royalty.
     * Hai câu truy vấn theo lô cho cả báo cáo, không phải mỗi dòng một câu.
     */
    private List<AffiliateCommission> filterCommissions(List<AffiliateCommission> rows, AccountingScope scope) {
        Set<Integer> invoiceIds = new HashSet<>();
        Set<Long> periodIds = new HashSet<>();
        for (AffiliateCommission c : rows) {
            if (c.getSourceRefId() == null) continue;
            if (c.getSourceType() == AffiliateCommissionSourceType.FRANCHISE_ROYALTY) periodIds.add(c.getSourceRefId());
            else invoiceIds.add(Math.toIntExact(c.getSourceRefId()));
        }
        Map<Integer, Integer> partnerOfInvoice = new HashMap<>();
        subscriptionRepository.findAllById(invoiceIds).forEach(i -> partnerOfInvoice.put(i.getId(), i.getPartnerId()));
        Map<Long, Integer> partnerOfPeriod = new HashMap<>();
        royaltyPeriodRepository.findAllById(periodIds).forEach(p -> partnerOfPeriod.put(p.getId(), p.getPartnerId()));
        Map<Integer, String> country = countriesOf(java.util.stream.Stream.concat(
                partnerOfInvoice.values().stream(), partnerOfPeriod.values().stream()).toList());

        return rows.stream().filter(c -> {
            if (c.getSourceRefId() == null) return false;
            Integer partnerId = c.getSourceType() == AffiliateCommissionSourceType.FRANCHISE_ROYALTY
                    ? partnerOfPeriod.get(c.getSourceRefId()) : partnerOfInvoice.get(Math.toIntExact(c.getSourceRefId()));
            return scope.allows(country.get(partnerId));
        }).toList();
    }

    /** Nước của các tenant trong MỘT câu truy vấn; tenant không có nước thì vắng khỏi map (không thuộc vùng nào). */
    private Map<Integer, String> countriesOf(java.util.Collection<Integer> partnerIds) {
        Set<Integer> ids = new HashSet<>();
        partnerIds.forEach(id -> { if (id != null) ids.add(id); });
        Map<Integer, String> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        partnerRepository.findAllById(ids).forEach(p -> {
            if (p.getCountry() != null) out.put(p.getId(), p.getCountry());
        });
        return out;
    }

    // ───────────────────────── Tổng kết ─────────────────────────

    /**
     * Net = (phí nền tảng + subscription) − hoa hồng phải trả.
     *
     * <p><b>WHY hoa hồng phải trả chỉ tính APPROVED + PAID, bỏ HOLD?</b> HOLD là
     * nghĩa vụ tiềm tàng — admin có thể REJECT (khách hoàn tiền, phát hiện gian
     * lận). Trừ HOLD vào net sẽ báo lãi thấp hơn thực tế. HOLD vẫn hiện riêng ở
     * bảng hoa hồng để admin biết mức rủi ro đang treo.</p>
     */
    private List<NetByCurrency> buildNet(List<ComplexFeeRow> complexes,
                                         List<SubscriptionRow> subscriptions,
                                         List<CommissionRow> commissions) {
        Map<String, BigDecimal> feeByCur = new LinkedHashMap<>();
        for (ComplexFeeRow c : complexes) {
            // Unknown-currency fees stay visible in the flagged complex row; they cannot be added to a
            // per-currency net without inventing a currency (P3-1).
            if (c.currency() != null) feeByCur.merge(c.currency(), c.feeAmount(), BigDecimal::add);
        }
        Map<String, BigDecimal> subByCur = new LinkedHashMap<>();
        for (SubscriptionRow s : subscriptions) {
            subByCur.merge(s.currency(), s.totalAmount(), BigDecimal::add);
        }
        Map<String, BigDecimal> payableByCur = new LinkedHashMap<>();
        for (CommissionRow c : commissions) {
            payableByCur.merge(c.currency(), c.approvedAmount().add(c.paidAmount()), BigDecimal::add);
        }

        // Union mọi currency xuất hiện ở bất kỳ dòng tiền nào — 1 currency có thể
        // chỉ có subscription mà không có complex nào, và ngược lại.
        Map<String, Boolean> allCurrencies = new TreeMap<>();
        java.util.stream.Stream.of(feeByCur.keySet(), subByCur.keySet(), payableByCur.keySet())
                .flatMap(java.util.Collection::stream)
                .filter(java.util.Objects::nonNull)
                .forEach(c -> allCurrencies.put(c, true));

        return allCurrencies.keySet().stream().map(cur -> {
            // Cả 3 đại lượng đã cùng ĐƠN VỊ CHÍNH tại đây (subscription + hoa hồng
            // đã quy đổi ở buildSubscriptions/buildCommissions) nên cộng trừ hợp lệ.
            BigDecimal fee = feeByCur.getOrDefault(cur, BigDecimal.ZERO);
            BigDecimal sub = subByCur.getOrDefault(cur, BigDecimal.ZERO);
            BigDecimal gross = fee.add(sub);
            BigDecimal payable = payableByCur.getOrDefault(cur, BigDecimal.ZERO);
            return new NetByCurrency(cur,
                    fee.setScale(2, RoundingMode.HALF_UP),
                    sub.setScale(2, RoundingMode.HALF_UP),
                    gross.setScale(2, RoundingMode.HALF_UP),
                    payable.setScale(2, RoundingMode.HALF_UP),
                    gross.subtract(payable).setScale(2, RoundingMode.HALF_UP));
        }).toList();
    }
}
