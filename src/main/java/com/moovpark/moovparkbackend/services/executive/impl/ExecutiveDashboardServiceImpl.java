package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.MetricColumn;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.PulseMetric;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.PulseResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.Anomaly;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.TrendPoint;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.TrendSeries;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.TrendResponse;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.KpiTargetRepository;
import com.moovpark.moovparkbackend.repositories.RevenueLedgerRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.RegistrationRequestRepository;
import com.moovpark.moovparkbackend.repositories.PayrollItemRepository;
import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.executive.BranchMatrixRow;
import com.moovpark.moovparkbackend.services.executive.CurrencyEvidence;
import com.moovpark.moovparkbackend.services.executive.ExecutiveDashboardService;
import com.moovpark.moovparkbackend.services.executive.ExecutiveMatrixAssembler;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.config.CacheConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Orchestrator Branch Matrix — xem docs/EXECUTIVE_DASHBOARD_PLAN.md §3.4.
 *
 * WHY class này KHÔNG chứa SQL nào?
 * -> Chỉ điều phối: resolve scope (CallerContextService) → fan-out provider
 *    (ExecutiveMetricRunner) → pivot + percentile (ExecutiveMatrixAssembler) →
 *    resolve tên hiển thị. Mỗi bước là 1 class có thể test độc lập — thêm trục
 *    metric thứ 4 ở Đợt B chỉ cần thêm 1 {@code @Component implements
 *    BranchMetricProvider}, KHÔNG sửa file này (OCP).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ExecutiveDashboardServiceImpl implements ExecutiveDashboardService {

    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;
    private final ExecutiveMatrixAssembler assembler;
    private final List<BranchMetricProvider> providers;
    private final ExecutiveMetricRunner metricRunner;
    private final KpiTargetRepository kpiTargetRepository;
    private final RevenueLedgerRepository revenueLedgerRepository;
    private final ReviewRepository reviewRepository;
    private final RegistrationRequestRepository registrationRequestRepository;
    private final PayrollItemRepository payrollItemRepository;

    @Override
    @Transactional(readOnly = true)
    @Cacheable(value = CacheConfig.EXECUTIVE_BRANCH_MATRIX,
            key = "#caller.id + ':' + #requestedRootId + ':' + #from + ':' + #to + ':' + (#sortKey == null ? 'REVENUE' : #sortKey.name()) + ':' + #descending + ':' + #currency",
            sync = true)
    public BranchMatrixResponse getBranchMatrix(User caller, Integer requestedRootId, LocalDate from, LocalDate to,
                                                 MetricKey sortKey, boolean descending, String currency) {
        String currencyFilter = CurrencyEvidence.normalizeFilter(currency);
        // WHY branchIds LUÔN từ CallerContext, KHÔNG NHẬN branchId nào từ client:
        //   điểm tựa bảo mật duy nhất của module (xem ExecutiveScope javadoc + plan
        //   §3.6). BRANCH_OWNER tự nhiên chỉ có 1 phần tử trong visiblePartnerIds()
        //   → matrix tự "degrade" còn 1 dòng, không cần if/else theo persona.
        CallerContext ctx = resolveScope(caller, requestedRootId);
        Integer rootId = ctx.rootId();
        Partner root = partnerRepository.findById(rootId).orElse(null);
        List<Integer> branchIds = operationalBranchIds(ctx, root, from, to, null);

        String tenantCurrency = CurrencyResolver.fromCountry(root != null ? root.getCountry() : null);
        // TC-E-18: with ?currency= the matrix is that currency only (no FX). The branch-country guard below is about
        // summing different currencies into one number, which a single-currency view never does, so it only runs
        // for the default view.
        String currencyCode = currencyFilter != null ? currencyFilter : tenantCurrency;

        // 1 query duy nhat cho ca guard tien te LAN ten hien thi (xem resolveBranchNames).
        List<Partner> branches = partnerRepository.findAllById(branchIds);
        if (currencyFilter == null) guardSingleCurrency(branches, currencyCode);

        ExecutiveScope scope = ExecutiveScope.of(rootId, branchIds, from, to, currencyCode);
        if (currencyFilter != null) scope = scope.inCurrency(currencyFilter);

        // Fan-out song song trên executiveExecutor (xem ExecutiveMetricRunner), rồi
        // join() đợi tất cả — mỗi provider độc lập nên không có thứ tự phụ thuộc.
        Map<MetricKey, CompletableFuture<Map.Entry<MetricKey, Map<Integer, MetricCell>>>> futures =
                new LinkedHashMap<>();
        for (var provider : providers) {
            futures.put(provider.key(), metricRunner.runAsync(provider, scope));
        }

        Map<MetricKey, Map<Integer, MetricCell>> raw = new LinkedHashMap<>();
        List<MetricKey> reviewRequired = new ArrayList<>();
        for (var entry : futures.entrySet()) {
            try {
                raw.put(entry.getKey(), entry.getValue().join().getValue());
            } catch (CompletionException ex) {
                // D1: one metric with unproven currency evidence must not break the whole matrix.
                // Skip its column and report it as requiring review.
                if (ex.getCause() instanceof BusinessException business) {
                    log.warn("Executive metric {} needs review: {}", entry.getKey(), business.getMessage());
                    reviewRequired.add(entry.getKey());
                } else {
                    throw ex;
                }
            }
        }

        Map<Integer, String> branchNames = resolveBranchNames(branches, root);
        List<BranchMatrixRow> rows = assembler.assemble(scope, raw, branchNames);

        MetricKey effectiveSortKey = (sortKey != null && raw.containsKey(sortKey)) ? sortKey : MetricKey.REVENUE;
        rows = assembler.sortBy(rows, effectiveSortKey, descending);

        // Thứ tự cột CỐ ĐỊNH theo enum declaration (không phải thứ tự Spring nạp
        // bean, vốn không đảm bảo ổn định) — FE render cột theo đúng thứ tự này
        // mọi lần gọi.
        List<MetricColumn> columns = Arrays.stream(MetricKey.values())
                .filter(raw::containsKey)
                .map(k -> new MetricColumn(k, providerDirection(k)))
                .toList();

        return new BranchMatrixResponse(columns, rows, currencyCode, from, to, Instant.now(), reviewRequired);
    }

    @Override
    public PulseResponse getOverview(User caller, Integer rootId, LocalDate from, LocalDate to, String currency) {
        BranchMatrixResponse matrix = getBranchMatrix(caller, rootId, from, to, null, true, currency);
        List<MetricKey> pulseKeys = List.of(MetricKey.REVENUE, MetricKey.RECEIVABLE_OVERDUE,
                MetricKey.ENROLLMENT_NET, MetricKey.CAPACITY, MetricKey.SATISFACTION);
        List<PulseMetric> metrics = pulseKeys.stream()
                .map(key -> aggregatePulse(key, matrix))
                .filter(java.util.Objects::nonNull)
                .toList();
        List<Anomaly> anomalies = detectAnomalies(matrix, to.withDayOfMonth(1));
        return new PulseResponse(metrics, anomalies, matrix.currencyCode(), from, to, matrix.asOf());
    }

    private List<Anomaly> detectAnomalies(BranchMatrixResponse matrix, LocalDate targetPeriod) {
        Map<Integer, BigDecimal> revenueTargets = kpiTargetRepository
                .findByPartnerIdInAndPeriodAndStaffIdIsNull(
                        matrix.rows().stream().map(BranchMatrixRow::branchId).toList(), targetPeriod)
                .stream().filter(t -> t.getMetric() == KpiMetric.REVENUE)
                .filter(t -> t.getCurrencyCode() == null || t.getCurrencyCode().equals(matrix.currencyCode()))
                .collect(Collectors.toMap(KpiTarget::getPartnerId, KpiTarget::getTarget, (a, b) -> b));

        List<Anomaly> result = new java.util.ArrayList<>();
        for (BranchMatrixRow row : matrix.rows()) {
            MetricCell revenue = row.metrics().get(MetricKey.REVENUE);
            BigDecimal target = revenueTargets.get(row.branchId());
            if (revenue != null && target != null && target.signum() > 0 && revenue.value().compareTo(target) < 0) {
                BigDecimal attainment = revenue.value().divide(target, 4, RoundingMode.HALF_UP);
                result.add(new Anomaly(row.branchId(), row.branchName(), MetricKey.REVENUE,
                        attainment.compareTo(new BigDecimal("0.80")) < 0 ? "SERIOUS" : "WARNING",
                        revenue.value(), target, "BELOW_TARGET"));
            }
        }

        for (MetricColumn column : matrix.columns()) {
            if (column.direction() == MetricDirection.NEUTRAL || column.key() == MetricKey.REVENUE) continue;
            List<BigDecimal> values = matrix.rows().stream().map(r -> r.metrics().get(column.key()))
                    .filter(java.util.Objects::nonNull).map(MetricCell::value).toList();
            if (values.size() < 4) continue; // dữ liệu thưa: im lặng tốt hơn cảnh báo giả
            double mean = values.stream().mapToDouble(BigDecimal::doubleValue).average().orElse(0);
            double variance = values.stream().mapToDouble(v -> Math.pow(v.doubleValue() - mean, 2)).sum() / values.size();
            double sd = Math.sqrt(variance);
            if (sd == 0) continue;
            double threshold = column.direction() == MetricDirection.HIGHER_IS_BETTER ? mean - 1.5 * sd : mean + 1.5 * sd;
            for (BranchMatrixRow row : matrix.rows()) {
                MetricCell cell = row.metrics().get(column.key());
                if (cell == null) continue;
                boolean bad = column.direction() == MetricDirection.HIGHER_IS_BETTER
                        ? cell.value().doubleValue() < threshold : cell.value().doubleValue() > threshold;
                if (bad) result.add(new Anomaly(row.branchId(), row.branchName(), column.key(), "WARNING",
                        cell.value(), BigDecimal.valueOf(threshold), "CHAIN_OUTLIER"));
            }
        }
        return result.stream().limit(10).toList();
    }

    private PulseMetric aggregatePulse(MetricKey key, BranchMatrixResponse matrix) {
        List<MetricCell> cells = matrix.rows().stream().map(r -> r.metrics().get(key))
                .filter(java.util.Objects::nonNull).toList();
        if (cells.isEmpty()) return null;
        boolean average = key == MetricKey.SATISFACTION;
        BigDecimal current = cells.stream().map(MetricCell::value).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (average) current = current.divide(BigDecimal.valueOf(cells.size()), 4, RoundingMode.HALF_UP);
        List<BigDecimal> previousValues = cells.stream().map(MetricCell::previousValue)
                .filter(java.util.Objects::nonNull).toList();
        BigDecimal previous = previousValues.isEmpty() ? null
                : previousValues.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (average && previous != null) {
            previous = previous.divide(BigDecimal.valueOf(previousValues.size()), 4, RoundingMode.HALF_UP);
        }
        return new PulseMetric(key, providerDirection(key), MetricCell.of(current, previous));
    }

    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW, isolation = Isolation.REPEATABLE_READ)
    public TrendResponse getTrend(User caller, Integer requestedRootId, LocalDate from, LocalDate to, MetricKey metric,
                                  String granularity, List<Integer> requestedBranchIds, String currencyParam) {
        String currencyFilter = CurrencyEvidence.normalizeFilter(currencyParam);
        if (metric != MetricKey.REVENUE && metric != MetricKey.SATISFACTION
                && metric != MetricKey.ENROLLMENT_NET && metric != MetricKey.STAFF_COST_RATIO) {
            throw new BusinessException("Unsupported trend metric.");
        }
        CallerContext ctx = resolveScope(caller, requestedRootId);
        Partner root = partnerRepository.findById(ctx.rootId()).orElse(null);
        List<Integer> visible = operationalBranchIds(ctx, root, from, to, requestedBranchIds);
        List<Integer> selected = requestedBranchIds == null || requestedBranchIds.isEmpty()
                ? visible : requestedBranchIds.stream().distinct().filter(visible::contains).toList();
        if (requestedBranchIds != null && selected.size() != requestedBranchIds.stream().distinct().count()) {
            throw new ForbiddenException("One or more requested branches are outside your visible scope.");
        }
        String bucket = metric == MetricKey.STAFF_COST_RATIO ? "month" : switch (granularity == null ? "MONTH" : granularity.toUpperCase()) {
            case "DAY" -> "day";
            case "WEEK" -> "week";
            default -> "month";
        };
        Map<Integer, String> names = partnerRepository.findAllById(selected).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        // TC-E-18: a requested currency becomes the label; the staff-cost trend then demands its sources be exactly that currency.
        String currency = currencyFilter != null ? currencyFilter
                : CurrencyResolver.fromCountry(root == null ? null : root.getCountry());
        Map<Integer, List<TrendPoint>> points;
        if (metric == MetricKey.REVENUE) {
            var currencyGroups = revenueLedgerRepository.currencyGroupsForExecutiveTrend(ctx.rootId(), selected,
                    from.atStartOfDay(), to.plusDays(1).atStartOfDay().minusNanos(1));
            var trendFrom = from.atStartOfDay();
            var trendTo = to.plusDays(1).atStartOfDay().minusNanos(1);
            List<RevenueLedgerRepository.BranchTrendRow> trendRows;
            if (currencyFilter != null) {
                // TC-E-18: one currency at a time; only unlabeled rows stop the view.
                CurrencyEvidence.requireNoUnknown(currencyGroups, "EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED",
                        "Selected revenue contains rows with unknown currency. Reconcile currency evidence before viewing the trend.");
                currency = currencyFilter;
                trendRows = revenueLedgerRepository.revenueTrend(ctx.rootId(), selected, trendFrom, trendTo, bucket,
                        currencyFilter);
            } else {
                if (currencyGroups.size() > 1 || !currencyGroups.isEmpty() && currencyGroups.get(0)[0] == null) {
                    throw new BusinessException("EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED",
                            "Selected revenue contains mixed or unknown currencies. Reconcile currency evidence before viewing the trend.");
                }
                currency = currencyGroups.isEmpty() ? null : (String) currencyGroups.get(0)[0];
                trendRows = revenueLedgerRepository.revenueTrend(ctx.rootId(), selected, trendFrom, trendTo, bucket);
            }
            points = trendRows.stream()
                    .collect(Collectors.groupingBy(RevenueLedgerRepository.BranchTrendRow::getBranchId,
                            Collectors.mapping(r -> new TrendPoint(r.getBucket(), r.getValue()), Collectors.toList())));
        } else if (metric == MetricKey.SATISFACTION) {
            points = reviewRepository.ratingTrend(selected, from.atStartOfDay(),
                            to.plusDays(1).atStartOfDay().minusNanos(1), bucket).stream()
                    .collect(Collectors.groupingBy(ReviewRepository.BranchTrendRow::getBranchId,
                            Collectors.mapping(r -> new TrendPoint(r.getBucket(), BigDecimal.valueOf(r.getValue())), Collectors.toList())));
        } else if (metric == MetricKey.ENROLLMENT_NET) {
            points = enrollmentTrend(ctx.rootId(), selected, from, to, bucket);
        } else {
            // Same currency evidence as the matrix cell: payroll and revenue must both carry the one label before a ratio is shown.
            if (!selected.isEmpty()) {
                LocalDate fromMonth = from.withDayOfMonth(1);
                LocalDate toMonth = to.withDayOfMonth(1);
                com.moovpark.moovparkbackend.services.executive.metrics.StaffCostRatioMetricProvider.requireCurrency(
                        payrollItemRepository.currencyGroupsForExecutiveCost(selected, fromMonth, toMonth), currency);
                com.moovpark.moovparkbackend.services.executive.metrics.StaffCostRatioMetricProvider.requireCurrency(
                        revenueLedgerRepository.currencyGroupsForExecutiveTrend(ctx.rootId(), selected,
                                fromMonth.atStartOfDay(), toMonth.plusMonths(1).atStartOfDay().minusNanos(1)), currency);
            }
            points = staffCostRatioTrend(ctx.rootId(), selected, from, to);
        }
        List<TrendSeries> series = selected.stream().map(id -> new TrendSeries(id,
                names.getOrDefault(id, "#" + id), points.getOrDefault(id, List.of()))).toList();
        return new TrendResponse(metric, bucket.toUpperCase(), currency, from, to, series);
    }

    /** Payroll là sổ theo tháng, nên tỷ lệ luôn dùng doanh thu trọn tháng và chỉ lấy kỳ đã chốt. */
    private Map<Integer, List<TrendPoint>> staffCostRatioTrend(Integer rootId, List<Integer> branchIds,
                                                               LocalDate from, LocalDate to) {
        LocalDate fromMonth = from.withDayOfMonth(1);
        LocalDate toMonth = to.withDayOfMonth(1);
        var revenueRows = revenueLedgerRepository.revenueTrend(rootId, branchIds, fromMonth.atStartOfDay(),
                toMonth.plusMonths(1).atStartOfDay().minusNanos(1), "month");
        Map<String, BigDecimal> revenue = revenueRows.stream().collect(Collectors.toMap(
                r -> r.getBranchId() + ":" + r.getBucket(), RevenueLedgerRepository.BranchTrendRow::getValue,
                BigDecimal::add));
        Map<Integer, List<TrendPoint>> result = new java.util.HashMap<>();
        for (PayrollItemRepository.BranchTrendRow cost :
                payrollItemRepository.staffCostTrend(rootId, branchIds, fromMonth, toMonth)) {
            BigDecimal monthRevenue = revenue.get(cost.getBranchId() + ":" + cost.getBucket());
            if (monthRevenue == null || monthRevenue.signum() == 0) continue;
            BigDecimal ratio = cost.getValue().multiply(BigDecimal.valueOf(100))
                    .divide(monthRevenue, 2, RoundingMode.HALF_UP);
            result.computeIfAbsent(cost.getBranchId(), ignored -> new ArrayList<>())
                    .add(new TrendPoint(cost.getBucket(), ratio));
        }
        return result;
    }

    private Map<Integer, List<TrendPoint>> enrollmentTrend(Integer rootId, List<Integer> branchIds,
                                                            LocalDate from, LocalDate to, String bucket) {
        Map<Integer, Map<LocalDate, BigDecimal>> values = new java.util.HashMap<>();
        var fromTime = from.atStartOfDay();
        var toTime = to.plusDays(1).atStartOfDay().minusNanos(1);

        for (RegistrationRequestRepository.BranchTrendRow row :
                registrationRequestRepository.confirmedTrend(branchIds, fromTime, toTime, bucket)) {
            values.computeIfAbsent(row.getBranchId(), ignored -> new java.util.TreeMap<>())
                    .merge(row.getBucket(), BigDecimal.valueOf(row.getValue()), BigDecimal::add);
        }
        for (RevenueLedgerRepository.BranchCountTrendRow row :
                revenueLedgerRepository.reversalTrend(rootId, branchIds, fromTime, toTime, bucket)) {
            values.computeIfAbsent(row.getBranchId(), ignored -> new java.util.TreeMap<>())
                    .merge(row.getBucket(), BigDecimal.valueOf(-row.getValue()), BigDecimal::add);
        }

        return values.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
                entry -> entry.getValue().entrySet().stream()
                        .map(point -> new TrendPoint(point.getKey(), point.getValue()))
                        .toList()));
    }

    @Override
    public BranchMatrixRow getBranchSnapshot(User caller, Integer rootId, Integer branchId, LocalDate from, LocalDate to,
                                             String currency) {
        CallerContext ctx = resolveScope(caller, rootId);
        Partner root = partnerRepository.findById(ctx.rootId()).orElse(null);
        if (!operationalBranchIds(ctx, root, from, to, List.of(branchId)).contains(branchId)) {
            throw new ForbiddenException("Branch is outside your visible scope.");
        }
        return getBranchMatrix(caller, rootId, from, to, null, true, currency).rows().stream()
                .filter(row -> row.branchId().equals(branchId)).findFirst()
                .orElseThrow(() -> new BusinessException("Branch data is unavailable."));
    }

    /**
     * TC-E-18. SYSTEM_ADMIN không có tenant nên BẮT BUỘC chọn tenant gốc bằng {@code rootId}
     * (phải là node gốc thật); ta dựng context như chủ trung tâm đó. Vai trò tenant luôn dùng
     * tenant của chính họ — {@code rootId} khác tenant của họ bị từ chối (403), không bao giờ
     * được dùng để mở rộng phạm vi.
     */
    private CallerContext resolveScope(User caller, Integer requestedRootId) {
        CallerContext ctx = callerContextService.resolve(caller);
        if (!ctx.isSystemAdmin()) {
            if (requestedRootId != null && !requestedRootId.equals(ctx.rootId())) {
                throw new ForbiddenException("rootId is outside your tenant.");
            }
            return ctx;
        }
        if (requestedRootId == null) {
            throw new BusinessException("rootId is required for system administrators.");
        }
        Partner root = partnerRepository.findById(requestedRootId)
                .filter(p -> p.getParentId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant root not found: " + requestedRootId));
        return new CallerContext(CallerContext.Persona.ROOT_OWNER, root.getId(), root.getId(), true, null, null, true,
                root.getName(), root.getName(), partnerRepository.findIdsByParentId(root.getId()),
                null, null, List.of());
    }

    /**
     * Dòng của ma trận = nơi thật sự bán hàng (docs/ROLE_FUNCTION_MAP.md §11.3 luật 5).
     * <ul>
     *   <li>Trụ sở CENTER có chi nhánh con chỉ quản lý chuỗi, không bán gì → bỏ khỏi ma trận
     *       (c7833d7). TC-E-18: trong kỳ (hoặc kỳ so sánh) trụ sở CÓ bút toán doanh thu — vd chủ tự tạo đơn
     *       — thì giữ dòng, nếu không tổng của dashboard thiếu tiền so với sổ.</li>
     *   <li>Tổ hợp COMPLEX CHÍNH LÀ địa điểm (P4.4): vé cổng, MoovPass, sự kiện tổ hợp tự bán
     *       ghi {@code zone_id} NULL nên rơi vào dòng của root ({@code COALESCE(zone_id,
     *       complex_id)}). Bỏ root ở đây là mất khoản bán tại cổng khỏi ma trận.</li>
     * </ul>
     */
    private List<Integer> operationalBranchIds(CallerContext ctx, Partner root, LocalDate from, LocalDate to,
                                               List<Integer> requested) {
        boolean rootIsVenue = root != null && root.isComplex();
        if (ctx.isRootOwner() && !ctx.visibleBranchIds().isEmpty() && !rootIsVenue
                // Only ask the ledger when the root row can matter: nothing picked, or the root itself picked.
                && (requested != null && !requested.isEmpty() && !requested.contains(ctx.rootId())
                    || !bookedRevenue(ctx.rootId(), from, to))) {
            return List.copyOf(ctx.visibleBranchIds());
        }
        return ctx.visiblePartnerIds();
    }

    private boolean bookedRevenue(Integer rootId, LocalDate from, LocalDate to) {
        // Same previous-period window as ExecutiveScope.of, so a delta is not lost with the row.
        LocalDate prevFrom = from.minusDays(java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1);
        return !revenueLedgerRepository.currencyGroupsForExecutiveTrend(rootId, List.of(rootId),
                prevFrom.atStartOfDay(), to.atTime(23, 59, 59)).isEmpty();
    }

    /**
     * Chặn ma trận đa tiền tệ — docs/EXECUTIVE_DASHBOARD_PLAN.md §8.2 + rủi ro số 1 ở §7.
     *
     * <p><b>VẤN ĐỀ:</b> {@code revenue_ledger} KHÔNG có cột currency — {@code SUM(gross_amount)}
     * cộng thẳng mọi dòng bất kể chi nhánh nằm ở nước nào, rồi response gắn nhãn
     * currency của root. Với chuỗi VND + SGD thì mọi con số và mọi thứ hạng đều sai —
     * không lỗi, không cảnh báo, chỉ là số sai. Đây là dạng bug tệ nhất cho dashboard
     * điều hành: CEO ra quyết định dựa trên nó mà không biết nó sai.
     *
     * <p><b>WHY ném lỗi chứ không quy đổi tỷ giá ở đây:</b> quy đổi là quyết định KINH DOANH
     * (§8.2 (a) tách bảng theo currency hay (b) quỹ đổi theo tỷ giá snapshot), cần nguồn tỷ
     * giá + lưu snapshot để số cũ không đổi khi tỷ giá đổi. Tự chọn một cách ở tầng service
     * là giấu mất quyết định đó vào code. Chặn lại = buộc phải chốt trước khi onboard
     * chuỗi đa quốc gia đầu tiên, thay vì âm thầm trả số sai.
     *
     * <p><b>WHY bỏ qua branch không khai country:</b> {@link CurrencyResolver#fromCountry}
     * trả "SGD" cho null/rỗng. Nếu coi đó là "currency khác" thì một chuỗi VN chỉ cần
     * có 1 chi nhánh quên điền country là vỡ toàn bộ dashboard. Không khai country là
     * THIẾU DỮ LIỆU, không phải BẰNG CHỨNG về một tiền tệ khác — mặc định theo root.
     * (Kiểm trên prod 24/09/2026: 0/32 partner thiếu country, nên nhánh này hiện không
     * chạm tới ai — nó là phòng thủ cho dữ liệu tương lai.)
     */
    private void guardSingleCurrency(List<Partner> branches, String rootCurrency) {
        List<String> offenders = branches.stream()
                .filter(b -> b.getCountry() != null && !b.getCountry().isBlank())
                .filter(b -> !CurrencyResolver.fromCountry(b.getCountry()).equals(rootCurrency))
                .map(b -> b.getName() + " (" + b.getCountry() + " → "
                        + CurrencyResolver.fromCountry(b.getCountry()) + ")")
                .toList();

        if (!offenders.isEmpty()) {
            throw new BusinessException(
                    "This chain has branches using a currency other than " + rootCurrency
                            + ", so they cannot be compared on the same matrix: "
                            + String.join(", ", offenders)
                            + ". A multi-currency approach must be decided (separate tables per currency or convert "
                            + "by exchange rate) before enabling this screen for multi-country chains.");
        }
    }

    private MetricDirection providerDirection(MetricKey key) {
        return providers.stream()
                .filter(p -> p.key() == key)
                .findFirst()
                .map(BranchMetricProvider::direction)
                .orElse(MetricDirection.NEUTRAL);
    }

    /**
     * WHY query riêng thay vì đọc tên từ CallerContext?
     * -> CallerContext chỉ mang tên NODE của caller (partnerName/rootName), không
     *    có tên từng zone con — cần load cả danh sách branchIds trong 1 query.
     */
    private Map<Integer, String> resolveBranchNames(List<Partner> branches, Partner root) {
        Map<Integer, String> names = branches.stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        if (root != null) {
            names.putIfAbsent(root.getId(), root.getName());
        }
        return names;
    }
}
