package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetSlaRequest;
import com.moovpark.moovparkbackend.dto.request.KpiRequests.SetTargetRequest;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiPoint;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSeries;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.KpiSummary;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.Leaderboard;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.SlaSetting;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.StaffActivityRow;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.StaffDetail;
import com.moovpark.moovparkbackend.dto.response.KpiResponses.TargetVsActual;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.KpiTarget;
import com.moovpark.moovparkbackend.models.Lead;
import com.moovpark.moovparkbackend.models.LeadActivity;
import com.moovpark.moovparkbackend.models.LeadStageEvent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.KpiMetric;
import com.moovpark.moovparkbackend.models.enums.LeadStage;
import com.moovpark.moovparkbackend.models.enums.SeriesBucket;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.KpiTargetRepository;
import com.moovpark.moovparkbackend.repositories.LeadActivityRepository;
import com.moovpark.moovparkbackend.repositories.LeadRepository;
import com.moovpark.moovparkbackend.repositories.LeadStageEventRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.KpiService;
import com.moovpark.moovparkbackend.services.LeadService;
import com.moovpark.moovparkbackend.services.StaffCommsMetricsService;
import com.moovpark.moovparkbackend.services.StaffCommsMetricsService.CommsMetrics;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class KpiServiceImpl implements KpiService {

    /**
     * Ngưỡng phản hồi mặc định khi tenant chưa đặt. Hai tiếng: đủ dài để không biến
     * mọi trường thành đỏ ngay ngày đầu, đủ ngắn để một phụ huynh còn nhớ mình đã hỏi.
     */
    private static final int DEFAULT_SLA_MINUTES = 120;

    /** Trần số dòng nhật ký trả về ở màn chi tiết staff — đủ để thấy nhịp làm việc. */
    private static final int RECENT_ACTIVITY_LIMIT = 50;

    /** Số tháng vẽ trong biểu đồ của bản báo cáo PDF — khớp với chart trên dashboard. */
    private static final int REPORT_TREND_MONTHS = 6;

    private final LeadRepository leadRepository;
    private final LeadStageEventRepository stageEventRepository;
    private final LeadActivityRepository activityRepository;
    private final com.moovpark.moovparkbackend.repositories.PlacementTestRepository placementTestRepository;
    private final com.moovpark.moovparkbackend.repositories.TrialBookingRepository trialBookingRepository;
    private final com.moovpark.moovparkbackend.repositories.InvoiceRepository invoiceRepository;
    private final KpiTargetRepository targetRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final CallerContextService callerContextService;
    private final StaffCommsMetricsService commsMetricsService;
    private final LeadService leadService;
    private final SchoolReportPdfService schoolReportPdfService;

    // ─────────────────────────── Public API ───────────────────────────

    @Override
    @Transactional(readOnly = true)
    public KpiSummary myKpi(User user, String period) {
        CallerContext ctx = callerContextService.resolve(user);
        YearMonth ym = parsePeriod(period);
        int sla = resolveSla(ctx);

        if (ctx.staffId() != null) {
            Staff staff = staffRepository.findById(ctx.staffId())
                    .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + ctx.staffId()));
            return summaryFor(ctx.partnerId(), ctx.rootId(), staff, ym, sla);
        }
        return ownerSummary(ctx, ym, sla);
    }

    /**
     * Tổng hợp cả node (và chi nhánh con) cho chủ trường: {@code staffId} null.
     *
     * <p>Chỉ số hội thoại gộp từ mọi staff — bản thân tài khoản chủ trường không có
     * luồng chat nào, nên đo trên userId của họ sẽ luôn ra 0.</p>
     */
    private KpiSummary ownerSummary(CallerContext ctx, YearMonth ym, int sla) {
        List<Integer> staffUserIds = staffRepository.findWithUserByPartnerId(ctx.partnerId()).stream()
                .map(Staff::getUserId)
                .filter(Objects::nonNull)
                .toList();
        CommsMetrics comms = commsMetricsService.computeAll(staffUserIds, startOf(ym), endOf(ym), sla);

        return buildSummary(ctx.partnerId(), ctx.rootId(), ctx.partnerId(), null,
                ctx.partnerName(), null, ym, sla, comms);
    }

    /**
     * Xếp hạng một nhóm role. Chủ trung tâm thấy toàn cây (query staff đã root-scope),
     * chủ chi nhánh chỉ thấy staff chi nhánh mình — cùng một query, khác gốc phạm vi.
     *
     * <p>{@code role} mở rộng từ Phase 3: trước đây hằng số SALES, nên lễ tân và học vụ
     * vô hình dù công việc của họ là thứ phụ huynh cảm nhận rõ nhất.</p>
     *
     * @param branchId chỉ chủ trung tâm dùng: thu hẹp về một chi nhánh con.
     */
    @Override
    @Transactional(readOnly = true)
    public Leaderboard leaderboard(User user, String period, Integer branchId, String role) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can view the leaderboard.");
        }
        YearMonth ym = parsePeriod(period);
        StaffRole target = parseRole(role);

        Integer scopeId = ctx.partnerId();
        if (branchId != null) {
            if (!ctx.isRootOwner()) {
                throw new ForbiddenException("Only the school owner can filter by branch.");
            }
            if (!callerContextService.ownsNode(ctx, branchId)) {
                throw new ForbiddenException("Branch does not belong to your school.");
            }
            scopeId = branchId;
        }

        final Integer scope = scopeId;
        final int sla = resolveSla(ctx);
        final Integer rootId = ctx.rootId();

        List<KpiSummary> rows = staffRepository.findWithUserByPartnerIdAndRole(scope, target).stream()
                .map(s -> summaryFor(scope, rootId, s, ym, sla))
                .sorted(rankingFor(target))
                .toList();

        return Leaderboard.builder()
                .period(ym.toString())
                .role(target.name())
                .slaMinutes(sla)
                .rows(rows)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public KpiSeries series(User user, SeriesBucket bucket, Integer count) {
        CallerContext ctx = callerContextService.resolve(user);
        int span = bucket.clampCount(count); // mỗi bucket tự chặn quét vô hạn
        return KpiSeries.builder()
                .currencyCode(currencyFor(ctx.rootId()))
                .points(revenueSeries(ctx, bucket, span))
                .build();
    }

    /** Cửa sổ thời gian của một điểm trên biểu đồ: [start, end) + nhãn hiển thị. */
    private record Bucket(String label, LocalDateTime startInclusive, LocalDateTime endExclusive) {}

    /**
     * {@code span} điểm gần nhất theo độ chia {@code bucket}, điểm cuối chứa hôm nay.
     *
     * <p>Chỉ vẽ doanh thu/won/convert nên KHÔNG đụng latency/activity/messages — khác
     * {@link #trendEndingAt} vốn đi qua {@code computeLeadStats} nặng cho từng THÁNG.
     * Ở độ chia ngày (30 điểm) mà mỗi điểm quét lại toàn bộ lead + activity thì quá
     * phí; ở đây lead lấy MỘT lần rồi chia bucket trong bộ nhớ.</p>
     */
    private List<KpiPoint> revenueSeries(CallerContext ctx, SeriesBucket bucket, int span) {
        List<Lead> all = ctx.staffId() != null
                ? leadRepository.findAllByRootScopeAndStaff(ctx.partnerId(), ctx.staffId())
                : leadRepository.findAllByRootScope(ctx.partnerId());

        List<KpiPoint> points = new ArrayList<>(span);
        LocalDate today = LocalDate.now(); // server chạy UTC — nhất quán với phần còn lại của KPI
        for (int i = span - 1; i >= 0; i--) {
            points.add(aggregateWindow(all, bucketAt(bucket, today, i)));
        }
        return points;
    }

    /** Cửa sổ thứ {@code back} lùi về từ hôm nay theo độ chia đã chọn. */
    private static Bucket bucketAt(SeriesBucket bucket, LocalDate today, int back) {
        switch (bucket) {
            case DAY -> {
                LocalDate d = today.minusDays(back);
                return new Bucket(d.toString(), d.atStartOfDay(), d.plusDays(1).atStartOfDay());
            }
            case WEEK -> {
                // Tuần ISO: mốc đầu tuần là Thứ Hai của tuần chứa hôm nay, lùi `back` tuần.
                LocalDate monday = today.with(DayOfWeek.MONDAY).minusWeeks(back);
                return new Bucket(monday.toString(), monday.atStartOfDay(), monday.plusWeeks(1).atStartOfDay());
            }
            case MONTH -> {
                YearMonth ym = YearMonth.from(today).minusMonths(back);
                return new Bucket(ym.toString(), ym.atDay(1).atStartOfDay(),
                        ym.plusMonths(1).atDay(1).atStartOfDay());
            }
            case QUARTER -> {
                YearMonth cur = YearMonth.from(today);
                int qIndex0 = (cur.getMonthValue() - 1) / 3;                       // 0..3
                YearMonth qStart = YearMonth.of(cur.getYear(), qIndex0 * 3 + 1)
                        .minusMonths(back * 3L);
                int q = (qStart.getMonthValue() - 1) / 3 + 1;                       // 1..4
                return new Bucket(qStart.getYear() + "-Q" + q,
                        qStart.atDay(1).atStartOfDay(), qStart.plusMonths(3).atDay(1).atStartOfDay());
            }
            case YEAR -> {
                int y = today.getYear() - back;
                LocalDate jan1 = LocalDate.of(y, 1, 1);
                return new Bucket(String.valueOf(y), jan1.atStartOfDay(), jan1.plusYears(1).atStartOfDay());
            }
            default -> throw new BusinessException("Unsupported series bucket: " + bucket);
        }
    }

    /**
     * Gộp doanh thu/won/convert của các lead TẠO trong cửa sổ. Cohort dựa trên
     * {@code createdAt} (giống {@code computeLeadStats}): doanh thu tính vào kỳ lead
     * vào phễu, không phải kỳ chốt — để so được với chỉ tiêu của chính kỳ đó.
     */
    private static KpiPoint aggregateWindow(List<Lead> all, Bucket win) {
        int total = 0, won = 0;
        BigDecimal revenue = BigDecimal.ZERO;
        for (Lead l : all) {
            LocalDateTime c = l.getCreatedAt();
            if (c == null || c.isBefore(win.startInclusive()) || !c.isBefore(win.endExclusive())) continue;
            total++;
            if (l.getStage() == LeadStage.WON) {
                won++;
                revenue = revenue.add(l.getExpectedValue() != null ? l.getExpectedValue() : BigDecimal.ZERO);
            }
        }
        int convertRate = total > 0 ? Math.round(won * 100f / total) : 0;
        return KpiPoint.builder()
                .period(win.label())
                .revenue(revenue)
                .wonCount(won)
                .totalLeads(total)
                .convertRate(convertRate)
                .build();
    }

    /**
     * {@code months} điểm liên tiếp, điểm cuối là {@code last}.
     *
     * <p>Bản báo cáo PDF của một tháng cũ phải vẽ được biểu đồ tính tới tháng ĐÓ, chứ
     * không phải tới hôm nay — nên mốc kết thúc là tham số, không phải {@code now()}.</p>
     *
     * <p>Chỉ vẽ doanh thu/convert, KHÔNG gọi chỉ số hội thoại: mỗi tháng sẽ là một lượt
     * quét bảng messages cho một con số không ai nhìn.</p>
     */
    private List<KpiPoint> trendEndingAt(CallerContext ctx, YearMonth last, int months, int sla) {
        List<KpiPoint> points = new ArrayList<>(months);
        // Cùng phạm vi cho mọi tháng → nạp lead 1 lần (trước: nạp lại toàn bộ lead cho từng tháng,
        // 12 lần cho báo cáo — docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.4).
        List<Lead> scopeLeads = loadLeads(ctx.partnerId(), ctx.staffId());
        for (int i = months - 1; i >= 0; i--) {
            YearMonth ym = last.minusMonths(i);
            LeadStats s = computeLeadStats(scopeLeads, ctx.staffId(), ym, sla);
            points.add(KpiPoint.builder()
                    .period(ym.toString())
                    .revenue(s.revenue())
                    .wonCount(s.won())
                    .totalLeads(s.total())
                    .convertRate(s.convertRate())
                    .build());
        }
        return points;
    }

    @Override
    @Transactional
    public void setTarget(User user, SetTargetRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can set targets.");
        }
        if (!callerContextService.staffInScope(ctx, request.staffId())) {
            throw new ForbiddenException("Staff is not a member of your school.");
        }
        LocalDate period = parsePeriod(request.period()).atDay(1);
        KpiMetric metric = parseMetric(request.metric());
        String currency = request.currencyCode() == null ? currencyFor(ctx.rootId()) : request.currencyCode();

        KpiTarget target = targetRepository
                .findTargetCandidates(ctx.partnerId(), request.staffId(), period, metric, currency).stream()
                .findFirst()
                .orElseGet(() -> KpiTarget.builder()
                        .partnerId(ctx.partnerId())
                        .staffId(request.staffId())
                        .period(period)
                        .metric(metric)
                        .currencyCode(currency)
                        .build());
        if (target.getCurrencyCode() == null) target.setCurrencyCode(currency);
        target.setTarget(request.target());
        targetRepository.save(target);
    }

    /**
     * Chi tiết một staff. Bảng xếp hạng nói ai đứng cuối; màn này nói vì sao — 40 cuộc
     * gọi không ai bắt máy trông giống hệt 0 cuộc gọi nếu chỉ nhìn convert-rate.
     */
    @Override
    @Transactional(readOnly = true)
    public StaffDetail staffDetail(User user, Integer staffId, String period) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can view staff detail.");
        }
        if (!callerContextService.staffInScope(ctx, staffId)) {
            throw new ForbiddenException("Staff is not a member of your school.");
        }
        Staff staff = staffRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + staffId));

        YearMonth ym = parsePeriod(period);
        int sla = resolveSla(ctx);

        List<LeadActivity> activities = activityRepository
                .findByActorStaffIdAndOccurredAtBetweenOrderByOccurredAtDesc(staffId, startOf(ym), endOf(ym))
                .stream()
                .limit(RECENT_ACTIVITY_LIMIT)
                .toList();

        // Một query cho tên phụ huynh của mọi lead xuất hiện trong nhật ký, không phải
        // một query mỗi dòng.
        List<Integer> leadIds = activities.stream().map(LeadActivity::getLeadId).distinct().toList();
        Map<Integer, String> parentNames = leadIds.isEmpty()
                ? Map.of()
                : leadRepository.findAllById(leadIds).stream()
                        .collect(Collectors.toMap(Lead::getId, Lead::getParentName, (a, b) -> a));

        return StaffDetail.builder()
                .summary(summaryFor(ctx.partnerId(), ctx.rootId(), staff, ym, sla))
                .slaMinutes(sla)
                .leads(leadService.listLeadsOfStaff(user, staffId))
                .recentActivities(activities.stream()
                        .map(a -> StaffActivityRow.builder()
                                .id(a.getId())
                                .leadId(a.getLeadId())
                                .leadParentName(parentNames.get(a.getLeadId()))
                                .type(a.getType().name())
                                .outcome(a.getOutcome() != null ? a.getOutcome().name() : null)
                                .content(a.getContent())
                                .durationSeconds(a.getDurationSeconds())
                                .occurredAt(a.getOccurredAt() != null ? a.getOccurredAt().toString() : null)
                                .build())
                        .toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SlaSetting getSla(User user) {
        CallerContext ctx = callerContextService.resolve(user);
        Integer stored = rootPartner(ctx).getSlaResponseMinutes();
        return SlaSetting.builder()
                .minutes(stored != null ? stored : DEFAULT_SLA_MINUTES)
                .isDefault(stored == null)
                .build();
    }

    /**
     * Ghi vào node ROOT, kể cả khi người đặt là chủ chi nhánh: SLA là lời hứa của cả
     * trường với phụ huynh. Để mỗi chi nhánh tự đặt ngưỡng nghĩa là bảng xếp hạng
     * giữa các chi nhánh không còn so sánh được với nhau.
     */
    @Override
    @Transactional
    public SlaSetting setSla(User user, SetSlaRequest request) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isRootOwner()) {
            throw new ForbiddenException("Only the head-office owner can set the response SLA.");
        }
        Partner root = rootPartner(ctx);
        root.setSlaResponseMinutes(request.minutes());
        partnerRepository.save(root);
        return SlaSetting.builder().minutes(request.minutes()).isDefault(false).build();
    }

    /**
     * Gom lại đúng những gì màn hình đã hiển thị rồi giao cho lớp render.
     *
     * <p>Chủ chi nhánh xuất được báo cáo của chi nhánh mình: phạm vi đi theo
     * {@code ctx.partnerId()} y như mọi màn khác, nên không cần chặn riêng ở đây —
     * chỉ cần chặn người không phải chủ.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] monthlyReportPdf(User user, String period, String lang) {
        CallerContext ctx = callerContextService.resolve(user);
        if (!ctx.isOwner()) {
            throw new ForbiddenException("Only the school owner can export the monthly report.");
        }
        YearMonth ym = parsePeriod(period);
        int sla = resolveSla(ctx);

        List<KpiSummary> salesRows = staffRepository
                .findWithUserByPartnerIdAndRole(ctx.partnerId(), StaffRole.SALES).stream()
                .map(s -> summaryFor(ctx.partnerId(), ctx.rootId(), s, ym, sla))
                .sorted(rankingFor(StaffRole.SALES))
                .toList();

        return schoolReportPdfService.render(SchoolReportPdfService.MonthlyReportData.builder()
                .schoolName(ctx.partnerName())
                .period(ym.toString())
                .slaMinutes(sla)
                .overall(ownerSummary(ctx, ym, sla))
                .salesRows(salesRows)
                .trend(trendEndingAt(ctx, ym, REPORT_TREND_MONTHS, sla))
                .build(), lang);
    }

    // ─────────────────────────── Compute ───────────────────────────

    /** Chỉ số rút từ phễu lead. Tách khỏi chỉ số hội thoại để biểu đồ không phải quét messages. */
    private record LeadStats(
            int total, int won, int lost, int convertRate, BigDecimal revenue,
            Integer avgResponseMinutes, int slaBreaches, long activityCount,
            /** Tiền THẬT đã thu (invoice CONFIRMED) của cohort — đối chứng với revenue (expectedValue). */
            BigDecimal confirmedRevenue,
            /** Phễu tuyển sinh của cohort: có lịch kiểm tra đầu vào / đặt học thử / đã đến học thử / đã nhập học. */
            int placement, int trial, int trialAttended, int enrolled
    ) {}

    private KpiSummary summaryFor(Integer scopePartnerId, Integer rootId, Staff staff, YearMonth ym, int slaMinutes) {
        CommsMetrics comms = commsMetricsService.compute(staff.getUserId(), startOf(ym), endOf(ym), slaMinutes);
        String name = staff.getUser() != null ? staff.getUser().getFullName() : "—";
        String role = staff.getRole() != null ? staff.getRole().name() : null;
        return buildSummary(scopePartnerId, rootId, staff.getPartnerId(), staff.getId(),
                name, role, ym, slaMinutes, comms);
    }

    /**
     * @param staffNodeId node mà staff thực sự thuộc về. Khác {@code scopePartnerId} khi
     *                    chủ trung tâm xem một staff của chi nhánh — chỉ tiêu cả phòng của
     *                    chi nhánh đó phải tìm theo node của staff, không theo node người xem.
     */
    private KpiSummary buildSummary(Integer scopePartnerId, Integer rootId, Integer staffNodeId, Integer staffId,
                                    String staffName, String role,
                                    YearMonth ym, int slaMinutes, CommsMetrics comms) {
        LeadStats s = computeLeadStats(scopePartnerId, staffId, ym, slaMinutes);
        String currency = currencyFor(rootId);

        List<TargetVsActual> targets = buildTargets(rootId, staffNodeId, staffId, ym.atDay(1),
                s.won(), s.revenue(), s.convertRate(), currency);

        return KpiSummary.builder()
                .staffId(staffId)
                .staffName(staffName)
                .role(role)
                .period(ym.toString())
                .totalLeads(s.total())
                .wonCount(s.won())
                .lostCount(s.lost())
                .convertRate(s.convertRate())
                .placementCount(s.placement())
                .trialCount(s.trial())
                .trialAttendedCount(s.trialAttended())
                .enrolledCount(s.enrolled())
                .enrollRate(s.total() > 0 ? Math.round(s.enrolled() * 100f / s.total()) : 0)
                .revenue(s.revenue())
                .confirmedRevenue(s.confirmedRevenue())
                .avgResponseMinutes(s.avgResponseMinutes())
                .leadSlaBreaches(s.slaBreaches())
                .activityCount(s.activityCount())
                .messagesSent(comms.messagesSent())
                .avgReplyMinutes(comms.avgReplyMinutes())
                .replySlaBreaches(comms.slaBreaches())
                .awaitingReply(comms.awaitingReply())
                .targets(targets)
                .currencyCode(currency)
                .build();
    }

    /**
     * Tiền tệ hiển thị cho mọi con số doanh thu của KPI — lấy theo country của
     * partner GỐC, cùng nguồn với payroll/royalty/revenue ledger để một trung tâm
     * không hiện hai loại tiền ở hai màn khác nhau.
     *
     * <p>WHY gọi thẳng repository trong vòng lặp leaderboard mà không sợ N+1?
     * -> rootId giống hệt nhau trong cả request, và toàn bộ chạy trong một
     *    {@code @Transactional(readOnly = true)}; lần {@code findById} đầu tiên nạp
     *    entity vào L1 cache của Hibernate, các lần sau không sinh query mới. Truyền
     *    currency qua 6 tầng tham số chỉ để tránh một lookup đã được cache là đổi
     *    code khó đọc lấy thứ không tồn tại.
     */
    private String currencyFor(Integer rootId) {
        return CurrencyResolver.fromCountry(
                partnerRepository.findById(rootId)
                        .map(com.moovpark.moovparkbackend.models.Partner::getCountry)
                        .orElse(null));
    }

    private LeadStats computeLeadStats(Integer rootPartnerId, Integer staffId, YearMonth ym, int slaMinutes) {
        return computeLeadStats(loadLeads(rootPartnerId, staffId), staffId, ym, slaMinutes);
    }

    private List<Lead> loadLeads(Integer rootPartnerId, Integer staffId) {
        return staffId != null
                ? leadRepository.findAllByRootScopeAndStaff(rootPartnerId, staffId)
                : leadRepository.findAllByRootScope(rootPartnerId);
    }

    /** @param all toàn bộ lead của phạm vi (đã nạp sẵn) — hàm chỉ lọc cohort của tháng {@code ym}. */
    private LeadStats computeLeadStats(List<Lead> all, Integer staffId, YearMonth ym, int slaMinutes) {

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

        List<Integer> leadIds = cohort.stream().map(Lead::getId).toList();
        List<LeadStageEvent> events = leadIds.isEmpty() ? List.of() : stageEventRepository.findByLeadIdIn(leadIds);
        List<LeadActivity> activities = leadIds.isEmpty() ? List.of() : activityRepository.findByLeadIdIn(leadIds);

        List<Long> latencies = responseLatencies(cohort, activities, events);
        Integer avgResponse = latencies.isEmpty()
                ? null
                : (int) Math.round(latencies.stream().mapToLong(Long::longValue).average().orElse(0));
        int breaches = (int) latencies.stream().filter(l -> l > slaMinutes).count();

        // Hoạt động = việc CHĂM SÓC đã ghi, không phải số lần kéo thẻ đổi stage.
        // Đếm theo stage event thì một SALES gọi 20 cuộc mà lead chưa nhúc nhích
        // vẫn hiện 0; ngược lại người chỉ kéo thẻ tới lui lại trông rất năng suất.
        long activity = staffId != null
                ? activities.stream().filter(a -> staffId.equals(a.getActorStaffId())).count()
                : activities.size();

        // Doanh thu THẬT của cohort = tổng invoice CONFIRMED của các đơn neo về lead trong
        // cohort. Cùng cửa sổ cohort với revenue(expectedValue) → so được "hứa vs thu".
        BigDecimal confirmedRevenue = leadIds.isEmpty()
                ? BigDecimal.ZERO
                : invoiceRepository.sumConfirmedByLeadIds(
                        leadIds, com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED);

        // Phễu tuyển sinh: mỗi bước đếm số LEAD (không đếm lượt), cùng cohort với total — nên tỉ lệ so được với nhau.
        int enrolled = (int) cohort.stream().filter(l -> l.getEnrolledAt() != null).count();
        int placement = leadIds.isEmpty() ? 0 : (int) placementTestRepository.countLeadsWithTest(leadIds);
        int trial = leadIds.isEmpty() ? 0 : (int) trialBookingRepository.countLeadsWithTrial(leadIds);
        int trialAttended = leadIds.isEmpty() ? 0 : (int) trialBookingRepository.countLeadsAttendedTrial(leadIds);

        return new LeadStats(total, won, lost, convertRate, revenue, avgResponse, breaches, activity, confirmedRevenue,
                placement, trial, trialAttended, enrolled);
    }

    /**
     * Phút từ lúc mỗi lead vào phễu đến lần CHẠM đầu tiên tới phụ huynh.
     *
     * <p>Mốc kết thúc lấy từ {@code lead_activities} (activity đầu tiên có
     * {@code type.isContact()}), không lấy từ stage event NEW→CONTACTED. WHY: stage
     * chỉ đổi khi có người nhớ kéo thẻ, nên chỉ số cũ đo trí nhớ của SALES chứ không
     * đo tốc độ phản hồi. Ghi một cuộc gọi thì stage tự nhảy — mốc đó mới là thật.</p>
     *
     * <p>Fallback về stage event cho lead cũ (tạo trước khi có bảng nhật ký): bỏ hẳn
     * sẽ làm KPI của các tháng trước đột ngột rỗng.</p>
     */
    private List<Long> responseLatencies(List<Lead> cohort,
                                         List<LeadActivity> activities,
                                         List<LeadStageEvent> events) {
        Map<Integer, List<LeadActivity>> actByLead = activities.stream()
                .collect(Collectors.groupingBy(LeadActivity::getLeadId));
        Map<Integer, List<LeadStageEvent>> evByLead = events.stream()
                .collect(Collectors.groupingBy(LeadStageEvent::getLeadId));

        List<Long> diffs = new ArrayList<>();
        for (Lead lead : cohort) {
            LocalDateTime createdAt = lead.getCreatedAt();
            if (createdAt == null) continue;

            LocalDateTime touchedAt = firstContactTime(actByLead.get(lead.getId()));
            if (touchedAt == null) {
                touchedAt = firstStageTime(evByLead.get(lead.getId()), LeadStage.CONTACTED);
            }
            if (touchedAt != null && !touchedAt.isBefore(createdAt)) {
                diffs.add(ChronoUnit.MINUTES.between(createdAt, touchedAt));
            }
        }
        return diffs;
    }

    /** Mốc sớm nhất của một activity thực sự chạm tới phụ huynh (NOTE không tính). */
    private LocalDateTime firstContactTime(List<LeadActivity> group) {
        if (group == null) return null;
        return group.stream()
                .filter(a -> a.getType() != null && a.getType().isContact())
                .map(LeadActivity::getOccurredAt)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }

    private LocalDateTime firstStageTime(List<LeadStageEvent> group, LeadStage stage) {
        if (group == null) return null;
        return group.stream()
                .filter(e -> e.getToStage() == stage && e.getCreatedAt() != null)
                .map(LeadStageEvent::getCreatedAt)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }

    /**
     * Chỉ tiêu áp lên một người (hoặc lên cả node khi {@code staffId} null).
     *
     * <p>Ba nguồn chồng lên nhau, cụ thể đè tổng quát:</p>
     * <pre>
     *   chỉ tiêu cả phòng đặt ở root  →  áp cho mọi chi nhánh
     *   chỉ tiêu cả phòng đặt ở nhánh →  đè bản của root, trong nhánh đó
     *   chỉ tiêu riêng của staff      →  đè cả hai
     * </pre>
     *
     * <p>WHY: form đặt chỉ tiêu để sẵn "cả phòng" ở lựa chọn đầu, nên phần lớn chỉ tiêu
     * được lưu với {@code staffId} null. Bản cũ chỉ tra theo {@code staffId} khi người
     * xem là staff, nên mọi chỉ tiêu cả phòng rơi vào hư không — chủ trường đặt xong
     * không ai nhìn thấy.</p>
     */
    private List<TargetVsActual> buildTargets(Integer rootId, Integer nodeId, Integer staffId, LocalDate period,
                                              int won, BigDecimal revenue, int convertRate, String currency) {
        // Node được phép đọc chỉ tiêu: root của cây và node của chính người/phòng đang xét.
        Set<Integer> nodes = Stream.of(rootId, nodeId).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (nodes.isEmpty()) return List.of();

        List<KpiTarget> rows = new ArrayList<>(
                targetRepository.findByPartnerIdInAndPeriodAndStaffIdIsNull(nodes, period));
        if (staffId != null) {
            rows.addAll(targetRepository.findByStaffIdAndPeriodAndPartnerIdIn(staffId, period, nodes));
        }
        rows.removeIf(t -> t.getCurrencyCode() != null && !t.getCurrencyCode().equals(currency));

        // Sắp từ tổng quát tới cụ thể rồi ghi đè theo metric: bản cuối cùng thắng.
        rows.sort(Comparator
                .comparingInt((KpiTarget t) -> t.getStaffId() == null ? 0 : 1)
                .thenComparingInt(t -> Objects.equals(t.getPartnerId(), rootId) ? 0 : 1));

        Map<KpiMetric, TargetVsActual> bestPerMetric = new LinkedHashMap<>();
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
            bestPerMetric.put(t.getMetric(), TargetVsActual.builder()
                    .metric(t.getMetric().name())
                    .target(t.getTarget())
                    .actual(actual)
                    .attainmentPct(pct)
                    .build());
        }
        return List.copyOf(bestPerMetric.values());
    }

    // ─────────────────────────── Helpers ───────────────────────────

    /**
     * Xếp hạng theo thước đo của chính role đó. Sắp lễ tân theo doanh thu là bảo họ
     * xếp cuối vì một việc họ không được giao.
     */
    private static java.util.Comparator<KpiSummary> rankingFor(StaffRole role) {
        if (role == StaffRole.SALES) {
            return (a, b) -> b.revenue().compareTo(a.revenue());
        }
        // Role khác: trả lời nhiều tin nhất lên trước; hoà thì ai đáp nhanh hơn thắng.
        return java.util.Comparator
                .comparingLong(KpiSummary::messagesSent).reversed()
                .thenComparing(s -> s.avgReplyMinutes() == null ? Integer.MAX_VALUE : s.avgReplyMinutes());
    }

    private Partner rootPartner(CallerContext ctx) {
        return partnerRepository.findById(ctx.rootId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found: " + ctx.rootId()));
    }

    private int resolveSla(CallerContext ctx) {
        Integer stored = rootPartner(ctx).getSlaResponseMinutes();
        return stored != null ? stored : DEFAULT_SLA_MINUTES;
    }

    private static LocalDateTime startOf(YearMonth ym) {
        return ym.atDay(1).atStartOfDay();
    }

    private static LocalDateTime endOf(YearMonth ym) {
        return ym.atEndOfMonth().atTime(23, 59, 59);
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

    /** Rỗng → SALES, giữ nguyên hành vi của client cũ chưa biết tham số này. */
    private static StaffRole parseRole(String raw) {
        if (raw == null || raw.isBlank()) return StaffRole.SALES;
        try {
            return StaffRole.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid staff role: " + raw);
        }
    }
}
