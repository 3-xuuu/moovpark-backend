package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.CoachingItem;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Evidence;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.MetricStatus;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Metrics;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.MissingDataClass;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.MissingDataSummary;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Ratio;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Snapshot;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TeacherCoachingSnapshot;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TeacherCoachingSnapshotRepository;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.TeacherCoachingService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TeacherCoachingServiceImpl implements TeacherCoachingService {

    static final int MINIMUM_REVIEWS = 5;
    static final int MINIMUM_COMPLETED_CLASSES = 1;

    @PersistenceContext
    private EntityManager entityManager;
    private final PartnerRepository partnerRepository;
    private final TeacherCoachingSnapshotRepository snapshotRepository;
    private final AiServiceClient aiServiceClient;

    @Override
    @Transactional(readOnly = true)
    public Readiness readiness(Integer rootTenantId, Integer teacherId, LocalDate month) {
        LocalDate effectiveMonth = (month == null ? LocalDate.now() : month).withDayOfMonth(1);
        if (effectiveMonth.isAfter(LocalDate.now().withDayOfMonth(1))) {
            throw new BusinessException("Teacher coaching month cannot be in the future.");
        }
        LocalDate from = effectiveMonth;
        LocalDate toExclusive = effectiveMonth.plusMonths(1);
        LocalDateTime fromAt = from.atStartOfDay();
        LocalDateTime toAt = toExclusive.atStartOfDay();

        ReviewStats reviews = reviewStats(rootTenantId, teacherId, fromAt, toAt);
        long completedClasses = longValue(entityManager.createNativeQuery("""
                SELECT COUNT(*)
                FROM classes c
                WHERE c.teacher_id = :teacherId
                  AND c.closed_at IS NOT NULL
                  AND c.closed_at < :toExclusive
                """)
                .setParameter("teacherId", teacherId)
                .setParameter("toExclusive", toAt)
                .getSingleResult());
        ScheduleStats schedules = scheduleStats(teacherId, from, toExclusive);
        ReportStats reports = reportStats(rootTenantId, teacherId, from, toExclusive);
        AssignmentStats assignments = assignmentStats(teacherId, fromAt, toAt);

        Metrics metrics = new Metrics(
                reviews.count(),
                round(reviews.average()),
                completedClasses,
                schedules.completed(),
                ratio(schedules.onTime(), schedules.withAttendance()),
                ratio(schedules.withNotes(), schedules.completed()),
                round(reports.averageSubmissionDays()),
                round(reports.averageAiDraftEditRate()),
                ratio(assignments.withFeedback(), assignments.graded()),
                new MetricStatus("not_available", "Next-course retention needs a course progression model."));

        List<String> gaps = new ArrayList<>();
        if (reviews.count() < MINIMUM_REVIEWS) gaps.add("INSUFFICIENT_REVIEWS");
        if (completedClasses < MINIMUM_COMPLETED_CLASSES) gaps.add("NO_COMPLETED_CLASS");

        List<Evidence> evidence = new ArrayList<>(evidence(metrics));
        evidence.addAll(reviewTopicEvidence(rootTenantId, teacherId, fromAt, toAt));
        return new Readiness(teacherId, effectiveMonth, from, toExclusive.minusDays(1),
                MINIMUM_REVIEWS, MINIMUM_COMPLETED_CLASSES, gaps.isEmpty(), List.copyOf(gaps),
                metrics, evidence);
    }

    @Override
    @Transactional
    public Snapshot generate(Integer rootTenantId, Integer teacherId, LocalDate month) {
        Readiness readiness = readiness(rootTenantId, teacherId, month);
        // Snapshot tháng là bất biến (unique theo GV/tháng) → tạo giữa tháng thì nửa tháng sau
        // không bao giờ vào coaching. Chỉ cho tạo khi tháng đã khép; readiness vẫn xem được tháng đang chạy.
        if (!readiness.month().isBefore(LocalDate.now().withDayOfMonth(1))) {
            throw new BusinessException("AI_MONTH_NOT_CLOSED", "Coaching can only be generated for a completed month.");
        }
        if (!readiness.ready()) {
            throw new BusinessException("Teacher coaching is not ready: " + String.join(",", readiness.gaps()));
        }
        boolean hasWatch = readiness.evidence().stream().anyMatch(item -> "negative".equals(item.direction()));
        if (!hasWatch) {
            throw new BusinessException("Teacher coaching needs at least one improvement signal.");
        }

        long lockKey = (((long) rootTenantId) << 32) ^ (teacherId * 10_000L) ^ readiness.month().toEpochDay();
        snapshotRepository.lock(lockKey);
        var existing = snapshotRepository.findByRootTenantIdAndTeacherIdAndCoachingMonth(
                rootTenantId, teacherId, readiness.month());
        if (existing.isPresent()) return response(existing.get(), readiness.metrics(), readiness.evidence());

        var root = partnerRepository.findById(rootTenantId)
                .orElseThrow(() -> new BusinessException("Root tenant not found."));
        Map<String, Object> body = aiBody(rootTenantId, teacherId, readiness, normalizeLanguage(root.getSourceLang()));
        JsonNode ai = aiServiceClient.teacherCoaching(body);
        List<CoachingItem> strengths = coachingItems(ai.path("strengths"));
        List<CoachingItem> improvements = coachingItems(ai.path("improvements"));
        String toneNote = ai.path("tone_note").asText("");
        if (strengths.size() != 2 || improvements.isEmpty() || improvements.size() > 2 || toneNote.isBlank()) {
            throw AiServiceException.providerFailed("AI teacher coaching returned invalid content.");
        }

        TeacherCoachingSnapshot saved = snapshotRepository.saveAndFlush(TeacherCoachingSnapshot.builder()
                .rootTenantId(rootTenantId)
                .teacherId(teacherId)
                .coachingMonth(readiness.month())
                .metricsSnapshot(metricsMap(readiness.metrics()))
                .evidenceSnapshot(readiness.evidence().stream().map(this::evidenceMap).toList())
                .strengths(strengths.stream().map(this::coachingMap).toList())
                .improvements(improvements.stream().map(this::coachingMap).toList())
                .toneNote(toneNote)
                .model(ai.path("model").asText(null))
                .promptTokens(ai.path("usage").path("promptTokens").isNumber() ? ai.path("usage").path("promptTokens").asInt() : null)
                .completionTokens(ai.path("usage").path("completionTokens").isNumber() ? ai.path("usage").path("completionTokens").asInt() : null)
                .build());
        return response(saved, readiness.metrics(), readiness.evidence());
    }

    @Override
    @Transactional(readOnly = true)
    public MissingDataSummary missingData(Integer rootTenantId, Integer teacherId, LocalDate month) {
        LocalDate effectiveMonth = (month == null ? LocalDate.now() : month).withDayOfMonth(1);
        if (effectiveMonth.isAfter(LocalDate.now().withDayOfMonth(1))) {
            throw new BusinessException("Missing-data month cannot be in the future.");
        }
        LocalDate toExclusive = effectiveMonth.plusMonths(1);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                WITH active_students AS (
                  SELECT c.id AS class_id, c.class_name, sc.student_id
                  FROM classes c
                  JOIN partners p ON p.id = c.partner_id
                  JOIN student_classes sc ON sc.class_id = c.id AND sc.is_withdrawn = FALSE
                  WHERE c.teacher_id = :teacherId
                    AND (p.id = :rootId OR p.parent_id = :rootId)
                    AND EXISTS (
                      SELECT 1 FROM class_schedules cs
                      WHERE cs.class_id = c.id AND cs.teacher_id = :teacherId
                        AND cs.status = 'COMPLETED'
                        AND cs.date >= :from AND cs.date < :toExclusive
                    )
                ), note_students AS (
                  SELECT DISTINCT cs.class_id, a.student_id
                  FROM class_schedules cs
                  JOIN attendances a ON a.class_schedule_id = cs.id
                  WHERE cs.teacher_id = :teacherId
                    AND cs.status = 'COMPLETED'
                    AND cs.date >= :from AND cs.date < :toExclusive
                    AND (NULLIF(BTRIM(COALESCE(a.note, '')), '') IS NOT NULL
                      OR NULLIF(BTRIM(COALESCE(a.teacher_comment, '')), '') IS NOT NULL)
                )
                SELECT s.class_id, s.class_name, COUNT(*),
                       COUNT(*) FILTER (WHERE n.student_id IS NULL) AS missing_count
                FROM active_students s
                LEFT JOIN note_students n ON n.class_id = s.class_id AND n.student_id = s.student_id
                GROUP BY s.class_id, s.class_name
                HAVING COUNT(*) FILTER (WHERE n.student_id IS NULL) > 0
                ORDER BY missing_count DESC, s.class_name ASC
                """)
                .setParameter("rootId", rootTenantId)
                .setParameter("teacherId", teacherId)
                .setParameter("from", Date.valueOf(effectiveMonth))
                .setParameter("toExclusive", Date.valueOf(toExclusive))
                .getResultList();
        List<MissingDataClass> classes = rows.stream().map(row -> new MissingDataClass(
                ((Number) row[0]).intValue(), String.valueOf(row[1]), longValue(row[2]), longValue(row[3]))).toList();
        int total = classes.stream().mapToInt(item -> Math.toIntExact(item.missingNoteCount())).sum();
        return new MissingDataSummary(teacherId, effectiveMonth, total, classes);
    }

    private static final String TOPIC_PREFIX = "topic:";
    /** Chủ đề GV tác động được; học phí/cơ sở vật chất/khác không đưa vào coaching GV. */
    private static final List<String> COACHING_TOPICS = List.of("TEACHER", "CURRICULUM", "COMMUNICATION", "SCHEDULE", "SAFETY");
    private static final Map<String, String> TOPIC_LABELS = Map.of(
            "TEACHER", "Family feedback: teaching", "CURRICULUM", "Family feedback: lesson content",
            "COMMUNICATION", "Family feedback: communication", "SCHEDULE", "Family feedback: schedule",
            "SAFETY", "Family feedback: safety");

    /**
     * AI_INSIGHTS_PROPOSAL §4.4: chủ đề review đã phân loại ở E2/E3 cho lớp/buổi/GV này trong tháng.
     * BE đếm tích cực/tiêu cực theo chủ đề — AI chỉ được cite id {@code topic:*}, không thấy nội dung review.
     */
    private List<Evidence> reviewTopicEvidence(Integer rootTenantId, Integer teacherId, LocalDateTime from, LocalDateTime toExclusive) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT t.topic,
                       COUNT(*) FILTER (WHERE c.sentiment = 'POSITIVE'),
                       COUNT(*) FILTER (WHERE c.sentiment = 'NEGATIVE')
                FROM satisfaction_feedback_classifications c
                JOIN reviews r ON c.source_type = 'REVIEW' AND c.source_id = CAST(r.id AS varchar)
                CROSS JOIN LATERAL jsonb_array_elements_text(c.topics) AS t(topic)
                WHERE c.status = 'CLASSIFIED'
                  AND r.partner_id = :rootId
                  AND r.created_at >= :from
                  AND r.created_at < :toExclusive
                  AND (
                    (r.target_type = 'TEACHER' AND r.target_id = :teacherId)
                    OR (r.target_type = 'CLASS' AND r.target_id IN (SELECT cl.id FROM classes cl WHERE cl.teacher_id = :teacherId))
                    OR (r.target_type = 'SESSION' AND r.target_id IN (SELECT s.id FROM class_schedules s WHERE s.teacher_id = :teacherId))
                  )
                GROUP BY t.topic
                """)
                .setParameter("rootId", rootTenantId).setParameter("teacherId", teacherId)
                .setParameter("from", from).setParameter("toExclusive", toExclusive)
                .getResultList();
        List<Evidence> items = new ArrayList<>();
        for (Object[] row : rows) {
            String topic = String.valueOf(row[0]);
            if (!COACHING_TOPICS.contains(topic)) continue;
            long positive = longValue(row[1]);
            long negative = longValue(row[2]);
            if (positive + negative == 0) continue;
            String direction = negative > positive ? "negative" : positive > negative ? "positive" : "neutral";
            items.add(new Evidence(TOPIC_PREFIX + topic, "review_topic", TOPIC_LABELS.get(topic), direction,
                    positive + " positive · " + negative + " negative"));
        }
        items.sort(java.util.Comparator.comparing(Evidence::id));
        return items;
    }

    private ReviewStats reviewStats(Integer rootTenantId, Integer teacherId, LocalDateTime from, LocalDateTime toExclusive) {
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT COUNT(*) AS review_count, AVG(r.rating) AS average_rating
                FROM reviews r
                WHERE r.partner_id = :rootId
                  AND r.created_at >= :from
                  AND r.created_at < :toExclusive
                  AND (
                    (r.target_type = 'TEACHER' AND r.target_id = :teacherId)
                    OR (r.target_type = 'CLASS' AND r.target_id IN (
                        SELECT c.id FROM classes c WHERE c.teacher_id = :teacherId
                    ))
                    OR (r.target_type = 'SESSION' AND r.target_id IN (
                        SELECT s.id FROM class_schedules s WHERE s.teacher_id = :teacherId
                    ))
                  )
                """)
                .setParameter("rootId", rootTenantId)
                .setParameter("teacherId", teacherId)
                .setParameter("from", from)
                .setParameter("toExclusive", toExclusive)
                .getSingleResult();
        return new ReviewStats(longValue(row[0]), doubleValue(row[1]));
    }

    private ScheduleStats scheduleStats(Integer teacherId, LocalDate from, LocalDate toExclusive) {
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                WITH sessions AS (
                  SELECT s.id, s.date, s.start_time, s.end_time
                  FROM class_schedules s
                  WHERE s.teacher_id = :teacherId
                    AND s.status = 'COMPLETED'
                    AND s.date >= :from
                    AND s.date < :toExclusive
                ),
                attendance_by_session AS (
                  SELECT a.class_schedule_id,
                         MAX(a.recorded_at) AS recorded_at,
                         COUNT(*) AS attendance_count,
                         COUNT(*) FILTER (
                           WHERE NULLIF(BTRIM(COALESCE(a.note, '')), '') IS NOT NULL
                              OR NULLIF(BTRIM(COALESCE(a.teacher_comment, '')), '') IS NOT NULL
                         ) AS note_count
                  FROM attendances a
                  JOIN sessions s ON s.id = a.class_schedule_id
                  GROUP BY a.class_schedule_id
                )
                SELECT COUNT(s.id) AS completed,
                       COUNT(abs.class_schedule_id) AS with_attendance,
                       COUNT(*) FILTER (
                         WHERE abs.attendance_count > 0
                           AND abs.recorded_at <= (s.date + COALESCE(s.end_time, s.start_time, TIME '23:59'))
                       ) AS on_time,
                       COUNT(*) FILTER (WHERE abs.note_count > 0) AS with_notes
                FROM sessions s
                LEFT JOIN attendance_by_session abs ON abs.class_schedule_id = s.id
                """)
                .setParameter("teacherId", teacherId)
                .setParameter("from", Date.valueOf(from))
                .setParameter("toExclusive", Date.valueOf(toExclusive))
                .getSingleResult();
        return new ScheduleStats(longValue(row[0]), longValue(row[1]), longValue(row[2]), longValue(row[3]));
    }

    private ReportStats reportStats(Integer rootTenantId, Integer teacherId, LocalDate from, LocalDate toExclusive) {
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT AVG(EXTRACT(EPOCH FROM (r.created_at - (r.session_date::timestamp))) / 86400.0)
                         FILTER (WHERE r.period_type = 'SESSION' AND r.session_date IS NOT NULL) AS avg_submit_days,
                       AVG(r.ai_draft_edit_ratio) FILTER (WHERE r.ai_draft_used = TRUE AND r.ai_draft_edit_ratio IS NOT NULL) AS avg_edit_rate
                FROM reports r
                WHERE r.root_tenant_id = :rootId
                  AND r.teacher_id = :teacherId
                  AND r.created_at >= :from
                  AND r.created_at < :toExclusive
                """)
                .setParameter("rootId", rootTenantId)
                .setParameter("teacherId", teacherId)
                .setParameter("from", Date.valueOf(from))
                .setParameter("toExclusive", Date.valueOf(toExclusive))
                .getSingleResult();
        return new ReportStats(doubleValue(row[0]), doubleValue(row[1]));
    }

    private AssignmentStats assignmentStats(Integer teacherId, LocalDateTime from, LocalDateTime toExclusive) {
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                SELECT COUNT(*) FILTER (WHERE sub.graded_at IS NOT NULL) AS graded,
                       COUNT(*) FILTER (
                         WHERE sub.graded_at IS NOT NULL
                           AND NULLIF(BTRIM(COALESCE(sub.feedback, '')), '') IS NOT NULL
                       ) AS with_feedback
                FROM assignment_submissions sub
                JOIN assignments a ON a.id = sub.assignment_id
                WHERE a.teacher_id = :teacherId
                  AND sub.submitted_at >= :from
                  AND sub.submitted_at < :toExclusive
                """)
                .setParameter("teacherId", teacherId)
                .setParameter("from", from)
                .setParameter("toExclusive", toExclusive)
                .getSingleResult();
        return new AssignmentStats(longValue(row[0]), longValue(row[1]));
    }

    private List<Evidence> evidence(Metrics metrics) {
        List<Evidence> items = new ArrayList<>();
        items.add(new Evidence("metric:average_rating", "average_rating", "Average review rating", direction(metrics.averageRating(), 4.0, false), string(metrics.averageRating())));
        items.add(new Evidence("metric:review_count", "review_count", "Review sample size", direction((double) metrics.reviewCount(), (double) MINIMUM_REVIEWS, false), String.valueOf(metrics.reviewCount())));
        items.add(new Evidence("metric:completed_class_count", "completed_class_count", "Completed class count", direction((double) metrics.completedClassCount(), (double) MINIMUM_COMPLETED_CLASSES, false), String.valueOf(metrics.completedClassCount())));
        items.add(new Evidence("metric:attendance_recorded_on_time", "attendance_recorded_on_time", "Attendance recorded on time", direction(metrics.attendanceRecordedOnTime().ratio(), 0.8, false), percent(metrics.attendanceRecordedOnTime())));
        items.add(new Evidence("metric:session_note_coverage", "session_note_coverage", "Session note coverage", direction(metrics.sessionNoteCoverage().ratio(), 0.8, false), percent(metrics.sessionNoteCoverage())));
        items.add(new Evidence("metric:report_submission_timing", "report_submission_timing", "Average session report submission lag", direction(metrics.averageReportSubmissionDays(), 2.0, true), string(metrics.averageReportSubmissionDays())));
        items.add(new Evidence("metric:ai_draft_edit_rate", "ai_draft_edit_rate", "AI draft edit rate", "neutral", string(metrics.averageAiDraftEditRate())));
        items.add(new Evidence("metric:assignment_feedback_coverage", "assignment_feedback_coverage", "Assignment feedback coverage", direction(metrics.assignmentFeedbackCoverage().ratio(), 0.8, false), percent(metrics.assignmentFeedbackCoverage())));
        return List.copyOf(items);
    }

    private Map<String, Object> aiBody(Integer rootTenantId, Integer teacherId, Readiness readiness, String lang) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("root_id", rootTenantId);
        body.put("partner_id", rootTenantId);
        body.put("teacher_id", teacherId);
        body.put("output_lang", lang);
        body.put("month", readiness.month().toString().substring(0, 7));
        body.put("metrics", aiMetrics(readiness.metrics()));
        body.put("metric_signals", readiness.evidence().stream()
                .filter(item -> item.id().startsWith("metric:")).map(item -> Map.<String, Object>of(
                "code", item.metric(),
                "direction", aiDirection(item.direction()),
                "label", item.label(),
                "evidence_id", item.id()
        )).toList());
        body.put("evidence", readiness.evidence().stream().map(item -> Map.<String, Object>of(
                "id", item.id(),
                "kind", item.id().startsWith(TOPIC_PREFIX) ? "REVIEW_TOPIC" : "METRIC",
                "sentiment", aiSentiment(item.direction()),
                "summary", item.label() + ": " + item.value()
        )).toList());
        return body;
    }

    private Map<String, Object> aiMetrics(Metrics metrics) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("review_count", metrics.reviewCount());
        values.put("completed_class_count", metrics.completedClassCount());
        values.put("average_rating", metrics.averageRating());
        values.put("on_time_attendance_rate", ratePercent(metrics.attendanceRecordedOnTime()));
        values.put("session_note_coverage_rate", ratePercent(metrics.sessionNoteCoverage()));
        values.put("report_submission_lag_days", metrics.averageReportSubmissionDays());
        values.put("ai_draft_edit_rate", metrics.averageAiDraftEditRate() == null ? null : round(metrics.averageAiDraftEditRate() * 100.0));
        values.put("student_retention_rate", null);
        values.put("assignment_feedback_rate", ratePercent(metrics.assignmentFeedbackCoverage()));
        return values;
    }

    private Double ratePercent(Ratio ratio) {
        return ratio.ratio() == null ? null : round(ratio.ratio() * 100.0);
    }

    private String aiDirection(String direction) {
        return switch (direction) {
            case "positive" -> "GOOD";
            case "negative" -> "WATCH";
            default -> "NEUTRAL";
        };
    }

    private String aiSentiment(String direction) {
        return switch (direction) {
            case "positive" -> "POSITIVE";
            case "negative" -> "NEGATIVE";
            default -> "NEUTRAL";
        };
    }

    private List<CoachingItem> coachingItems(JsonNode node) {
        if (!node.isArray()) return List.of();
        List<CoachingItem> items = new ArrayList<>();
        node.forEach(item -> items.add(new CoachingItem(
                item.path("title").asText(""),
                strings(item.path("evidence_ids")),
                item.hasNonNull("note") ? item.path("note").asText(null) : null,
                item.hasNonNull("action") ? item.path("action").asText(null) : null
        )));
        return List.copyOf(items);
    }

    private List<String> strings(JsonNode node) {
        if (!node.isArray()) return List.of();
        List<String> values = new ArrayList<>();
        node.forEach(value -> {
            if (value.isTextual()) values.add(value.asText());
        });
        return List.copyOf(values);
    }

    private Snapshot response(TeacherCoachingSnapshot item, Metrics metrics, List<Evidence> evidence) {
        return new Snapshot(item.getId(), item.getTeacherId(), item.getCoachingMonth(), metrics, evidence,
                item.getStrengths().stream().map(this::coachingItem).toList(),
                item.getImprovements().stream().map(this::coachingItem).toList(),
                item.getToneNote(), item.getModel());
    }

    private CoachingItem coachingItem(Map<String, Object> item) {
        Object evidenceIds = item.get("evidenceIds");
        List<String> ids = evidenceIds instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
        return new CoachingItem(stringObject(item.get("title")), ids, stringObject(item.get("note")), stringObject(item.get("action")));
    }

    private Map<String, Object> coachingMap(CoachingItem item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("title", item.title());
        map.put("evidenceIds", item.evidenceIds());
        map.put("note", item.note());
        map.put("action", item.action());
        return map;
    }

    private Map<String, Object> evidenceMap(Evidence item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.id());
        map.put("metric", item.metric());
        map.put("label", item.label());
        map.put("direction", item.direction());
        map.put("value", item.value());
        return map;
    }

    private Map<String, Object> metricsMap(Metrics metrics) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("reviewCount", metrics.reviewCount());
        map.put("averageRating", metrics.averageRating());
        map.put("completedClassCount", metrics.completedClassCount());
        map.put("completedSessionCount", metrics.completedSessionCount());
        map.put("attendanceRecordedOnTime", ratioMap(metrics.attendanceRecordedOnTime()));
        map.put("sessionNoteCoverage", ratioMap(metrics.sessionNoteCoverage()));
        map.put("averageReportSubmissionDays", metrics.averageReportSubmissionDays());
        map.put("averageAiDraftEditRate", metrics.averageAiDraftEditRate());
        map.put("assignmentFeedbackCoverage", ratioMap(metrics.assignmentFeedbackCoverage()));
        map.put("studentRetentionNextCourse", Map.of("status", metrics.studentRetentionNextCourse().status(), "reason", metrics.studentRetentionNextCourse().reason()));
        return map;
    }

    private Map<String, Object> ratioMap(Ratio ratio) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("numerator", ratio.numerator());
        map.put("denominator", ratio.denominator());
        map.put("ratio", ratio.ratio());
        return map;
    }

    private String stringObject(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String normalizeLanguage(String value) {
        String lang = value == null ? "vi" : value.trim().toLowerCase(Locale.ROOT);
        return List.of("vi", "en", "th", "id", "ms", "zh", "fr", "es").contains(lang) ? lang : "vi";
    }

    private Ratio ratio(long numerator, long denominator) {
        return new Ratio(numerator, denominator, denominator == 0 ? null : round(numerator / (double) denominator));
    }

    private String direction(Double value, Double threshold, boolean lowerIsBetter) {
        if (value == null) return "neutral";
        boolean positive = lowerIsBetter ? value <= threshold : value >= threshold;
        return positive ? "positive" : "negative";
    }

    private String percent(Ratio ratio) {
        return ratio.ratio() == null ? "n/a" : Math.round(ratio.ratio() * 100.0) + "%";
    }

    private String string(Double value) {
        return value == null ? "n/a" : String.valueOf(value);
    }

    private Double round(Double value) {
        return value == null ? null : Math.round(value * 100.0) / 100.0;
    }

    private long longValue(Object value) {
        if (value == null) return 0L;
        if (value instanceof BigInteger number) return number.longValue();
        if (value instanceof Number number) return number.longValue();
        return Long.parseLong(String.valueOf(value));
    }

    private Double doubleValue(Object value) {
        if (value == null) return null;
        if (value instanceof BigDecimal number) return number.doubleValue();
        if (value instanceof Number number) return number.doubleValue();
        return Double.valueOf(String.valueOf(value));
    }

    private record ReviewStats(long count, Double average) {}
    private record ScheduleStats(long completed, long withAttendance, long onTime, long withNotes) {}
    private record ReportStats(Double averageSubmissionDays, Double averageAiDraftEditRate) {}
    private record AssignmentStats(long graded, long withFeedback) {}
}
