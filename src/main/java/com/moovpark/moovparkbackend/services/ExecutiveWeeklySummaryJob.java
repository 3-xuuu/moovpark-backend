package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.enums.PartnerStatus;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.StudentChurnRiskSnapshotRepository;
import com.moovpark.moovparkbackend.services.executive.ExecutiveDashboardService;
import com.moovpark.moovparkbackend.services.executive.MetricDirection;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExecutiveWeeklySummaryJob {
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final LeadRepository leadRepository;
    private final StudentChurnRiskSnapshotRepository churnRiskSnapshotRepository;
    private final ExecutiveDashboardService dashboardService;
    private final AiServiceClient aiServiceClient;
    private final NotificationService notificationService;
    private final PlatformTransactionManager transactionManager;
    private final ObjectMapper objectMapper;

    @PersistenceContext private EntityManager entityManager;

    @Scheduled(cron = "${app.executive.weekly-summary-cron:0 0 8 * * MON}", zone = "${app.executive.weekly-summary-zone:Asia/Ho_Chi_Minh}")
    public void generateWeekly() {
        LocalDate weekStart = LocalDate.now().minusWeeks(1).with(java.time.DayOfWeek.MONDAY);
        java.util.stream.Stream.concat(
                partnerRepository.findByStatusAndIsTrialFalse(PartnerStatus.ACTIVATE).stream(),
                partnerRepository.findByStatusAndIsTrialFalse(PartnerStatus.APPROVED).stream())
                .filter(root -> root.getParentId() == null && root.getUserId() != null)
                .forEach(root -> new TransactionTemplate(transactionManager).executeWithoutResult(status -> generateOne(root, weekStart)));
    }

    /**
     * Thử lại hằng ngày cho tuần vừa qua. Không có job này thì 1 lần lỗi (AI timeout, hết credit
     * rồi nạp thêm…) làm chủ trung tâm mất bản tóm tắt của cả tuần, vì job chính chỉ chạy thứ Hai.
     * An toàn khi chạy lại: claim trong {@link #generateOne} chỉ nhận root chưa có dòng hoặc đang
     * FAILED — root đã READY dừng ngay ở câu INSERT, không gọi AI, không trừ credit.
     */
    @Scheduled(cron = "${app.executive.weekly-summary-retry-cron:0 0 9 * * TUE-SUN}", zone = "${app.executive.weekly-summary-zone:Asia/Ho_Chi_Minh}")
    public void retryFailedWeekly() {
        generateWeekly();
    }

    void generateOne(Partner root, LocalDate weekStart) {
        try {
            int claimed = entityManager.createNativeQuery("""
                    INSERT INTO executive_weekly_summaries(root_tenant_id, week_start, status)
                    VALUES (:rootId, :weekStart, 'GENERATING')
                    ON CONFLICT (root_tenant_id, week_start) DO UPDATE
                    SET status='GENERATING', bullets_json=NULL, model=NULL, updated_at=CURRENT_TIMESTAMP
                    WHERE executive_weekly_summaries.status='FAILED'
                    """).setParameter("rootId", root.getId()).setParameter("weekStart", weekStart).executeUpdate();
            if (claimed == 0) return;
            var owner = userRepository.findById(root.getUserId()).orElseThrow();
            var pulse = dashboardService.getOverview(owner, weekStart, weekStart.plusDays(6));
            List<Map<String, Object>> metrics = new ArrayList<>();
            pulse.metrics().forEach(metric -> {
                Double delta = metric.cell().deltaPercent();
                String direction = delta == null ? "UNKNOWN" : delta > 0.5 ? "UP" : delta < -0.5 ? "DOWN" : "STEADY";
                boolean adverse = delta != null && ((metric.direction() == MetricDirection.HIGHER_IS_BETTER && delta < -0.5)
                        || (metric.direction() == MetricDirection.LOWER_IS_BETTER && delta > 0.5));
                metrics.add(Map.of("code", metric.key().name(), "direction", direction, "status", adverse ? "WATCH" : "NEUTRAL"));
            });
            long leads = leadRepository.countCreatedInRoot(root.getId(), weekStart.atStartOfDay(), weekStart.plusWeeks(1).atStartOfDay());
            long previousLeads = leadRepository.countCreatedInRoot(root.getId(), weekStart.minusWeeks(1).atStartOfDay(), weekStart.atStartOfDay());
            metrics.add(signal("LEADS", leads, previousLeads, false));
            long risks = churnRiskSnapshotRepository.countByRootTenantIdAndAssessmentWeek(root.getId(), weekStart);
            long previousRisks = churnRiskSnapshotRepository.countByRootTenantIdAndAssessmentWeek(root.getId(), weekStart.minusWeeks(1));
            metrics.add(signal("CHURN_RISK", risks, previousRisks, true));
            while (metrics.size() < 5) metrics.add(Map.of("code", "NO_DATA_" + metrics.size(), "direction", "UNKNOWN", "status", "NEUTRAL"));
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("root_id", root.getId());
            request.put("partner_id", root.getId());
            request.put("output_lang", supportedLang(root.getSourceLang()));
            request.put("week_start", weekStart.toString());
            request.put("week_end", weekStart.plusDays(6).toString());
            request.put("metrics", metrics);
            JsonNode result = aiServiceClient.executiveWeeklySummary(request);
            String bullets = objectMapper.writeValueAsString(result.path("bullets"));
            entityManager.createNativeQuery("""
                    UPDATE executive_weekly_summaries SET status='READY', bullets_json=:bullets,
                    model=:model, updated_at=CURRENT_TIMESTAMP WHERE root_tenant_id=:rootId AND week_start=:weekStart
                    """).setParameter("bullets", bullets).setParameter("model", result.path("model").asText(""))
                    .setParameter("rootId", root.getId()).setParameter("weekStart", weekStart).executeUpdate();
            String message = result.path("bullets").findValuesAsText("text").stream().map(text -> "• " + text).reduce((a, b) -> a + "\n" + b).orElse("");
            notificationService.notifyStaffUser(root.getId(), root.getUserId(), StaffNotice.EXECUTIVE_WEEKLY_SUMMARY, message, "/weekly-summary");
        } catch (Exception error) {
            log.error("Executive weekly summary failed (rootId={}): {}", root.getId(), error.getMessage());
            entityManager.createNativeQuery("UPDATE executive_weekly_summaries SET status='FAILED', updated_at=CURRENT_TIMESTAMP WHERE root_tenant_id=:rootId AND week_start=:weekStart")
                    .setParameter("rootId", root.getId()).setParameter("weekStart", weekStart).executeUpdate();
        }
    }

    private String supportedLang(String lang) {
        return List.of("vi", "en", "th", "id", "ms", "zh", "fr", "es").contains(lang) ? lang : "en";
    }

    private Map<String, Object> signal(String code, long current, long previous, boolean lowerIsBetter) {
        String direction = current > previous ? "UP" : current < previous ? "DOWN" : "STEADY";
        boolean adverse = lowerIsBetter ? current > previous : current < previous;
        return Map.of("code", code, "direction", direction, "status", adverse ? "WATCH" : "NEUTRAL");
    }
}
