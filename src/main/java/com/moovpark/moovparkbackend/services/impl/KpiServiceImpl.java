package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.TargetVsActual;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.KpiTargetRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.KpiService;
import com.moovpark.moovparkbackend.services.PartnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class KpiServiceImpl implements KpiService {

    private final LeadRepository leadRepository;
    private final LeadStageEventRepository stageEventRepository;
    private final KpiTargetRepository targetRepository;
    private final StaffRepository staffRepository;
    private final PartnerService partnerService;

    private record CallerCtx(Integer partnerId, Integer staffId, StaffRole role, boolean isOwner) {}

    private CallerCtx resolveCaller(User user) {
        Staff staff = staffRepository.findByUserId(user.getId()).orElse(null);
        if (staff != null) {
            return new CallerCtx(staff.getPartnerId(), staff.getId(), staff.getRole(), false);
        }
        Integer partnerId = partnerService.findByUserId(user.getId()).id();
        return new CallerCtx(partnerId, null, null, true);
    }

    // ─────────────────────────── Public API ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public KpiSummary myKpi(User user, String period) {
        CallerCtx ctx = resolveCaller(user);
        YearMonth ym = parsePeriod(period);
        String name = ctx.staffId() != null ? staffName(ctx.staffId()) : "—";
        return computeSummary(ctx.partnerId(), ctx.staffId(), name, ym);
    }

    @Override
    @Transactional(readOnly = true)
    public Leaderboard leaderboard(User user, String period) {
        CallerCtx ctx = resolveCaller(user);
        if (!ctx.isOwner()) {
            throw new BusinessException("Only the school owner can view the leaderboard.");
        }
        YearMonth ym = parsePeriod(period);

        List<Staff> sales = staffRepository.findWithUserByPartnerIdAndRole(ctx.partnerId(), StaffRole.SALES);
        List<KpiSummary> rows = sales.stream()
                .map(s -> computeSummary(ctx.partnerId(), s.getId(),
                        s.getUser() != null ? s.getUser().getFullName() : "—", ym))
                // Xếp hạng: doanh thu giảm dần.
                .sorted((a, b) -> b.revenue().compareTo(a.revenue()))
                .toList();

        return Leaderboard.builder().period(ym.toString()).rows(rows).build();
    }

    @Override
    @Transactional
    public void setTarget(User user, SetTargetRequest request) {
        CallerCtx ctx = resolveCaller(user);
        if (!ctx.isOwner()) {
            throw new BusinessException("Only the school owner can set targets.");
        }
        LocalDate period = parsePeriod(request.period()).atDay(1);
        KpiMetric metric = parseMetric(request.metric());

        KpiTarget target = targetRepository
                .findByPartnerIdAndStaffIdAndPeriodAndMetric(ctx.partnerId(), request.staffId(), period, metric)
                .orElseGet(() -> KpiTarget.builder()
                        .partnerId(ctx.partnerId())
                        .staffId(request.staffId())
                        .period(period)
                        .metric(metric)
                        .build());
        target.setTarget(request.target());
        targetRepository.save(target);
    }

    // ─────────────────────────── Compute ───────────────────────────

    private KpiSummary computeSummary(Integer rootPartnerId, Integer staffId, String staffName, YearMonth ym) {
        List<Lead> all = staffId != null
                ? leadRepository.findAllByRootScopeAndStaff(rootPartnerId, staffId)
                : leadRepository.findAllByRootScope(rootPartnerId);

        // Cohort = lead tạo trong tháng đang xét.
        List<Lead> cohort = all.stream()
                .filter(l -> l.getCreatedAt() != null && YearMonth.from(l.getCreatedAt()).equals(ym))
                .toList();

        int total = cohort.size();
        int won = 0, lost = 0;
        BigDecimal revenue = BigDecimal.ZERO;
        for (Lead l : cohort) {
            if (l.getStage() == LeadStage.WON) {
                won++;
                revenue = revenue.add(l.getExpectedValue() != null ? l.getExpectedValue() : BigDecimal.ZERO);
            } else if (l.getStage() == LeadStage.LOST) {
                lost++;
            }
        }
        int convertRate = total > 0 ? Math.round(won * 100f / total) : 0;

        // Response time + activity từ stage events của cohort.
        List<Integer> leadIds = cohort.stream().map(Lead::getId).toList();
        List<LeadStageEvent> events = leadIds.isEmpty()
                ? List.of()
                : stageEventRepository.findByLeadIdIn(leadIds);

        Integer avgResponse = averageResponseMinutes(events);

        long activity = staffId != null
                ? events.stream().filter(e -> staffId.equals(e.getActorStaffId())).count()
                : events.size();

        List<TargetVsActual> targets = buildTargets(rootPartnerId, staffId, ym.atDay(1),
                won, revenue, convertRate);

        return KpiSummary.builder()
                .staffId(staffId)
                .staffName(staffName)
                .period(ym.toString())
                .totalLeads(total)
                .wonCount(won)
                .lostCount(lost)
                .convertRate(convertRate)
                .revenue(revenue)
                .avgResponseMinutes(avgResponse)
                .activityCount(activity)
                .targets(targets)
                .build();
    }

    /** TB phút NEW→CONTACTED trên các lead có đủ 2 mốc. */
    private Integer averageResponseMinutes(List<LeadStageEvent> events) {
        Map<Integer, List<LeadStageEvent>> byLead = events.stream()
                .collect(Collectors.groupingBy(LeadStageEvent::getLeadId));

        List<Long> diffs = new ArrayList<>();
        for (List<LeadStageEvent> group : byLead.values()) {
            LocalDateTime newAt = firstStageTime(group, LeadStage.NEW);
            LocalDateTime contactedAt = firstStageTime(group, LeadStage.CONTACTED);
            if (newAt != null && contactedAt != null && !contactedAt.isBefore(newAt)) {
                diffs.add(ChronoUnit.MINUTES.between(newAt, contactedAt));
            }
        }
        if (diffs.isEmpty()) return null;
        return (int) Math.round(diffs.stream().mapToLong(Long::longValue).average().orElse(0));
    }

    private LocalDateTime firstStageTime(List<LeadStageEvent> group, LeadStage stage) {
        return group.stream()
                .filter(e -> e.getToStage() == stage && e.getCreatedAt() != null)
                .map(LeadStageEvent::getCreatedAt)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }

    private List<TargetVsActual> buildTargets(Integer partnerId, Integer staffId, LocalDate period,
                                              int won, BigDecimal revenue, int convertRate) {
        List<KpiTarget> rows = staffId != null
                ? targetRepository.findByStaffIdAndPeriod(staffId, period)
                : targetRepository.findByPartnerIdAndPeriod(partnerId, period).stream()
                        .filter(t -> t.getStaffId() == null).toList();

        List<TargetVsActual> out = new ArrayList<>();
        for (KpiTarget t : rows) {
            BigDecimal actual = switch (t.getMetric()) {
                case WON_COUNT -> BigDecimal.valueOf(won);
                case REVENUE -> revenue;
                case CONVERT_RATE -> BigDecimal.valueOf(convertRate);
            };
            Integer pct = null;
            if (t.getTarget() != null && t.getTarget().signum() > 0) {
                pct = actual.multiply(BigDecimal.valueOf(100))
                        .divide(t.getTarget(), 0, RoundingMode.HALF_UP)
                        .intValue();
            }
            out.add(TargetVsActual.builder()
                    .metric(t.getMetric().name())
                    .target(t.getTarget())
                    .actual(actual)
                    .attainmentPct(pct)
                    .build());
        }
        return out;
    }

    // ─────────────────────────── Helpers ───────────────────────────

    private String staffName(Integer staffId) {
        return staffRepository.findById(staffId)
                .map(s -> s.getUser() != null ? s.getUser().getFullName() : null)
                .orElse("—");
    }

    private static YearMonth parsePeriod(String period) {
        if (period == null || period.isBlank()) return YearMonth.now();
        try {
            return YearMonth.parse(period.trim());
        } catch (Exception e) {
            throw new BusinessException("Invalid period (expected yyyy-MM): " + period);
        }
    }

    private static KpiMetric parseMetric(String raw) {
        try {
            return KpiMetric.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException("Invalid KPI metric: " + raw);
        }
    }
}
