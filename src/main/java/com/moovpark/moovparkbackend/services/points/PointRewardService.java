package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointRewardGrant;
import com.moovpark.moovparkbackend.models.PointRewardRule;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.PointRewardGrantRepository;
import com.moovpark.moovparkbackend.repositories.PointRewardRuleRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13): trung tâm / tổ hợp tự đặt luật, job cộng điểm THƯỞNG vào ví
 * của phụ huynh khi bé đạt. Điểm thưởng giữ mọi luật cũ: có hạn, giá trị doanh thu 0, khu cho thuê / chi nhánh nhượng
 * quyền không nhận.
 *
 * <p>WHY ngân sách tháng + trần mỗi bé: điểm thưởng là quà — bé tiêu ở căng tin thì trung tâm chịu giá vốn. Hết ngân
 * sách thì ngừng phát trong tháng đó (không âm thầm vượt), trần mỗi bé chặn một bé "ăn" hết ngân sách.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointRewardService {

    /** Đi học đủ tháng: số buổi tối thiểu mặc định. */
    public static final int DEFAULT_MIN_SESSIONS = 4;

    private final PointRewardRuleRepository ruleRepository;
    private final PointRewardGrantRepository grantRepository;
    private final PointProgramRepository programRepository;
    private final PointProgramService programService;
    private final PointWalletService walletService;
    private final PointsAccessGuard accessGuard;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;

    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    public record RuleView(Integer id, PointRewardRuleType ruleType, boolean enabled, int points,
                           Integer scopePartnerId, String scopeName, Integer minSessions) {}

    public record GrantView(Integer id, PointRewardRuleType ruleType, Integer studentId, String studentName,
                            int points, String note, LocalDateTime createdAt) {}

    public record RewardsView(Integer monthlyBudgetPoints, Integer studentMonthlyCap, long grantedThisMonth,
                              List<RuleView> rules, List<GrantView> recentGrants) {}

    public record SaveRuleRequest(PointRewardRuleType ruleType, Boolean enabled, Integer points,
                                  Integer scopePartnerId, Integer minSessions) {}

    /** Kết quả một lần xét thưởng — job đếm để log. */
    public enum GrantOutcome { GRANTED, ALREADY_GRANTED, NO_PARENT, BUDGET_REACHED, STUDENT_CAP_REACHED, SKIPPED }

    // ───────────────────────────── admin ─────────────────────────────

    @Transactional(readOnly = true)
    public RewardsView view(CallerContext ctx) {
        Partner root = requireRewardsViewer(ctx);
        PointProgram program = programService.requireProgram(root.getId());
        Map<Integer, Partner> nodes = treeNodes(root);
        List<RuleView> rules = ruleRepository.findByRootPartnerIdOrderByIdAsc(root.getId()).stream()
                .map(r -> toView(r, nodes)).toList();
        List<PointRewardGrant> grants = grantRepository.findTop100ByRootPartnerIdOrderByIdDesc(root.getId());
        Map<Integer, PointRewardRuleType> ruleTypes = ruleRepository.findByRootPartnerIdOrderByIdAsc(root.getId()).stream()
                .collect(Collectors.toMap(PointRewardRule::getId, PointRewardRule::getRuleType));
        Map<Integer, String> names = studentRepository.findAllById(grants.stream().map(PointRewardGrant::getStudentId).distinct().toList())
                .stream().collect(Collectors.toMap(Student::getId, s -> s.getFullName() != null ? s.getFullName() : "#" + s.getId()));
        List<GrantView> recent = grants.stream().map(g -> new GrantView(g.getId(), ruleTypes.get(g.getRuleId()),
                g.getStudentId(), names.get(g.getStudentId()), g.getPoints(), g.getNote(), g.getCreatedAt())).toList();
        LocalDateTime[] month = monthWindow(YearMonth.now(ZoneId.of(zone)));
        return new RewardsView(program.getRewardMonthlyBudgetPoints(), program.getRewardStudentMonthlyCap(),
                grantRepository.sumRootPointsBetween(root.getId(), month[0], month[1]), rules, recent);
    }

    @Transactional
    public RewardsView saveSettings(CallerContext ctx, Integer monthlyBudgetPoints, Integer studentMonthlyCap) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        if ((monthlyBudgetPoints != null && monthlyBudgetPoints <= 0) || (studentMonthlyCap != null && studentMonthlyCap <= 0)) {
            throw new BusinessException("POINT_REWARD_INVALID", "Budget and per-student cap must be positive or empty.");
        }
        PointProgram program = programService.requireProgram(root.getId());
        program.setRewardMonthlyBudgetPoints(monthlyBudgetPoints);
        program.setRewardStudentMonthlyCap(studentMonthlyCap);
        programRepository.save(program);
        return view(ctx);
    }

    @Transactional
    public RewardsView saveRule(CallerContext ctx, Integer actorUserId, Integer ruleId, SaveRuleRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        programService.requireProgram(root.getId());
        PointRewardRule rule = ruleId == null
                ? PointRewardRule.builder().rootPartnerId(root.getId()).enabled(true).build()
                : ruleRepository.findById(ruleId).filter(r -> r.getRootPartnerId().equals(root.getId()))
                        .orElseThrow(() -> new ResourceNotFoundException("Reward rule not found: #" + ruleId));
        if (ruleId == null) {
            if (req.ruleType() == null) throw new BusinessException("POINT_REWARD_INVALID", "Pick a rule type.");
            rule.setRuleType(req.ruleType());
        }
        if (req.points() == null || req.points() <= 0) {
            throw new BusinessException("POINT_REWARD_INVALID", "Points must be positive.");
        }
        if (req.minSessions() != null && req.minSessions() <= 0) {
            throw new BusinessException("POINT_REWARD_INVALID", "Minimum sessions must be positive.");
        }
        if (req.scopePartnerId() != null) {
            Partner scope = treeNodes(root).get(req.scopePartnerId());
            if (scope == null) throw new ResourceNotFoundException("Unit not found in this tree: #" + req.scopePartnerId());
            if (isOutsideRewards(scope)) {
                throw new BusinessException("POINT_REWARD_INVALID",
                        "Partner-run units do not accept bonus points, so they cannot have learning rewards.");
            }
        }
        if (req.enabled() != null) rule.setEnabled(req.enabled());
        rule.setPoints(req.points());
        rule.setScopePartnerId(req.scopePartnerId());
        rule.setMinSessions(rule.getRuleType() == PointRewardRuleType.ATTENDANCE_FULL_MONTH ? req.minSessions() : null);
        rule.setUpdatedByUserId(actorUserId);
        ruleRepository.save(rule);
        log.info("Points reward rule saved: root={}, rule={}, type={}, points={}, scope={}, enabled={}",
                root.getId(), rule.getId(), rule.getRuleType(), rule.getPoints(), rule.getScopePartnerId(), rule.isEnabled());
        return view(ctx);
    }

    /**
     * Kiểm quyền + tháng cho "Xét thưởng ngay": chỉ chủ root, chỉ THÁNG ĐÃ KẾT THÚC (thưởng đi học đủ tháng giữa tháng
     * là sai — bé còn có thể vắng). {@code null} = tháng trước.
     */
    @Transactional(readOnly = true)
    public RunTarget requireRunNow(CallerContext ctx, YearMonth month) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        programService.findOpen(root.getId()).orElseThrow(() ->
                new BusinessException("POINT_PROGRAM_DISABLED", "The points wallet is turned off."));
        YearMonth current = YearMonth.now(ZoneId.of(zone));
        YearMonth target = month != null ? month : current.minusMonths(1);
        if (!target.isBefore(current)) {
            throw new BusinessException("POINT_REWARD_MONTH_NOT_OVER", "Full attendance can only be rewarded for a finished month.");
        }
        return new RunTarget(root.getId(), target);
    }

    public record RunTarget(Integer rootId, YearMonth month) {}

    /** Luật đang bật cho app phụ huynh xem "cách nhận điểm thưởng". Giáo viên / cây chưa có ví: danh sách rỗng. */
    @Transactional(readOnly = true)
    public List<RuleView> appRules(PointOwnerResolver.Owner owner) {
        if (owner.type() != PointWalletOwnerType.PARENT || programService.findOpen(owner.rootId()).isEmpty()) {
            return List.of();
        }
        Partner root = partnerRepository.findById(owner.rootId()).orElse(null);
        if (root == null) return List.of();
        Map<Integer, Partner> nodes = treeNodes(root);
        return ruleRepository.findByRootPartnerIdOrderByIdAsc(root.getId()).stream()
                .filter(PointRewardRule::isEnabled)
                .map(r -> toView(r, nodes)).toList();
    }

    // ───────────────────────────── job ─────────────────────────────

    /**
     * Xét thưởng một bé cho một luật, một kỳ. Transaction riêng (bên gọi là job): một bé lỗi không chặn bé khác.
     * Thứ tự: đã thưởng? → có phụ huynh? → ngân sách → trần bé → ví → dòng thưởng → cộng điểm → báo phụ huynh.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GrantOutcome grant(PointRewardRule rule, Integer studentId, String periodKey, String reasonDetail) {
        if (grantRepository.existsByRuleIdAndStudentIdAndPeriodKey(rule.getId(), studentId, periodKey)) {
            return GrantOutcome.ALREADY_GRANTED;
        }
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null || student.getParentId() == null) return GrantOutcome.NO_PARENT;
        PointProgram program = programService.findOpen(rule.getRootPartnerId()).orElse(null);
        if (program == null) return GrantOutcome.SKIPPED;

        LocalDateTime[] month = monthWindow(YearMonth.now(ZoneId.of(zone)));
        Integer budget = program.getRewardMonthlyBudgetPoints();
        if (budget != null && grantRepository.sumRootPointsBetween(rule.getRootPartnerId(), month[0], month[1])
                + rule.getPoints() > budget) {
            return GrantOutcome.BUDGET_REACHED;
        }
        Integer cap = program.getRewardStudentMonthlyCap();
        if (cap != null && grantRepository.sumStudentPointsBetween(rule.getRootPartnerId(), studentId, month[0], month[1])
                + rule.getPoints() > cap) {
            return GrantOutcome.STUDENT_CAP_REACHED;
        }

        PointWallet wallet;
        try {
            wallet = walletService.getOrCreate(rule.getRootPartnerId(), PointWalletOwnerType.PARENT, student.getParentId());
        } catch (ForbiddenException ex) {
            return GrantOutcome.SKIPPED; // phụ huynh không thuộc cây này
        }
        String child = student.getFullName() != null ? student.getFullName() : "Bé #" + studentId;
        String note = "Thưởng học tập: %s %s".formatted(child, reasonDetail);
        PointRewardGrant grant = grantRepository.save(PointRewardGrant.builder()
                .rootPartnerId(rule.getRootPartnerId())
                .ruleId(rule.getId())
                .studentId(studentId)
                .parentId(student.getParentId())
                .walletId(wallet.getId())
                .periodKey(periodKey)
                .points(rule.getPoints())
                .note(note.length() > 300 ? note.substring(0, 300) : note)
                .build());
        PointLedgerEntry entry = walletService.credit(new Credit(wallet.getId(), PointLedgerEntryType.BONUS_GRANT,
                0, rule.getPoints(), null, grant.getId(), null, "reward-" + grant.getId(), grant.getNote()));
        grant.setLedgerEntryId(entry.getId());
        grantRepository.save(grant);
        notifyParent(rule, student, program.getUnitName(),
                rule.getRuleType() == PointRewardRuleType.ATTENDANCE_FULL_MONTH ? monthLabel(periodKey) : null);
        return GrantOutcome.GRANTED;
    }

    /** Nút thuộc cây được thưởng học tập: chi nhánh / khu do công ty khác vận hành thì không (không nhận thưởng). */
    public static boolean isOutsideRewards(Partner node) {
        return node.getParentId() != null && node.getOperatedBy() == OperatedBy.THIRD_PARTY;
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /** "2026-09" → "09/2026". */
    static String monthLabel(String periodKey) {
        YearMonth m = YearMonth.parse(periodKey);
        return "%02d/%d".formatted(m.getMonthValue(), m.getYear());
    }

    /** [đầu tháng, đầu tháng sau) theo giờ tổ hợp, đổi về giờ máy chủ (cột created_at lưu theo giờ máy chủ). */
    LocalDateTime[] monthWindow(YearMonth month) {
        ZoneId tz = ZoneId.of(zone);
        LocalDate first = month.atDay(1);
        return new LocalDateTime[]{
                first.atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime(),
                first.plusMonths(1).atStartOfDay(tz).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()};
    }

    /** {@code monthLabel}: "09/2026" cho luật đi học đủ tháng, {@code null} cho luật nộp bài. */
    private void notifyParent(PointRewardRule rule, Student student, String unit, String monthLabel) {
        try {
            Integer userId = parentRepository.findById(student.getParentId()).map(p -> p.getUserId()).orElse(null);
            if (userId == null) return;
            String lang = tenantLanguageService.uiLangFor(rule.getRootPartnerId());
            String child = student.getFullName() != null ? student.getFullName() : "";
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_REWARD_TITLE);
            String body = rule.getRuleType() == PointRewardRuleType.ATTENDANCE_FULL_MONTH
                    ? ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_REWARD_ATTENDANCE_BODY,
                            child, monthLabel, rule.getPoints(), unit)
                    : ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_REWARD_HOMEWORK_BODY,
                            child, rule.getPoints(), unit);
            notificationService.notifyParentUser(rule.getRootPartnerId(), userId, title, body, null);
        } catch (Exception ex) {
            log.warn("Could not notify the parent of reward for student {}: {}", student.getId(), ex.getMessage());
        }
    }

    private Partner requireRewardsViewer(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean finance = ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
        if (!finance) throw new ForbiddenException("Only the owner or the accountant can see learning rewards.");
        return root;
    }

    private Map<Integer, Partner> treeNodes(Partner root) {
        Map<Integer, Partner> nodes = partnerRepository.findByParentId(root.getId()).stream()
                .collect(Collectors.toMap(Partner::getId, Function.identity()));
        nodes.put(root.getId(), root);
        return nodes;
    }

    private static RuleView toView(PointRewardRule r, Map<Integer, Partner> nodes) {
        Partner scope = r.getScopePartnerId() != null ? nodes.get(r.getScopePartnerId()) : null;
        return new RuleView(r.getId(), r.getRuleType(), r.isEnabled(), r.getPoints(), r.getScopePartnerId(),
                scope != null ? scope.getName() : null, r.getMinSessions());
    }
}
