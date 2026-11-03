package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.CurrencyTotal;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.DealRow;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.PipelineSummary;
import com.moovpark.moovparkbackend.dto.response.CrmPipelineResponses.StageSummary;
import com.moovpark.moovparkbackend.dto.response.CrmResponses.PageResult;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.CrmAccount;
import com.moovpark.moovparkbackend.models.CrmContact;
import com.moovpark.moovparkbackend.models.CrmDeal;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.repositories.CrmAccountDealSpecs;
import com.moovpark.moovparkbackend.repositories.CrmAccountRepository;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmDealRepository;
import com.moovpark.moovparkbackend.repositories.CrmPipelineSpecs;
import com.moovpark.moovparkbackend.repositories.CrmTaskRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Phễu deal (Phase 4): tóm tắt theo giai đoạn và bảng deal có lọc, sắp xếp, phân trang. Mọi truy vấn đi qua
 * {@link CrmAccountDealSpecs#dealVisibleTo} nên chỉ thấy deal trong phạm vi của người xem.
 *
 * <p>Số câu SQL cố định, không phụ thuộc số dòng: tóm tắt là 3 câu gom nhóm; bảng là 1 câu đếm + 1 câu trang + 3 câu nạp theo lô
 * (trung tâm, khách chính, việc mở), không câu nào theo từng deal.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmPipelineService {

    private static final int MAX_PAGE_SIZE = 100;

    /** Bộ lọc deal. {@code stages} chỉ áp cho bảng; tóm tắt luôn trả đủ các giai đoạn để cột phễu có số đúng. */
    public record DealFilter(Set<CrmStage> stages, Integer ownerId, boolean mine, boolean unassigned, Set<String> countries,
                             boolean rotting, boolean noNextStep, String q,
                             /** Phase C: chỉ deal có khách chính đang quá SLA. */
                             boolean slaBreached) {

        /** Dạng 8 tham số có trước khi thêm {@code slaBreached}; test cũ và nơi gọi cũ giữ nguyên. */
        public DealFilter(Set<CrmStage> stages, Integer ownerId, boolean mine, boolean unassigned, Set<String> countries,
                          boolean rotting, boolean noNextStep, String q) {
            this(stages, ownerId, mine, unassigned, countries, rotting, noNextStep, q, false);
        }
    }

    /** Cột được phép sắp xếp (khớp tên thuộc tính của {@link CrmDeal}); tên lạ bị từ chối thay vì rơi về mặc định. */
    public enum DealSort {
        UPDATED("updatedAt"), VALUE("value"), STAGE_ENTERED("stageEnteredAt"), EXPECTED_CLOSE("expectedCloseOn"), CREATED("createdAt");

        final String property;

        DealSort(String property) {
            this.property = property;
        }
    }

    private final EntityManager em;
    private final CrmDealRepository dealRepository;
    private final CrmAccountRepository accountRepository;
    private final CrmContactRepository contactRepository;
    private final CrmTaskRepository taskRepository;

    private Specification<CrmDeal> base(DealFilter f, CrmScope scope, boolean withStages) {
        Integer owner = f.mine() ? scope.userId() : f.ownerId();
        Specification<CrmDeal> spec = CrmAccountDealSpecs.dealVisibleTo(scope)
                .and(CrmPipelineSpecs.owner(owner, f.unassigned() && !f.mine()))
                .and(CrmPipelineSpecs.countries(f.countries()))
                .and(CrmPipelineSpecs.accountNameContains(f.q()));
        if (withStages) spec = spec.and(CrmPipelineSpecs.stages(f.stages()));
        return spec;
    }

    // ───────────────────────── tóm tắt ─────────────────────────

    @Transactional(readOnly = true)
    public PipelineSummary summary(DealFilter filter, CrmScope scope) {
        LocalDateTime now = LocalDateTime.now();
        Specification<CrmDeal> spec = base(filter, scope, false);
        // Cờ nguội / chưa có bước tiếp theo thu hẹp cả tóm tắt, để số trên đầu cột khớp với thẻ trong cột khi người dùng bật chúng.
        if (filter.rotting()) spec = spec.and(CrmPipelineSpecs.rotting(now));
        if (filter.noNextStep()) spec = spec.and(CrmPipelineSpecs.noNextStep());
        if (filter.slaBreached()) spec = spec.and(CrmPipelineSpecs.slaBreached());

        Map<CrmStage, Map<String, BigDecimal[]>> sums = new EnumMap<>(CrmStage.class); // [count, total]
        for (Tuple t : grouped(spec, true)) {
            CrmStage stage = t.get(0, CrmStage.class);
            sums.computeIfAbsent(stage, k -> new java.util.LinkedHashMap<>()).put(t.get(1, String.class),
                    new BigDecimal[]{BigDecimal.valueOf(t.get(2, Long.class)), t.get(3, BigDecimal.class)});
        }
        Map<CrmStage, Long> rotting = counts(spec.and(CrmPipelineSpecs.rotting(now)));
        Map<CrmStage, Long> noNext = counts(spec.and(CrmPipelineSpecs.noNextStep()));

        List<StageSummary> out = new ArrayList<>();
        for (CrmStage stage : CrmStage.values()) {
            Map<String, BigDecimal[]> byCurrency = sums.getOrDefault(stage, Map.of());
            long deals = byCurrency.values().stream().mapToLong(a -> a[0].longValue()).sum();
            List<CurrencyTotal> totals = byCurrency.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(e -> new CurrencyTotal(e.getKey(), e.getValue()[1],
                            e.getValue()[1].multiply(BigDecimal.valueOf(stage.probability())).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)))
                    .toList();
            out.add(new StageSummary(stage, stage.probability(), stage.rottingDays(), deals, totals,
                    rotting.getOrDefault(stage, 0L), noNext.getOrDefault(stage, 0L)));
        }
        return new PipelineSummary(out);
    }

    /** SELECT stage[, currency], COUNT(*)[, SUM(value)] ... GROUP BY ... trên cùng điều kiện. */
    private List<Tuple> grouped(Specification<CrmDeal> spec, boolean withCurrency) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Tuple> q = cb.createTupleQuery();
        Root<CrmDeal> root = q.from(CrmDeal.class);
        var where = spec.toPredicate(root, q, cb);
        if (withCurrency) {
            q.multiselect(root.get("stage"), root.get("currency"), cb.count(root), cb.sum(root.<BigDecimal>get("value")))
                    .where(where).groupBy(root.get("stage"), root.get("currency"));
        } else {
            q.multiselect(root.get("stage"), cb.count(root)).where(where).groupBy(root.get("stage"));
        }
        return em.createQuery(q).getResultList();
    }

    private Map<CrmStage, Long> counts(Specification<CrmDeal> spec) {
        return grouped(spec, false).stream().collect(Collectors.toMap(t -> t.get(0, CrmStage.class), t -> t.get(1, Long.class)));
    }

    // ───────────────────────── bảng deal ─────────────────────────

    @Transactional(readOnly = true)
    public PageResult<DealRow> list(DealFilter filter, CrmScope scope, int page, int size, DealSort sort, Sort.Direction dir) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        LocalDateTime now = LocalDateTime.now();
        Specification<CrmDeal> spec = base(filter, scope, true);
        if (filter.rotting()) spec = spec.and(CrmPipelineSpecs.rotting(now));
        if (filter.noNextStep()) spec = spec.and(CrmPipelineSpecs.noNextStep());
        if (filter.slaBreached()) spec = spec.and(CrmPipelineSpecs.slaBreached());

        // Id là khoá phụ: các deal cùng giá trị có thứ tự cố định giữa các trang.
        Sort order = Sort.by(dir, sort.property).and(Sort.by(Sort.Direction.DESC, "id"));
        var result = dealRepository.findAll(spec, PageRequest.of(safePage, safeSize, order));
        List<CrmDeal> deals = result.getContent();

        // Nạp theo lô: ba câu cho cả trang, không câu nào theo từng deal.
        Map<Integer, CrmAccount> accounts = accountRepository.findAllById(deals.stream().map(CrmDeal::getAccountId).distinct().toList())
                .stream().collect(Collectors.toMap(CrmAccount::getId, Function.identity()));
        List<Integer> contactIds = deals.stream().map(CrmDeal::getPrimaryContactId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<Integer, CrmContact> contacts = contactRepository.findAllById(contactIds).stream()
                .collect(Collectors.toMap(CrmContact::getId, Function.identity()));
        Map<Integer, LocalDateTime> nextTask = new java.util.HashMap<>();
        if (!contactIds.isEmpty()) {
            for (Object[] row : taskRepository.earliestOpenDueByContact(contactIds)) {
                nextTask.put((Integer) row[0], (LocalDateTime) row[1]);
            }
        }

        List<DealRow> rows = deals.stream().map(d -> row(d, accounts.get(d.getAccountId()), contacts.get(d.getPrimaryContactId()),
                nextTask.get(d.getPrimaryContactId()), now)).toList();
        return new PageResult<>(rows, safePage, safeSize, result.getTotalElements());
    }

    private static DealRow row(CrmDeal d, CrmAccount account, CrmContact contact, LocalDateTime taskDue, LocalDateTime now) {
        LocalDateTime lastActivity = contact == null ? null : contact.getLastActivityAt();
        LocalDateTime followUp = contact == null ? null : contact.getNextFollowUpAt();
        LocalDateTime next = java.util.stream.Stream.of(taskDue, followUp).filter(java.util.Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(null);
        // Cùng luật với CrmPipelineSpecs.rotting: mốc muộn hơn giữa lúc vào giai đoạn và hoạt động cuối của khách chính.
        LocalDateTime since = lastActivity != null && lastActivity.isAfter(d.getStageEnteredAt()) ? lastActivity : d.getStageEnteredAt();
        Integer limit = d.getStage().rottingDays();
        boolean rotting = d.isOpen() && limit != null && since.isBefore(now.minusDays(limit));
        return new DealRow(d.getId(), d.getAccountId(), account == null ? null : account.getName(), d.getPrimaryContactId(),
                contact == null ? null : firstNonBlank(contact.getContactName(), contact.getCenterName()), d.getOwnerUserId(),
                d.getCountry(), d.getStage(), d.getValue(), d.getCurrency(), d.getExpectedCloseOn(), d.getStageEnteredAt(),
                Duration.between(d.getStageEnteredAt(), d.isOpen() ? now : d.getClosedAt()).toDays(), lastActivity, next,
                d.isOpen() && next == null, rotting,
                contact == null || contact.getSlaStatus() == null ? "NONE" : contact.getSlaStatus().name(),
                contact == null ? null : contact.getSlaDueAt());
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    /** Tên cột sắp xếp từ web; lạ thì 400 thay vì lặng lẽ sắp theo cột khác. */
    public static DealSort parseSort(String raw) {
        if (raw == null || raw.isBlank()) return DealSort.UPDATED;
        try {
            return DealSort.valueOf(raw.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BusinessException("CRM_DEAL_SORT_INVALID", "Cột sắp xếp không hợp lệ: " + raw);
        }
    }
}
