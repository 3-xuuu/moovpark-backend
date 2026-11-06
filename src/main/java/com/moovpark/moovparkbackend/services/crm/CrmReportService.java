package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityCounts;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityOwner;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityPoint;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityRates;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivityReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ActivitySnapshot;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignCounts;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignCountry;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignPoint;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignRates;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignTop;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.CampaignReplySla;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelConversion;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelCohort;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.FunnelReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LifecycleCount;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostBreakdown;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostReason;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostReasonsReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.LostTotals;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineFlow;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineOpen;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineQuotes;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.PipelineStage;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.QuoteApprovalTime;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.QuoteDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.QuoteFlow;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.QuotePending;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.Rate;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ReportMeta;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ReportPeriod;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.ResponseTimeReport;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.SlaBreakdown;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.SlaDeltas;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.SlaTotals;
import com.moovpark.moovparkbackend.dto.response.CrmReportResponses.StageTouch;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.CrmLifecycle;
import com.moovpark.moovparkbackend.models.enums.CrmStage;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Báo cáo 3 tầng (Phase 6, slice 1). Validate kỳ theo múi giờ người xem, dựng kỳ trước cùng số ngày rồi gộp số liệu từ
 * {@link CrmReportQueries}: tiền tách VND/USD, tỷ lệ mẫu số 0 → null, chênh lệch so với kỳ trước.
 *
 * <p>Phạm vi do controller truyền vào từ {@code CrmAccessGuard}. {@code scope == null} trả báo cáo RỖNG, không mặc định
 * toàn cầu: quên truyền phạm vi là lỗi lập trình, đóng còn hơn mở.</p>
 */
@Service
@RequiredArgsConstructor
public class CrmReportService {

    private static final List<CrmStage> OPEN_STAGES = List.of(CrmStage.NEW, CrmStage.CONTACTED, CrmStage.DEMO,
            CrmStage.PROPOSAL);
    private static final List<CrmStage> FUNNEL_STAGES = List.of(CrmStage.NEW, CrmStage.CONTACTED, CrmStage.DEMO,
            CrmStage.PROPOSAL, CrmStage.WON);

    private final CrmReportQueries queries;
    private final CrmViewerZone viewerZone;
    private final CrmLeadConfig leadConfig;
    private final CrmScopeService scopeService;

    // ───────────────────────── pipeline ─────────────────────────

    @Transactional(readOnly = true)
    public PipelineReport pipeline(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                                   String country) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        PipelineOpen open = open(queries.pipelineOpen(scope, filter));
        PipelineFlow flow = flow(queries.pipelineFlow(scope, window, filter));
        PipelineFlow previous = flow(queries.pipelineFlow(scope, window.previous(), filter));
        PipelineDeltas deltas = new PipelineDeltas(
                CrmReportMath.delta(flow.created(), previous.created()),
                CrmReportMath.delta(flow.won(), previous.won()),
                CrmReportMath.delta(flow.lost(), previous.lost()),
                difference(flow.winRate().rate(), previous.winRate().rate()),
                difference(flow.averageCycleDays(), previous.averageCycleDays()));
        return new PipelineReport(meta(window, scope), open, flow, previous, deltas,
                quotes(scope, window, filter));
    }

    private PipelineOpen open(List<CrmReportQueries.StageValue> rows) {
        Map<CrmStage, Map<String, BigDecimal>> stageMoney = new EnumMap<>(CrmStage.class);
        Map<CrmStage, Long> stageCount = new EnumMap<>(CrmStage.class);
        Map<String, BigDecimal> totalMoney = new LinkedHashMap<>();
        long totalDeals = 0;
        for (CrmReportQueries.StageValue row : rows) {
            CrmStage stage = CrmStage.valueOf(row.stage());
            stageMoney.computeIfAbsent(stage, k -> new LinkedHashMap<>())
                    .merge(row.currency(), CrmReportMath.money(row.amount()), BigDecimal::add);
            stageCount.merge(stage, row.count(), Long::sum);
            CrmReportMath.addMoney(totalMoney, row.currency(), row.amount());
            totalDeals += row.count();
        }
        List<PipelineStage> stages = new ArrayList<>();
        Map<String, BigDecimal> totalWeighted = new LinkedHashMap<>();
        for (CrmStage stage : OPEN_STAGES) {
            Map<String, BigDecimal> money = stageMoney.getOrDefault(stage, Map.of());
            Map<String, BigDecimal> weighted = new LinkedHashMap<>();
            money.forEach((currency, amount) -> weighted.put(currency, CrmReportMath.weighted(amount, stage.probability())));
            weighted.forEach((currency, amount) -> CrmReportMath.addMoney(totalWeighted, currency, amount));
            stages.add(new PipelineStage(stage.name(), stageCount.getOrDefault(stage, 0L), CrmReportMath.money(money),
                    CrmReportMath.money(weighted)));
        }
        return new PipelineOpen(totalDeals, CrmReportMath.money(totalMoney), CrmReportMath.money(totalWeighted), stages);
    }

    private PipelineFlow flow(List<CrmReportQueries.FlowCurrency> rows) {
        long created = 0;
        long won = 0;
        long lost = 0;
        double cycleWeighted = 0;
        long cycleSamples = 0;
        Map<String, BigDecimal> createdMoney = new LinkedHashMap<>();
        Map<String, BigDecimal> wonMoney = new LinkedHashMap<>();
        Map<String, BigDecimal> lostMoney = new LinkedHashMap<>();
        for (CrmReportQueries.FlowCurrency row : rows) {
            created += row.created();
            won += row.won();
            lost += row.lost();
            CrmReportMath.addMoney(createdMoney, row.currency(), row.createdValue());
            CrmReportMath.addMoney(wonMoney, row.currency(), row.wonValue());
            CrmReportMath.addMoney(lostMoney, row.currency(), row.lostValue());
            if (row.averageCycleDays() != null) {
                long n = row.won() + row.lost();
                cycleWeighted += row.averageCycleDays() * n;
                cycleSamples += n;
            }
        }
        Double avgCycle = cycleSamples == 0 ? null : round(cycleWeighted / cycleSamples);
        return new PipelineFlow(created, won, lost, CrmReportMath.money(createdMoney), CrmReportMath.money(wonMoney),
                CrmReportMath.money(lostMoney), CrmReportMath.rate(won, won + lost), avgCycle);
    }

    // ───────────────────────── pipeline: báo giá ─────────────────────────

    private PipelineQuotes quotes(CrmScope scope, ReportWindow window, CrmReportQueries.Filter filter) {
        long pendingL1 = 0;
        long pendingL2 = 0;
        Map<String, BigDecimal> pendingValue = new LinkedHashMap<>();
        for (CrmReportQueries.QuotePendingRaw row : queries.quotePending(scope, filter)) {
            pendingL1 += row.pendingL1();
            pendingL2 += row.pendingL2();
            CrmReportMath.addMoney(pendingValue, row.currency(), row.value());
        }
        QuoteFlow flow = quoteFlow(queries.quoteFlow(scope, window, filter));
        QuoteFlow previous = quoteFlow(queries.quoteFlow(scope, window.previous(), filter));
        CrmReportQueries.QuoteApprovalRaw approval = queries.quoteApprovalTime(scope, window, filter);
        return new PipelineQuotes(new QuotePending(pendingL1, pendingL2, CrmReportMath.money(pendingValue)), flow,
                new QuoteApprovalTime(approval.sample(), hours(approval.p50Hours()), hours(approval.p90Hours())),
                previous, new QuoteDeltas(CrmReportMath.delta(flow.created(), previous.created()),
                CrmReportMath.delta(flow.sent(), previous.sent()),
                CrmReportMath.delta(flow.accepted(), previous.accepted())));
    }

    private static QuoteFlow quoteFlow(CrmReportQueries.QuoteFlowRaw raw) {
        return new QuoteFlow(raw.created(), raw.sent(), raw.accepted());
    }

    // ───────────────────────── funnel ─────────────────────────

    @Transactional(readOnly = true)
    public FunnelReport funnel(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                               String country) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        FunnelCohort cohort = cohort(scope, window, filter);
        FunnelCohort previous = cohort(scope, window.previous(), filter);
        Map<String, Long> currentTouches = touches(cohort);
        Map<String, Long> previousTouches = touches(previous);
        FunnelDeltas deltas = new FunnelDeltas(
                CrmReportMath.delta(cohort.deals(), previous.deals()),
                CrmReportMath.delta(currentTouches.getOrDefault("CONTACTED", 0L),
                        previousTouches.getOrDefault("CONTACTED", 0L)),
                CrmReportMath.delta(currentTouches.getOrDefault("DEMO", 0L), previousTouches.getOrDefault("DEMO", 0L)),
                CrmReportMath.delta(currentTouches.getOrDefault("PROPOSAL", 0L),
                        previousTouches.getOrDefault("PROPOSAL", 0L)),
                CrmReportMath.delta(currentTouches.getOrDefault("WON", 0L), previousTouches.getOrDefault("WON", 0L)));
        return new FunnelReport(meta(window, scope), cohort, lifecycle(scope, filter), previous, deltas);
    }

    private FunnelCohort cohort(CrmScope scope, ReportWindow window, CrmReportQueries.Filter filter) {
        long size = queries.funnelCohortSize(scope, window, filter);
        Map<String, Long> byStage = new LinkedHashMap<>();
        queries.funnelTouches(scope, window, filter).forEach(t -> byStage.merge(t.stage(), t.deals(), Long::sum));
        List<StageTouch> stages = FUNNEL_STAGES.stream()
                .map(stage -> new StageTouch(stage.name(), byStage.getOrDefault(stage.name(), 0L))).toList();
        Map<String, BigDecimal> won = new LinkedHashMap<>();
        Map<String, BigDecimal> lost = new LinkedHashMap<>();
        long currentWon = 0;
        for (CrmReportQueries.StageValue row : queries.funnelValues(scope, window, filter)) {
            if (CrmStage.WON.name().equals(row.stage())) {
                currentWon += row.count();
                CrmReportMath.addMoney(won, row.currency(), row.amount());
            }
            if (CrmStage.LOST.name().equals(row.stage())) {
                CrmReportMath.addMoney(lost, row.currency(), row.amount());
            }
        }
        List<FunnelConversion> conversions = List.of(
                conversion("NEW", "CONTACTED", byStage),
                conversion("CONTACTED", "DEMO", byStage),
                conversion("DEMO", "PROPOSAL", byStage),
                conversion("PROPOSAL", "WON", byStage),
                conversion("NEW", "WON", byStage));
        return new FunnelCohort(size, stages, conversions, CrmReportMath.money(won), CrmReportMath.money(lost),
                CrmReportMath.rate(currentWon, size));
    }

    private static FunnelConversion conversion(String from, String to, Map<String, Long> byStage) {
        long part = byStage.getOrDefault(to, 0L);
        long whole = byStage.getOrDefault(from, 0L);
        return new FunnelConversion(from, to, CrmReportMath.rate(part, whole));
    }

    private static Map<String, Long> touches(FunnelCohort cohort) {
        Map<String, Long> out = new LinkedHashMap<>();
        cohort.stages().forEach(s -> out.put(s.stage(), s.deals()));
        return out;
    }

    private List<LifecycleCount> lifecycle(CrmScope scope, CrmReportQueries.Filter filter) {
        Map<String, Long> counts = new LinkedHashMap<>();
        queries.lifecycle(scope, filter).forEach(row -> counts.put(row.lifecycle(), row.contacts()));
        return Arrays.stream(CrmLifecycle.values())
                .map(l -> new LifecycleCount(l.name(), counts.getOrDefault(l.name(), 0L))).toList();
    }

    // ───────────────────────── activity ─────────────────────────

    @Transactional(readOnly = true)
    public ActivityReport activity(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                                   String country, String granularity) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        String bucket = granularity(granularity);
        CrmReportQueries.ActivityRaw raw = queries.activity(scope, window, filter, bucket);
        CrmReportQueries.ActivityRaw previousRaw = queries.activity(scope, window.previous(), filter, bucket);
        ActivityCounts totals = counts(raw.totals());
        ActivityCounts previous = counts(previousRaw.totals());
        CrmReportQueries.SnapshotRaw snapshot = queries.activitySnapshot(scope, filter, leadConfig.staleDays(), LocalDateTime.now());
        List<ActivityOwner> byOwner = new ArrayList<>();
        raw.byOwner().entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Integer, Map<String, Long>> e) -> label(raw, e.getKey()))
                        .thenComparing(Map.Entry::getKey, Comparator.nullsLast(Integer::compareTo)))
                .forEach(e -> byOwner.add(new ActivityOwner(e.getKey(), label(raw, e.getKey()), counts(e.getValue()))));
        List<ActivityPoint> series = series(window, bucket, raw.series());
        CrmReportQueries.ContactReplyCounts replyContacts = queries.replyContactCounts(scope, window, filter);
        return new ActivityReport(meta(window, scope), totals, rates(totals, replyContacts),
                new ActivitySnapshot(snapshot.pending(), snapshot.overdue(), snapshot.stale()), byOwner, series, bucket,
                previous, deltas(totals, previous));
    }

    private static ActivityCounts counts(Map<String, Long> m) {
        return new ActivityCounts(
                m.getOrDefault("contactsNew", 0L), m.getOrDefault("leadsAssigned", 0L),
                m.getOrDefault("leadsAccepted", 0L), m.getOrDefault("leadsDeclined", 0L),
                m.getOrDefault("leadsExpired", 0L), m.getOrDefault("oneToOne", 0L),
                m.getOrDefault("campaign", 0L), m.getOrDefault("replies", 0L), m.getOrDefault("notes", 0L),
                m.getOrDefault("calls", 0L), m.getOrDefault("tasksDone", 0L), m.getOrDefault("dealsCreated", 0L),
                m.getOrDefault("dealsWon", 0L));
    }

    private static ActivityRates rates(ActivityCounts c, CrmReportQueries.ContactReplyCounts replyContacts) {
        long decided = c.leadsAccepted() + c.leadsDeclined() + c.leadsExpired();
        return new ActivityRates(
                CrmReportMath.rate(c.leadsAccepted(), decided),
                CrmReportMath.rate(c.leadsDeclined(), decided),
                CrmReportMath.rate(c.leadsExpired(), decided),
                CrmReportMath.rate(replyContacts.repliedContacts(), replyContacts.outboundContacts()));
    }

    private static ActivityDeltas deltas(ActivityCounts c, ActivityCounts p) {
        return new ActivityDeltas(
                CrmReportMath.delta(c.contactsNew(), p.contactsNew()),
                CrmReportMath.delta(c.leadsAssigned(), p.leadsAssigned()),
                CrmReportMath.delta(c.leadsAccepted(), p.leadsAccepted()),
                CrmReportMath.delta(c.leadsDeclined(), p.leadsDeclined()),
                CrmReportMath.delta(c.leadsExpired(), p.leadsExpired()),
                CrmReportMath.delta(c.oneToOne(), p.oneToOne()),
                CrmReportMath.delta(c.campaign(), p.campaign()),
                CrmReportMath.delta(c.replies(), p.replies()),
                CrmReportMath.delta(c.notes(), p.notes()),
                CrmReportMath.delta(c.calls(), p.calls()),
                CrmReportMath.delta(c.tasksDone(), p.tasksDone()),
                CrmReportMath.delta(c.dealsCreated(), p.dealsCreated()),
                CrmReportMath.delta(c.dealsWon(), p.dealsWon()));
    }

    private static List<ActivityPoint> series(ReportWindow window, String granularity,
                                              Map<LocalDate, Map<String, Long>> raw) {
        LocalDate cursor = switch (granularity) {
            case "WEEK" -> window.from().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "MONTH" -> window.from().withDayOfMonth(1);
            default -> window.from();
        };
        List<ActivityPoint> out = new ArrayList<>();
        while (!cursor.isAfter(window.to())) {
            out.add(new ActivityPoint(cursor, counts(raw.getOrDefault(cursor, Map.of()))));
            cursor = switch (granularity) {
                case "WEEK" -> cursor.plusWeeks(1);
                case "MONTH" -> cursor.plusMonths(1);
                default -> cursor.plusDays(1);
            };
        }
        return out;
    }

    // ───────────────────────── response time ─────────────────────────

    @Transactional(readOnly = true)
    public ResponseTimeReport responseTime(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                                           String country) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        LocalDateTime now = LocalDateTime.now();
        CrmReportQueries.SlaRaw currentRaw = queries.sla(scope, window, filter, now, true);
        CrmReportQueries.SlaRaw previousRaw = queries.sla(scope, window.previous(), filter, now, false);
        SlaTotals totals = slaTotals(currentRaw);
        SlaTotals previous = slaTotals(previousRaw);
        List<SlaBreakdown> byOwner = queries.slaGroups(scope, window, filter, true).stream()
                .map(r -> slaBreakdown(r.key(), r.label(), r)).toList();
        List<SlaBreakdown> byCountry = queries.slaGroups(scope, window, filter, false).stream()
                .map(r -> slaBreakdown(r.key(), r.label(), r)).toList();
        CrmReportQueries.ReplyRaw replies = queries.campaignReplies(scope, window, filter);
        CampaignReplySla campaignReplies = new CampaignReplySla(replies.sample(), minutes(replies.p50Minutes()),
                minutes(replies.p90Minutes()));
        SlaDeltas deltas = new SlaDeltas(
                CrmReportMath.delta(totals.sample(), previous.sample()),
                CrmReportMath.delta(totals.met(), previous.met()),
                CrmReportMath.delta(totals.breached(), previous.breached()),
                difference(totals.passRate().rate(), previous.passRate().rate()),
                difference(totals.p50Minutes(), previous.p50Minutes()),
                difference(totals.p90Minutes(), previous.p90Minutes()));
        return new ResponseTimeReport(meta(window, scope), totals, byOwner, byCountry, campaignReplies, previous, deltas);
    }

    private static SlaTotals slaTotals(CrmReportQueries.SlaRaw raw) {
        return new SlaTotals(raw.sample(), raw.met(), raw.breached(),
                CrmReportMath.rate(raw.met(), raw.met() + raw.breached()), minutes(raw.p50Minutes()),
                minutes(raw.p90Minutes()), raw.running(), raw.overdue());
    }

    private static SlaBreakdown slaBreakdown(String key, String label, CrmReportQueries.SlaGroupRaw raw) {
        return new SlaBreakdown(key, label, raw.sample(), raw.met(), raw.breached(),
                CrmReportMath.rate(raw.met(), raw.met() + raw.breached()), minutes(raw.p50Minutes()),
                minutes(raw.p90Minutes()));
    }

    // ───────────────────────── campaign ─────────────────────────

    @Transactional(readOnly = true)
    public CampaignReport campaigns(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                                    String country, Integer limit, String granularity) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        String bucket = granularity(granularity);
        CampaignCounts totals = campaignCounts(queries.campaignTotals(scope, window, filter));
        CampaignCounts previous = campaignCounts(queries.campaignTotals(scope, window.previous(), filter));
        List<CampaignCountry> byCountry = queries.campaignByCountry(scope, window, filter).stream()
                .map(r -> {
                    CampaignCounts counts = campaignCounts(r.counts());
                    return new CampaignCountry(r.country(), counts, campaignRates(counts));
                }).toList();
        List<CampaignTop> top = queries.campaignTop(scope, window, filter, topLimit(limit)).stream()
                .map(r -> {
                    CampaignCounts counts = campaignCounts(r.counts());
                    return new CampaignTop(r.campaignId(), r.name(), r.status(), r.country(), counts,
                            campaignRates(counts));
                }).toList();
        return new CampaignReport(meta(window, scope), totals, campaignRates(totals), byCountry, top,
                campaignSeries(window, bucket, queries.campaignSeries(scope, window, filter, bucket)), bucket, previous,
                campaignDeltas(totals, previous));
    }

    private static CampaignCounts campaignCounts(CrmReportQueries.CampaignCountsRaw raw) {
        return new CampaignCounts(raw.campaigns(), raw.sent(), raw.delivered(), raw.opened(), raw.clicked(),
                raw.replied(), raw.bounced(), raw.complained(), raw.unsubscribed());
    }

    private static CampaignRates campaignRates(CampaignCounts c) {
        return new CampaignRates(CrmReportMath.rate(c.delivered(), c.sent()), CrmReportMath.rate(c.opened(),
                c.delivered()), CrmReportMath.rate(c.clicked(), c.delivered()), CrmReportMath.rate(c.replied(),
                c.delivered()), CrmReportMath.rate(c.bounced(), c.sent()), CrmReportMath.rate(c.complained(),
                c.delivered()), CrmReportMath.rate(c.unsubscribed(), c.delivered()));
    }

    private static CampaignDeltas campaignDeltas(CampaignCounts c, CampaignCounts p) {
        return new CampaignDeltas(CrmReportMath.delta(c.campaigns(), p.campaigns()),
                CrmReportMath.delta(c.sent(), p.sent()), CrmReportMath.delta(c.delivered(), p.delivered()),
                CrmReportMath.delta(c.opened(), p.opened()), CrmReportMath.delta(c.clicked(), p.clicked()),
                CrmReportMath.delta(c.replied(), p.replied()), CrmReportMath.delta(c.bounced(), p.bounced()),
                CrmReportMath.delta(c.complained(), p.complained()), CrmReportMath.delta(c.unsubscribed(),
                p.unsubscribed()));
    }

    private static List<CampaignPoint> campaignSeries(ReportWindow window, String granularity,
                                                      List<CrmReportQueries.CampaignPointRaw> raw) {
        Map<LocalDate, CampaignCounts> byBucket = new LinkedHashMap<>();
        raw.forEach(r -> byBucket.put(r.bucket(), campaignCounts(r.counts())));
        LocalDate cursor = switch (granularity) {
            case "WEEK" -> window.from().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "MONTH" -> window.from().withDayOfMonth(1);
            default -> window.from();
        };
        List<CampaignPoint> out = new ArrayList<>();
        while (!cursor.isAfter(window.to())) {
            CampaignCounts counts = byBucket.getOrDefault(cursor, new CampaignCounts(0, 0, 0, 0, 0, 0, 0, 0, 0));
            out.add(new CampaignPoint(cursor, counts, campaignRates(counts)));
            cursor = switch (granularity) {
                case "WEEK" -> cursor.plusWeeks(1);
                case "MONTH" -> cursor.plusMonths(1);
                default -> cursor.plusDays(1);
            };
        }
        return out;
    }

    private static int topLimit(Integer limit) {
        if (limit == null) return 10;
        if (limit < 1 || limit > 100) {
            throw new BusinessException("CRM_REPORT_LIMIT_INVALID", "Số chiến dịch top phải từ 1 đến 100");
        }
        return limit;
    }

    // ───────────────────────── lý do mất deal ─────────────────────────

    @Transactional(readOnly = true)
    public LostReasonsReport lostReasons(User user, CrmScope scope, LocalDate from, LocalDate to, Integer ownerId,
                                         String country) {
        scope = reportScope(user, scope);
        ReportWindow window = window(user, from, to);
        CrmReportQueries.Filter filter = CrmReportQueries.Filter.of(ownerId, country);
        LostTotals totals = lostTotals(queries.lostTotals(scope, window, filter));
        LostTotals previous = lostTotals(queries.lostTotals(scope, window.previous(), filter));
        return new LostReasonsReport(meta(window, scope), totals, lostReasons(queries.lostReasons(scope, window, filter),
                totals.deals()), lostGroups(queries.lostGroups(scope, window, filter, false)),
                lostGroups(queries.lostGroups(scope, window, filter, true)), previous,
                new LostDeltas(CrmReportMath.delta(totals.deals(), previous.deals()),
                        difference(totals.averageDays(), previous.averageDays())));
    }

    private static LostTotals lostTotals(List<CrmReportQueries.LostTotalRaw> rows) {
        long deals = 0;
        double weightedDays = 0;
        long daySamples = 0;
        Map<String, BigDecimal> money = new LinkedHashMap<>();
        for (CrmReportQueries.LostTotalRaw row : rows) {
            deals += row.deals();
            CrmReportMath.addMoney(money, row.currency(), row.value());
            if (row.averageDays() != null) {
                weightedDays += row.averageDays() * row.deals();
                daySamples += row.deals();
            }
        }
        return new LostTotals(deals, CrmReportMath.money(money),
                daySamples == 0 ? null : round(weightedDays / daySamples));
    }

    private static List<LostReason> lostReasons(List<CrmReportQueries.LostReasonRaw> rows, long totalDeals) {
        record Acc(String reason, long deals, double weightedDays, Map<String, BigDecimal> money) {}
        Map<String, Acc> acc = new LinkedHashMap<>();
        for (CrmReportQueries.LostReasonRaw row : rows) {
            Acc current = acc.computeIfAbsent(row.reasonCode(), k -> new Acc(k, 0, 0, new LinkedHashMap<>()));
            current.money.putIfAbsent(row.currency(), BigDecimal.ZERO);
            long deals = current.deals + row.deals();
            double weighted = current.weightedDays + (row.averageDays() == null ? 0 : row.averageDays() * row.deals());
            CrmReportMath.addMoney(current.money(), row.currency(), row.value());
            acc.put(row.reasonCode(), new Acc(current.reason(), deals, weighted, current.money()));
        }
        return acc.values().stream()
                .sorted(Comparator.comparingLong(Acc::deals).reversed().thenComparing(Acc::reason))
                .map(a -> new LostReason(a.reason(), a.deals(), CrmReportMath.ratio(a.deals(), totalDeals),
                        CrmReportMath.money(a.money()),
                        a.deals() == 0 ? null : round(a.weightedDays() / a.deals()))).toList();
    }

    private static List<LostBreakdown> lostGroups(List<CrmReportQueries.LostGroupRaw> rows) {
        record Acc(String key, String label, long deals, double weightedDays, Map<String, BigDecimal> money) {}
        Map<String, Acc> acc = new LinkedHashMap<>();
        for (CrmReportQueries.LostGroupRaw row : rows) {
            Acc current = acc.computeIfAbsent(row.key(), k -> new Acc(k, row.label(), 0, 0, new LinkedHashMap<>()));
            current.money.putIfAbsent(row.currency(), BigDecimal.ZERO);
            long deals = current.deals + row.deals();
            double weighted = current.weightedDays + (row.averageDays() == null ? 0 : row.averageDays() * row.deals());
            CrmReportMath.addMoney(current.money(), row.currency(), row.value());
            acc.put(row.key(), new Acc(current.key(), current.label(), deals, weighted, current.money()));
        }
        return acc.values().stream().map(a -> new LostBreakdown(a.key(), a.label(), a.deals(),
                CrmReportMath.money(a.money()), a.deals() == 0 ? null : round(a.weightedDays() / a.deals()))).toList();
    }

    // ───────────────────────── tiện ích ─────────────────────────

    /**
     * Báo cáo là mặt đọc rộng nhất của CRM. Khi {@code app.crm.scope-enabled=false} (mặc định cũ), mọi người có
     * {@code CrmScope} GLOBAL để không đổi hành vi danh sách; riêng báo cáo, sales chỉ thấy khách của mình. Admin và
     * marketing vẫn giữ GLOBAL. Đây là chốt an toàn cho báo cáo 3 tầng, không đổi phạm vi các màn khác.
     *
     * <p>Giám đốc nước (06/11): thấy cả nước mình quản cộng khách của chính mình, kể cả khi cờ phạm vi tắt. Trước đây họ bị
     * ép về REP nên màn báo cáo và màn Đội của tôi chỉ hiện số của riêng họ.</p>
     */
    CrmScope reportScope(User user, CrmScope scope) {
        if (scope == null || scopeService.enabled()) return scope;
        Set<UserRole> roles = user.getRoles();
        if (roles.contains(UserRole.SYSTEM_ADMIN) || roles.contains(UserRole.SYSTEM_MARKETING)) return scope;
        if (roles.contains(UserRole.SYSTEM_SALES)) {
            Set<String> managed = scope.managerCountries();
            if (!managed.isEmpty()) {
                return new CrmScope(CrmScope.Level.COUNTRIES, managed, user.getId(), List.of(), managed, false);
            }
            return new CrmScope(CrmScope.Level.REP, Set.of(), user.getId(), List.of(), Set.of(), false);
        }
        return scope;
    }

    private static String label(CrmReportQueries.ActivityRaw raw, Integer userId) {
        if (userId == null) return "Chưa gán";
        return raw.names().getOrDefault(userId, "#" + userId);
    }

    /** Deal theo từng sales trong phạm vi báo cáo của người xem (màn Đội của tôi). */
    public List<CrmReportQueries.OwnerDeals> dealsByOwner(User user, CrmScope scope, LocalDate from, LocalDate to, String country) {
        CrmScope s = reportScope(user, scope);
        return queries.dealsByOwner(s, window(user, from, to), CrmReportQueries.Filter.of(null, country));
    }

    /** Ảnh chụp lead chờ/quá hạn/ngâm và việc quá hạn theo từng sales. */
    public List<CrmReportQueries.OwnerSnapshot> snapshotByOwner(User user, CrmScope scope, String country) {
        CrmScope s = reportScope(user, scope);
        return queries.snapshotByOwner(s, CrmReportQueries.Filter.of(null, country), leadConfig.staleDays(), LocalDateTime.now());
    }

    /** Kỳ báo cáo đã chuẩn hoá (múi giờ người xem, mặc định đầu tháng tới nay, tối đa 366 ngày). */
    public ReportWindow windowFor(User user, LocalDate from, LocalDate to) {
        return window(user, from, to);
    }

    private ReportWindow window(User user, LocalDate from, LocalDate to) {
        ZoneId zone = viewerZone.zoneOf(user);
        return ReportWindow.of(from, to, zone, LocalDate.now(zone));
    }

    private static ReportMeta meta(ReportWindow window, CrmScope scope) {
        return new ReportMeta(new ReportPeriod(window.from(), window.to(), window.previous().from(),
                window.previous().to(), window.zone().getId()),
                scope == null ? null : scope.level().name());
    }

    private static String granularity(String raw) {
        String value = raw == null || raw.isBlank() ? "DAY" : raw.trim().toUpperCase(Locale.ROOT);
        if (!List.of("DAY", "WEEK", "MONTH").contains(value)) {
            throw new BusinessException("CRM_REPORT_GRANULARITY_INVALID", "Nhóm thời gian phải là DAY, WEEK hoặc MONTH");
        }
        return value;
    }

    private static Double minutes(Double value) {
        return value == null ? null : round(value);
    }

    private static Double hours(Double value) {
        return value == null ? null : round(value);
    }

    private static Double round(Double value) {
        return value == null ? null : Math.round(value * 100.0) / 100.0;
    }

    private static Double difference(Double current, Double previous) {
        return current == null || previous == null ? null : round(current - previous);
    }
}
