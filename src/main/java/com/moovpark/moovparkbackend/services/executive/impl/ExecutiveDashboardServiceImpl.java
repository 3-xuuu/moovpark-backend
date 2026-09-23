package com.moovpark.moovparkbackend.services.executive.impl;

import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.BranchMatrixResponse;
import com.moovpark.moovparkbackend.dto.response.ExecutiveDashboardResponses.MetricColumn;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.executive.BranchMatrixRow;
import com.moovpark.moovparkbackend.services.executive.ExecutiveDashboardService;
import com.moovpark.moovparkbackend.services.executive.ExecutiveMatrixAssembler;
import com.moovpark.moovparkbackend.services.executive.ExecutiveScope;
import com.moovpark.moovparkbackend.services.executive.MetricCell;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import com.moovpark.moovparkbackend.services.executive.MetricKey;
import com.moovpark.moovparkbackend.services.executive.metrics.BranchMetricProvider;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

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
public class ExecutiveDashboardServiceImpl implements ExecutiveDashboardService {

    private final CallerContextService callerContextService;
    private final PartnerRepository partnerRepository;
    private final ExecutiveMatrixAssembler assembler;
    private final List<BranchMetricProvider> providers;
    private final ExecutiveMetricRunner metricRunner;

    @Override
    @Transactional(readOnly = true)
    public BranchMatrixResponse getBranchMatrix(User caller, LocalDate from, LocalDate to,
                                                 MetricKey sortKey, boolean descending) {
        // WHY branchIds LUÔN từ CallerContext, KHÔNG NHẬN branchId nào từ client:
        //   điểm tựa bảo mật duy nhất của module (xem ExecutiveScope javadoc + plan
        //   §3.6). BRANCH_OWNER tự nhiên chỉ có 1 phần tử trong visiblePartnerIds()
        //   → matrix tự "degrade" còn 1 dòng, không cần if/else theo persona.
        CallerContext ctx = callerContextService.resolve(caller);
        Integer rootId = ctx.rootId();
        List<Integer> branchIds = ctx.visiblePartnerIds();

        Partner root = partnerRepository.findById(rootId).orElse(null);
        String currencyCode = CurrencyResolver.fromCountry(root != null ? root.getCountry() : null);

        ExecutiveScope scope = ExecutiveScope.of(rootId, branchIds, from, to, currencyCode);

        // Fan-out song song trên executiveExecutor (xem ExecutiveMetricRunner), rồi
        // join() đợi tất cả — mỗi provider độc lập nên không có thứ tự phụ thuộc.
        List<CompletableFuture<Map.Entry<MetricKey, Map<Integer, MetricCell>>>> futures = providers.stream()
                .map(provider -> metricRunner.runAsync(provider, scope))
                .toList();

        Map<MetricKey, Map<Integer, MetricCell>> raw = futures.stream()
                .map(CompletableFuture::join)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        Map<Integer, String> branchNames = resolveBranchNames(branchIds, root);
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

        return new BranchMatrixResponse(columns, rows, currencyCode, from, to, Instant.now());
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
    private Map<Integer, String> resolveBranchNames(List<Integer> branchIds, Partner root) {
        Map<Integer, String> names = partnerRepository.findAllById(branchIds).stream()
                .collect(Collectors.toMap(Partner::getId, Partner::getName));
        if (root != null) {
            names.putIfAbsent(root.getId(), root.getName());
        }
        return names;
    }
}
