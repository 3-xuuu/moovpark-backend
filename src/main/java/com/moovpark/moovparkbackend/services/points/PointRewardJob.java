package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository;
import com.moovpark.moovparkbackend.services.points.PointRewardService.GrantOutcome;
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
import java.util.List;
import java.util.Map;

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
    private final EntityManager entityManager;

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
        for (Object[] row : rows) {
            int submissionId = ((Number) row[0]).intValue();
            int studentId = ((Number) row[1]).intValue();
            String title = row[2] != null ? row[2].toString() : "";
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
        for (Object[] row : rows) {
            String grade = row[2] != null ? row[2].toString().trim() : null;
            Integer percent = com.moovpark.moovparkbackend.utils.GradePercent.of(grade);
            if (percent == null || percent < threshold) continue;
            record(outcomes, rewardService.grant(rule, ((Number) row[1]).intValue(),
                    "score-" + ((Number) row[0]).intValue(), "được điểm %s".formatted(grade),
                    PointRewardService.Notice.score(grade)));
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
        for (Object id : students) {
            record(outcomes, rewardService.grant(rule, ((Number) id).intValue(), period, "đi học đủ tháng " + label,
                    PointRewardService.Notice.attendance(label)));
        }
    }

    private static void record(Map<GrantOutcome, Integer> outcomes, GrantOutcome outcome) {
        outcomes.merge(outcome, 1, Integer::sum);
    }
}
