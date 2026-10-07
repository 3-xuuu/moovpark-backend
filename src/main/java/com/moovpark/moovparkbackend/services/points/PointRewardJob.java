package com.moovpark.moovparkbackend.services.points;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.Report.ReportDetailInfo;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository;
import com.moovpark.moovparkbackend.services.points.PointRewardService.GrantOutcome;
import com.moovpark.moovparkbackend.utils.ReportScore;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Job thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13). Chạy 02:00 hằng ngày.
 *
 * <ul>
 *   <li><b>Nộp bài đúng hạn</b>: bài nộp trong {@code app.points.reward-homework-lookback-days} ngày qua (mặc định 7 —
 *       đủ bù vài đêm job không chạy), có hạn nộp, nộp trước hạn và không bị đánh dấu trễ. Kỳ = "sub-&lt;id bài nộp&gt;".</li>
 *   <li><b>Đi học đủ tháng</b>: chỉ chạy ngày 1–5 hằng tháng, xét THÁNG TRƯỚC. Đủ khi trong tháng có ít nhất
 *       {@code min_sessions} buổi có mặt / đi muộn và KHÔNG có buổi vắng không phép (ABSENT) hay xin nghỉ chưa duyệt
 *       (LEAVE_REQUESTED). Nghỉ có phép đã duyệt không mất thưởng. Chạy năm ngày (không chỉ ngày 1) để giáo viên kịp
 *       sửa điểm danh muộn; kỳ "yyyy-MM" nên mỗi bé chỉ thưởng một lần.</li>
 *   <li><b>Báo cáo học tập tốt</b>: báo cáo DUYỆT trong cùng cửa sổ như nộp bài, điểm chung ({@link ReportScore}) đạt
 *       ngưỡng. Kỳ = "report-&lt;id báo cáo&gt;" — sửa rồi duyệt lại không thưởng lần hai.</li>
 * </ul>
 * Điểm danh / bài ở chi nhánh, khu do công ty khác vận hành bị bỏ qua (không nhận điểm thưởng). Mỗi lần thưởng một
 * transaction riêng ({@link PointRewardService#grant}).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PointRewardJob {

    private final PointRewardRuleRepository ruleRepository;
    private final PointRewardService rewardService;
    private final com.moovpark.moovparkbackend.repositories.PointRewardGrantRepository grantRepository;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    @Value("${app.points.reward-homework-lookback-days:7}")
    private int homeworkLookbackDays;

    @Scheduled(cron = "${app.points.reward-cron:0 0 2 * * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        LocalDate today = LocalDate.now(ZoneId.of(zone));
        Map<GrantOutcome, Integer> outcomes = new EnumMap<>(GrantOutcome.class);
        for (PointRewardRule rule : ruleRepository.findByEnabledTrueOrderByRootPartnerIdAscIdAsc()) {
            try {
                if (rule.getRuleType() == PointRewardRuleType.HOMEWORK_ON_TIME) {
                    runHomework(rule, LocalDateTime.now().minusDays(homeworkLookbackDays), outcomes);
                } else if (rule.getRuleType() == PointRewardRuleType.HOMEWORK_SCORE) {
                    runScore(rule, LocalDateTime.now().minusDays(homeworkLookbackDays), outcomes);
                } else if (rule.getRuleType() == PointRewardRuleType.REPORT_SCORE) {
                    runReport(rule, LocalDateTime.now().minusDays(homeworkLookbackDays), outcomes);
                } else if (rule.getRuleType() == PointRewardRuleType.ATTENDANCE_FULL_MONTH && today.getDayOfMonth() <= 5) {
                    runAttendance(rule, YearMonth.from(today).minusMonths(1), outcomes);
                }
            } catch (Exception ex) {
                log.error("Reward rule {} failed: {}", rule.getId(), ex.getMessage());
            }
        }
        if (!outcomes.isEmpty()) log.info("Points reward job: {}", outcomes);
    }

    /**
     * Chủ bấm "Xét thưởng ngay" (admin): chạy mọi luật đang bật của MỘT cây, không chờ 02:00 / ngày 1–5. Nộp bài xét
     * 31 ngày qua; đi học đủ tháng xét {@code attendanceMonth} (bên gọi đã chặn tháng chưa kết thúc). Chống trùng như
     * job — bấm nhiều lần không cộng hai lần.
     */
    public Map<GrantOutcome, Integer> runNowForRoot(Integer rootId, YearMonth attendanceMonth) {
        Map<GrantOutcome, Integer> outcomes = new EnumMap<>(GrantOutcome.class);
        for (PointRewardRule rule : ruleRepository.findByRootPartnerIdOrderByIdAsc(rootId)) {
            if (!rule.isEnabled()) continue;
            if (rule.getRuleType() == PointRewardRuleType.HOMEWORK_ON_TIME) {
                runHomework(rule, LocalDateTime.now().minusDays(31), outcomes);
            } else if (rule.getRuleType() == PointRewardRuleType.HOMEWORK_SCORE) {
                runScore(rule, LocalDateTime.now().minusDays(31), outcomes);
            } else if (rule.getRuleType() == PointRewardRuleType.REPORT_SCORE) {
                runReport(rule, LocalDateTime.now().minusDays(31), outcomes);
            } else if (rule.getRuleType() == PointRewardRuleType.ATTENDANCE_FULL_MONTH) {
                runAttendance(rule, attendanceMonth, outcomes);
            }
        }
        log.info("Points reward run-now: root={}, month={}, {}", rootId, attendanceMonth, outcomes);
        return outcomes;
    }

    /** Xét một luật nộp bài từ mốc {@code since} (public cho test / chạy tay). */
    public void runHomework(PointRewardRule rule, LocalDateTime since, Map<GrantOutcome, Integer> outcomes) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, s.student_id, a.title
                FROM assignment_submissions s
                JOIN assignments a ON a.id = s.assignment_id
                JOIN class_schedules cs ON cs.id = a.class_schedule_id
                JOIN partners p ON p.id = cs.partner_id
                WHERE (p.id = :root OR p.parent_id = :root)
                  AND (p.parent_id IS NULL OR p.operated_by <> 'THIRD_PARTY')
                  AND (:scope = 0 OR cs.partner_id = :scope)
                  AND a.due_at IS NOT NULL
                  AND s.submitted_at IS NOT NULL AND s.submitted_at <= a.due_at AND s.is_late = false
                  AND s.submitted_at >= :since
                ORDER BY s.id
                """)
                .setParameter("root", rule.getRootPartnerId())
                .setParameter("scope", rule.getScopePartnerId() != null ? rule.getScopePartnerId() : 0)
                .setParameter("since", since)
                .getResultList();
        Set<String> granted = grantedKeys(rule, rows.stream().map(r -> "sub-" + ((Number) r[0]).intValue()).toList());
        for (Object[] row : rows) {
            int submissionId = ((Number) row[0]).intValue();
            int studentId = ((Number) row[1]).intValue();
            String title = row[2] != null ? row[2].toString() : "";
            if (alreadyGranted(granted, studentId, "sub-" + submissionId, outcomes)) continue;
            record(outcomes, rewardService.grant(rule, studentId, "sub-" + submissionId,
                    "nộp bài \"%s\" đúng hạn".formatted(title), PointRewardService.Notice.homework()));
        }
    }

    /**
     * Xét luật "bài được điểm tốt": bài CHẤM trong khoảng (graded_at ≥ since), điểm quy về % ≥ ngưỡng
     * ({@link com.moovpark.moovparkbackend.utils.GradePercent}; điểm không đọc được → bỏ qua). Kỳ = "score-&lt;id bài nộp&gt;":
     * chấm lại sau đó không thưởng lần hai.
     */
    public void runScore(PointRewardRule rule, LocalDateTime since, Map<GrantOutcome, Integer> outcomes) {
        int threshold = rule.getMinScorePercent() != null
                ? rule.getMinScorePercent() : PointRewardService.DEFAULT_MIN_SCORE_PERCENT;
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, s.student_id, s.grade
                FROM assignment_submissions s
                JOIN assignments a ON a.id = s.assignment_id
                JOIN class_schedules cs ON cs.id = a.class_schedule_id
                JOIN partners p ON p.id = cs.partner_id
                WHERE (p.id = :root OR p.parent_id = :root)
                  AND (p.parent_id IS NULL OR p.operated_by <> 'THIRD_PARTY')
                  AND (:scope = 0 OR cs.partner_id = :scope)
                  AND s.grade IS NOT NULL AND s.graded_at IS NOT NULL AND s.graded_at >= :since
                ORDER BY s.id
                """)
                .setParameter("root", rule.getRootPartnerId())
                .setParameter("scope", rule.getScopePartnerId() != null ? rule.getScopePartnerId() : 0)
                .setParameter("since", since)
                .getResultList();
        Set<String> granted = grantedKeys(rule, rows.stream().map(r -> "score-" + ((Number) r[0]).intValue()).toList());
        for (Object[] row : rows) {
            String grade = row[2] != null ? row[2].toString().trim() : null;
            Integer percent = com.moovpark.moovparkbackend.utils.GradePercent.of(grade);
            if (percent == null || percent < threshold) continue;
            if (alreadyGranted(granted, ((Number) row[1]).intValue(), "score-" + ((Number) row[0]).intValue(), outcomes)) continue;
            record(outcomes, rewardService.grant(rule, ((Number) row[1]).intValue(),
                    "score-" + ((Number) row[0]).intValue(), "được điểm %s".formatted(grade),
                    PointRewardService.Notice.score(grade)));
        }
    }

    /**
     * Xét luật "báo cáo học tập tốt": báo cáo DUYỆT trong khoảng (approved_at ≥ since), điểm chung ≥ ngưỡng. Báo cáo không
     * có mẫu / không có tiêu chí chấm được thì bỏ qua. Nút của báo cáo = khu / chi nhánh của lớp, không có lớp thì root.
     */
    public void runReport(PointRewardRule rule, LocalDateTime since, Map<GrantOutcome, Integer> outcomes) {
        int threshold = rule.getMinScorePercent() != null
                ? rule.getMinScorePercent() : PointRewardService.DEFAULT_MIN_SCORE_PERCENT;
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT r.id, r.student_id, r.report_template_id, r.detail_results
                FROM reports r
                LEFT JOIN classes c ON c.id = r.class_id
                JOIN partners p ON p.id = COALESCE(c.partner_id, r.root_tenant_id)
                WHERE (p.id = :root OR p.parent_id = :root)
                  AND (p.parent_id IS NULL OR p.operated_by <> 'THIRD_PARTY')
                  AND (:scope = 0 OR p.id = :scope)
                  AND r.status = 'APPROVED' AND r.approved_at IS NOT NULL AND r.approved_at >= :since
                  AND r.student_id IS NOT NULL AND r.report_template_id IS NOT NULL
                ORDER BY r.id
                """)
                .setParameter("root", rule.getRootPartnerId())
                .setParameter("scope", rule.getScopePartnerId() != null ? rule.getScopePartnerId() : 0)
                .setParameter("since", since)
                .getResultList();
        Map<Integer, Map<Integer, String>> criteriaByTemplate = new HashMap<>();
        Set<String> granted = grantedKeys(rule, rows.stream().map(r -> "report-" + ((Number) r[0]).intValue()).toList());
        for (Object[] row : rows) {
            int templateId = ((Number) row[2]).intValue();
            Integer percent = ReportScore.percent(
                    criteriaByTemplate.computeIfAbsent(templateId, this::criteriaOf), parseResults(row[3]));
            if (percent == null || percent < threshold) continue;
            if (alreadyGranted(granted, ((Number) row[1]).intValue(), "report-" + ((Number) row[0]).intValue(), outcomes)) continue;
            record(outcomes, rewardService.grant(rule, ((Number) row[1]).intValue(),
                    "report-" + ((Number) row[0]).intValue(), "báo cáo học tập đạt %d%%".formatted(percent),
                    PointRewardService.Notice.report(percent)));
        }
    }

    /** Kiểu chấm của mọi tiêu chí trong mẫu báo cáo (id tiêu chí → CHECK / STARS / SCALE_1_5 / TEXT). */
    private Map<Integer, String> criteriaOf(Integer templateId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT c.id, c.rating_type
                FROM report_template_criteria c
                JOIN report_template_sections s ON s.id = c.section_id
                WHERE s.template_id = :tid
                """)
                .setParameter("tid", templateId)
                .getResultList();
        Map<Integer, String> out = new HashMap<>();
        for (Object[] r : rows) out.put(((Number) r[0]).intValue(), r[1] != null ? r[1].toString() : null);
        return out;
    }

    private List<ReportDetailInfo> parseResults(Object json) {
        if (json == null) return List.of();
        try {
            return objectMapper.readValue(json.toString(), new TypeReference<List<ReportDetailInfo>>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    /** Xét một luật đi học đủ tháng cho một tháng (public cho test / chạy tay). */
    public void runAttendance(PointRewardRule rule, YearMonth month, Map<GrantOutcome, Integer> outcomes) {
        int minSessions = rule.getMinSessions() != null ? rule.getMinSessions() : PointRewardService.DEFAULT_MIN_SESSIONS;
        @SuppressWarnings("unchecked")
        List<Object> students = entityManager.createNativeQuery("""
                SELECT a.student_id
                FROM attendances a
                JOIN partners p ON p.id = a.partner_id
                WHERE (p.id = :root OR p.parent_id = :root)
                  AND (p.parent_id IS NULL OR p.operated_by <> 'THIRD_PARTY')
                  AND (:scope = 0 OR a.partner_id = :scope)
                  AND a.session_date >= :from AND a.session_date < :to
                GROUP BY a.student_id
                HAVING SUM(CASE WHEN a.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END) >= :minSessions
                   AND SUM(CASE WHEN a.status IN ('ABSENT', 'LEAVE_REQUESTED') THEN 1 ELSE 0 END) = 0
                ORDER BY a.student_id
                """)
                .setParameter("root", rule.getRootPartnerId())
                .setParameter("scope", rule.getScopePartnerId() != null ? rule.getScopePartnerId() : 0)
                .setParameter("from", month.atDay(1))
                .setParameter("to", month.plusMonths(1).atDay(1))
                .setParameter("minSessions", minSessions)
                .getResultList();
        String period = month.toString();
        String label = PointRewardService.monthLabel(period);
        Set<String> granted = grantedKeys(rule, List.of(period));
        for (Object id : students) {
            if (alreadyGranted(granted, ((Number) id).intValue(), period, outcomes)) continue;
            record(outcomes, rewardService.grant(rule, ((Number) id).intValue(), period, "đi học đủ tháng " + label,
                    PointRewardService.Notice.attendance(label)));
        }
    }

    /**
     * Các cặp "studentId|periodKey" đã thưởng của luật, nạp theo lô 1.000 kỳ/câu.
     *
     * <p>WHY: job chạy lại cửa sổ 7/31 ngày mỗi lần, nên phần lớn dòng đã thưởng từ trước — trước đây
     * mỗi dòng 1 câu {@code exists} (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.10). Kết quả đếm
     * {@code ALREADY_GRANTED} giữ nguyên; dòng chưa có trong tập vẫn đi qua {@code grant()}, nơi
     * câu {@code exists} cũ vẫn chặn trùng khi hai lượt chạy chồng nhau.</p>
     */
    private Set<String> grantedKeys(PointRewardRule rule, List<String> periodKeys) {
        Set<String> out = new java.util.HashSet<>();
        List<String> distinct = periodKeys.stream().distinct().toList();
        for (int i = 0; i < distinct.size(); i += 1000) {
            for (Object[] r : grantRepository.findGrantedKeys(rule.getId(), distinct.subList(i, Math.min(i + 1000, distinct.size())))) {
                out.add(r[0] + "|" + r[1]);
            }
        }
        return out;
    }

    private static boolean alreadyGranted(Set<String> granted, int studentId, String periodKey,
                                          Map<GrantOutcome, Integer> outcomes) {
        if (!granted.contains(studentId + "|" + periodKey)) return false;
        record(outcomes, GrantOutcome.ALREADY_GRANTED);
        return true;
    }

    private static void record(Map<GrantOutcome, Integer> outcomes, GrantOutcome outcome) {
        outcomes.merge(outcome, 1, Integer::sum);
    }
}
