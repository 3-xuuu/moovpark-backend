package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.BranchReadiness;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.Dashboard;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.TopicMetric;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.BranchMetric;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.SourceMetric;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.ClassMetric;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.FeedbackExample;
import com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.MonthlySummary;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassSchedule;
import com.moovpark.moovparkbackend.models.SatisfactionFeedbackClassification;
import com.moovpark.moovparkbackend.models.SatisfactionMonthlySummary;
import com.moovpark.moovparkbackend.models.enums.SatisfactionSentiment;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassScheduleRepository;
import com.moovpark.moovparkbackend.repositories.ReviewRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionFeedbackClassificationRepository;
import com.moovpark.moovparkbackend.repositories.SatisfactionMonthlySummaryRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.SatisfactionInsightService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SatisfactionInsightServiceImpl implements SatisfactionInsightService {

    static final int MINIMUM_COMMENTS = 10;
    static final int MAX_PERIOD_DAYS = 366;

    private final ReviewRepository reviewRepository;
    private final PartnerRepository partnerRepository;
    private final ClassRepository classRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final SatisfactionFeedbackClassificationRepository classificationRepository;
    private final SatisfactionMonthlySummaryRepository monthlySummaryRepository;
    private final AiServiceClient aiServiceClient;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public Readiness readiness(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                               LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to == null ? LocalDate.now() : to;
        LocalDate effectiveFrom = from == null ? effectiveTo.minusDays(29) : from;
        validatePeriod(effectiveFrom, effectiveTo);
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);

        var rows = reviewRepository.satisfactionReadiness(
                rootTenantId, branchId, effectiveFrom.atStartOfDay(), effectiveTo.plusDays(1).atStartOfDay());
        Map<Integer, String> branchNames = partnerRepository.findAllById(
                        rows.stream().map(ReviewRepository.SatisfactionReadinessRow::getBranchId).distinct().toList())
                .stream().collect(Collectors.toMap(Partner::getId, Partner::getName));

        List<BranchReadiness> branches = rows.stream()
                .map(row -> new BranchReadiness(
                        row.getBranchId(), branchNames.get(row.getBranchId()), value(row.getTotalRatings()),
                        value(row.getCommentCount()), value(row.getLowRatingCount()), round(row.getAverageRating()),
                        value(row.getCommentCount()) >= MINIMUM_COMMENTS))
                .toList();
        long totalRatings = branches.stream().mapToLong(BranchReadiness::totalRatings).sum();
        long commentCount = branches.stream().mapToLong(BranchReadiness::commentCount).sum();
        long lowRatingCount = branches.stream().mapToLong(BranchReadiness::lowRatingCount).sum();
        long ratingSum = rows.stream().mapToLong(row -> value(row.getRatingSum())).sum();
        Double averageRating = totalRatings == 0 ? null : round(ratingSum / (double) totalRatings);

        List<String> gaps = new ArrayList<>();
        if (totalRatings == 0) gaps.add("NO_RATINGS");
        if (commentCount < MINIMUM_COMMENTS) gaps.add("INSUFFICIENT_COMMENTS");
        return new Readiness(effectiveFrom, effectiveTo, MINIMUM_COMMENTS, totalRatings, commentCount,
                lowRatingCount, averageRating, gaps.isEmpty(), List.copyOf(gaps), branches);
    }

    @Override
    @Transactional(readOnly = true)
    public Dashboard dashboard(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId,
                               LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to == null ? LocalDate.now() : to;
        LocalDate effectiveFrom = from == null ? effectiveTo.withDayOfMonth(1) : from;
        validatePeriod(effectiveFrom, effectiveTo);
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);
        List<SatisfactionFeedbackClassification> rows = classified(rootTenantId, branchId, effectiveFrom, effectiveTo);
        Map<Integer, String> names = partnerRepository.findAllById(rows.stream().map(SatisfactionFeedbackClassification::getBranchId)
                .filter(java.util.Objects::nonNull).distinct().toList()).stream().collect(Collectors.toMap(Partner::getId, Partner::getName));
        List<TopicMetric> topics = topicMetrics(rows);
        List<BranchMetric> branches = rows.stream().collect(Collectors.groupingBy(row -> row.getBranchId() == null ? rootTenantId : row.getBranchId()))
                .entrySet().stream().map(entry -> new BranchMetric(entry.getKey(), names.getOrDefault(entry.getKey(), entry.getKey().equals(rootTenantId) ? "Root" : "Branch"), entry.getValue().size(),
                        entry.getValue().stream().filter(row -> row.getSentiment() == SatisfactionSentiment.NEGATIVE).count(), average(entry.getValue())))
                .sorted(Comparator.comparingLong(BranchMetric::total).reversed()).toList();
        List<SourceMetric> sources = rows.stream().collect(Collectors.groupingBy(row -> row.getSourceType().name(), Collectors.counting()))
                .entrySet().stream().map(entry -> new SourceMetric(entry.getKey(), entry.getValue())).sorted(Comparator.comparingLong(SourceMetric::count).reversed()).toList();
        List<Integer> sessionIds = rows.stream()
                .filter(row -> "SESSION".equals(row.getTargetType()) && row.getTargetId() != null)
                .map(SatisfactionFeedbackClassification::getTargetId).distinct().toList();
        Map<Integer, Integer> sessionClassIds = classScheduleRepository.findAllById(sessionIds).stream()
                .filter(schedule -> schedule.getClassId() != null)
                .collect(Collectors.toMap(ClassSchedule::getId, ClassSchedule::getClassId));
        Map<Integer, List<SatisfactionFeedbackClassification>> classRows = new LinkedHashMap<>();
        for (SatisfactionFeedbackClassification row : rows) {
            Integer rowClassId = classId(row, sessionClassIds);
            if (rowClassId != null) {
                classRows.computeIfAbsent(rowClassId, ignored -> new ArrayList<>()).add(row);
            }
        }
        Map<Integer, String> classNames = classRepository.findAllById(classRows.keySet()).stream()
                .collect(Collectors.toMap(ClassEntity::getId, ClassEntity::getClassName));
        List<ClassMetric> classes = classRows.entrySet().stream()
                .map(entry -> new ClassMetric(entry.getKey(), classNames.get(entry.getKey()), entry.getValue().size(),
                        count(entry.getValue(), SatisfactionSentiment.NEGATIVE), average(entry.getValue())))
                .sorted(Comparator.comparingLong(ClassMetric::total).reversed()).toList();
        List<FeedbackExample> examples = rows.stream().sorted(Comparator.comparing(SatisfactionFeedbackClassification::getFeedbackAt).reversed())
                .limit(30).map(this::example).toList();
        LocalDate month = effectiveFrom.withDayOfMonth(1);
        MonthlySummary summary = effectiveFrom.getMonth() == effectiveTo.getMonth() && effectiveFrom.getYear() == effectiveTo.getYear()
                ? findSummary(rootTenantId, branchId, month).map(this::response).orElse(null) : null;
        return new Dashboard(effectiveFrom, effectiveTo, rows.size(), count(rows, SatisfactionSentiment.POSITIVE),
                count(rows, SatisfactionSentiment.NEUTRAL), count(rows, SatisfactionSentiment.NEGATIVE), average(rows), topics, branches, classes, sources, examples, summary);
    }

    @Override
    @Transactional
    public MonthlySummary generateMonthlySummary(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId, LocalDate month) {
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);
        if (month == null) throw new BusinessException("Summary month is required.");
        LocalDate first = month.withDayOfMonth(1);
        // Bản tóm tắt tháng bất biến (unique + 4 credit) → chỉ tạo khi tháng đã khép, nếu không phản hồi
        // của phần còn lại trong tháng sẽ không bao giờ vào bản tóm tắt (AI_INSIGHTS_PROPOSAL §0, việc mở Phase E).
        if (!first.isBefore(LocalDate.now().withDayOfMonth(1))) {
            throw new BusinessException("AI_MONTH_NOT_CLOSED", "Satisfaction summary can only be generated for a completed month.");
        }
        long lockKey = (((long) rootTenantId) << 32) ^ ((branchId == null ? 0 : branchId) * 10_000L) ^ first.toEpochDay();
        monthlySummaryRepository.lock(lockKey);
        var existing = findSummary(rootTenantId, branchId, first);
        if (existing.isPresent()) return response(existing.get());
        List<SatisfactionFeedbackClassification> rows = classified(rootTenantId, branchId, first, first.plusMonths(1).minusDays(1));
        if (rows.size() < MINIMUM_COMMENTS) {
            throw new BusinessException("At least " + MINIMUM_COMMENTS + " classified feedback items are required.");
        }
        List<TopicMetric> topicMetrics = topicMetrics(rows);
        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("total", rows.size()); metrics.put("positive", count(rows, SatisfactionSentiment.POSITIVE));
        metrics.put("neutral", count(rows, SatisfactionSentiment.NEUTRAL)); metrics.put("negative", count(rows, SatisfactionSentiment.NEGATIVE));
        metrics.put("average_rating", average(rows));
        metrics.put("topics", topicMetrics.stream().map(metric -> Map.of(
                "topic", metric.topic(), "count", metric.count(), "positive", metric.positive(),
                "neutral", metric.neutral(), "negative", metric.negative())).toList());
        List<Map<String, Object>> examples = rows.stream()
                // Summary NULL = đã xoá theo yêu cầu xoá dữ liệu → không đưa làm phản hồi tiêu biểu.
                .filter(row -> row.getSummary() != null && !row.getSummary().isBlank())
                .sorted(Comparator.comparing(SatisfactionFeedbackClassification::getFeedbackAt).reversed())
                .limit(30).map(row -> Map.<String, Object>of(
                "id", sourceId(row), "topics", row.getTopics(), "sentiment", row.getSentiment().name(), "summary", row.getSummary())).toList();
        Partner outputPartner = partnerRepository.findById(branchId == null ? rootTenantId : branchId).orElseThrow();
        var body = new LinkedHashMap<String, Object>();
        body.put("root_id", rootTenantId); body.put("partner_id", branchId == null ? rootTenantId : branchId);
        body.put("output_lang", normalizeLanguage(outputPartner.getSourceLang())); body.put("month", first.toString().substring(0, 7));
        body.put("metrics", metrics); body.put("examples", examples);
        var ai = aiServiceClient.satisfactionSummary(body);
        List<String> topPraises = strings(ai.path("top_praises"), "top_praises", 0, 3);
        List<String> recurringIssues = strings(ai.path("recurring_issues"), "recurring_issues", 0, 3);
        List<String> representativeIds = strings(ai.path("representative_quote_ids"), "representative_quote_ids", 2, 3);
        Set<String> allowedIds = examples.stream().map(item -> String.valueOf(item.get("id"))).collect(Collectors.toSet());
        if (new HashSet<>(representativeIds).size() != representativeIds.size()
                || representativeIds.stream().anyMatch(id -> !allowedIds.contains(id))) {
            throw AiServiceException.providerFailed("AI satisfaction summary returned invalid representative feedback IDs.");
        }
        SatisfactionMonthlySummary saved = monthlySummaryRepository.saveAndFlush(SatisfactionMonthlySummary.builder()
                .rootTenantId(rootTenantId).branchId(branchId).summaryMonth(first)
                .topPraises(topPraises).recurringIssues(recurringIssues)
                .representativeSourceIds(representativeIds).model(ai.path("model").asText(null))
                .promptTokens(ai.path("usage").path("promptTokens").isNumber() ? ai.path("usage").path("promptTokens").asInt() : null)
                .completionTokens(ai.path("usage").path("completionTokens").isNumber() ? ai.path("usage").path("completionTokens").asInt() : null).build());
        return response(saved);
    }

    private List<SatisfactionFeedbackClassification> classified(Integer rootId, Integer branchId, LocalDate from, LocalDate to) {
        if (branchId == null) {
            return classificationRepository.findByRootTenantIdAndStatusAndFeedbackAtGreaterThanEqualAndFeedbackAtLessThanOrderByFeedbackAtAsc(
                    rootId, "CLASSIFIED", from.atStartOfDay(), to.plusDays(1).atStartOfDay());
        }
        return classificationRepository.findByRootTenantIdAndBranchIdAndStatusAndFeedbackAtGreaterThanEqualAndFeedbackAtLessThanOrderByFeedbackAtAsc(
                rootId, branchId, "CLASSIFIED", from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }
    private List<TopicMetric> topicMetrics(List<SatisfactionFeedbackClassification> rows) {
        return rows.stream().flatMap(row -> row.getTopics().stream().distinct().map(topic -> Map.entry(topic, row.getSentiment())))
                .collect(Collectors.groupingBy(Map.Entry::getKey)).entrySet().stream().map(entry -> new TopicMetric(entry.getKey(), entry.getValue().size(),
                        entry.getValue().stream().filter(value -> value.getValue() == SatisfactionSentiment.POSITIVE).count(),
                        entry.getValue().stream().filter(value -> value.getValue() == SatisfactionSentiment.NEUTRAL).count(),
                        entry.getValue().stream().filter(value -> value.getValue() == SatisfactionSentiment.NEGATIVE).count()))
                .sorted(Comparator.comparingLong(TopicMetric::count).reversed()).toList();
    }
    private long count(List<SatisfactionFeedbackClassification> rows, SatisfactionSentiment sentiment) { return rows.stream().filter(row -> row.getSentiment() == sentiment).count(); }
    private Double average(List<SatisfactionFeedbackClassification> rows) { var ratings = rows.stream().map(SatisfactionFeedbackClassification::getRating).filter(java.util.Objects::nonNull).toList(); return ratings.isEmpty() ? null : round(ratings.stream().mapToInt(Integer::intValue).average().orElse(0)); }
    private Integer classId(SatisfactionFeedbackClassification row, Map<Integer, Integer> sessionClassIds) {
        if (row.getTargetId() == null) return null;
        if ("CLASS".equals(row.getTargetType())) return row.getTargetId();
        if ("SESSION".equals(row.getTargetType())) return sessionClassIds.get(row.getTargetId());
        return null;
    }
    private String sourceId(SatisfactionFeedbackClassification row) { return row.getSourceType() + ":" + row.getSourceId(); }
    private FeedbackExample example(SatisfactionFeedbackClassification row) { return new FeedbackExample(sourceId(row), row.getBranchId(), row.getRating(), row.getTopics(), row.getSentiment().name(), row.getSummary(), row.getFeedbackAt().toLocalDate()); }
    private java.util.Optional<SatisfactionMonthlySummary> findSummary(Integer root, Integer branch, LocalDate month) { return branch == null ? monthlySummaryRepository.findByRootTenantIdAndBranchIdIsNullAndSummaryMonth(root, month) : monthlySummaryRepository.findByRootTenantIdAndBranchIdAndSummaryMonth(root, branch, month); }
    private MonthlySummary response(SatisfactionMonthlySummary item) { return new MonthlySummary(item.getId(), item.getSummaryMonth(), item.getTopPraises(), item.getRecurringIssues(), item.getRepresentativeSourceIds(), item.getModel()); }
    private List<String> strings(com.fasterxml.jackson.databind.JsonNode node, String field, int minimum, int maximum) {
        if (!node.isArray() || node.size() < minimum || node.size() > maximum) {
            throw AiServiceException.providerFailed("AI satisfaction summary returned invalid " + field + ".");
        }
        List<String> values = new ArrayList<>();
        node.forEach(value -> {
            if (!value.isTextual() || value.asText().isBlank()) {
                throw AiServiceException.providerFailed("AI satisfaction summary returned invalid " + field + ".");
            }
            values.add(value.asText().trim());
        });
        return List.copyOf(values);
    }
    private String normalizeLanguage(String value) { String lang = value == null ? "en" : value.trim().toLowerCase(Locale.ROOT); return List.of("vi", "en", "th", "id", "ms", "zh", "fr", "es").contains(lang) ? lang : "en"; }

    private void validatePeriod(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new BusinessException("Satisfaction period start must not be after end.");
        if (from.plusDays(MAX_PERIOD_DAYS - 1L).isBefore(to)) {
            throw new BusinessException("Satisfaction period cannot exceed 366 days.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.CourseSurveyStats courseSurveyStats(
            Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId, LocalDate from, LocalDate to) {
        LocalDate effectiveTo = to == null ? LocalDate.now() : to;
        LocalDate effectiveFrom = from == null ? effectiveTo.withDayOfMonth(1) : from;
        validatePeriod(effectiveFrom, effectiveTo);
        Integer branchId = effectiveBranch(rootTenantId, callerBranchId, requestedBranchId);
        // Tỉ lệ phản hồi tính theo ngày GỬI: khảo sát gửi cuối tháng mà trả lời đầu tháng sau vẫn thuộc tháng gửi.
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT COUNT(*),
                       COUNT(*) FILTER (WHERE status = 'ANSWERED'),
                       COUNT(*) FILTER (WHERE status = 'PENDING'),
                       COUNT(*) FILTER (WHERE status = 'EXPIRED'),
                       AVG(overall_rating) FILTER (WHERE status = 'ANSWERED'),
                       AVG(teacher_rating) FILTER (WHERE status = 'ANSWERED'),
                       COUNT(*) FILTER (WHERE continue_intent = 'YES'),
                       COUNT(*) FILTER (WHERE continue_intent = 'MAYBE'),
                       COUNT(*) FILTER (WHERE continue_intent = 'NO')
                FROM course_end_surveys
                WHERE root_tenant_id = :rootId
                  AND (CAST(:branchId AS integer) IS NULL OR branch_id = :branchId)
                  AND sent_at >= :from AND sent_at < :toExclusive
                """).setParameter("rootId", rootTenantId).setParameter("branchId", branchId)
                .setParameter("from", effectiveFrom.atStartOfDay()).setParameter("toExclusive", effectiveTo.plusDays(1).atStartOfDay())
                .getSingleResult();
        long sent = value((Number) row[0]);
        long answered = value((Number) row[1]);
        return new com.moovpark.moovparkbackend.dto.response.SatisfactionInsightResponses.CourseSurveyStats(
                effectiveFrom, effectiveTo, sent, answered, value((Number) row[2]), value((Number) row[3]),
                sent == 0 ? null : round(answered * 100.0 / sent),
                row[4] == null ? null : round(((Number) row[4]).doubleValue()),
                row[5] == null ? null : round(((Number) row[5]).doubleValue()),
                value((Number) row[6]), value((Number) row[7]), value((Number) row[8]));
    }

    private Integer effectiveBranch(Integer rootTenantId, Integer callerBranchId, Integer requestedBranchId) {
        if (callerBranchId != null && requestedBranchId != null && !callerBranchId.equals(requestedBranchId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        if (callerBranchId == null && requestedBranchId != null
                && !partnerRepository.existsByIdAndParentId(requestedBranchId, rootTenantId)) {
            throw new ForbiddenException("The requested branch is outside your scope.");
        }
        return callerBranchId == null ? requestedBranchId : callerBranchId;
    }

    private long value(Number value) {
        return value == null ? 0L : value.longValue();
    }

    private Double round(Double value) {
        return value == null ? null : Math.round(value * 10.0) / 10.0;
    }
}
