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
import com.moovpark.moovparkbackend.models.Teacher;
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
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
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
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Thưởng học tập (W6, docs/WALLET_POINTS_PLAN.md §7.13–§7.15): trung tâm / tổ hợp tự đặt luật (đi học đủ tháng, nộp bài
 * đúng hạn, bài được điểm tốt, báo cáo học tập tốt), giáo viên thưởng tay trong hạn mức. Điểm THƯỞNG vào ví của phụ huynh; giữ mọi luật cũ:
 * có hạn, giá trị doanh thu 0, khu cho thuê / chi nhánh nhượng quyền không nhận.
 *
 * <p>WHY ngân sách tháng + trần mỗi bé (áp cho CẢ luật lẫn thưởng tay): điểm thưởng là quà — bé tiêu ở căng tin thì
 * trung tâm chịu giá vốn. Hết ngân sách thì ngừng phát trong tháng đó (không âm thầm vượt).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointRewardService {

    /** Đi học đủ tháng: số buổi tối thiểu mặc định. */
    public static final int DEFAULT_MIN_SESSIONS = 4;
    /** Thưởng theo điểm chấm: ngưỡng mặc định (≈ B- ≈ 8/10). */
    public static final int DEFAULT_MIN_SCORE_PERCENT = 80;

    private final PointRewardRuleRepository ruleRepository;
    private final PointRewardGrantRepository grantRepository;
    private final PointProgramRepository programRepository;
    private final PointProgramService programService;
    private final PointWalletService walletService;
    private final PointsAccessGuard accessGuard;
    private final PartnerRepository partnerRepository;
    private final StudentRepository studentRepository;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final EntityManager entityManager;

    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    public record RuleView(Integer id, PointRewardRuleType ruleType, boolean enabled, int points,
                           Integer scopePartnerId, String scopeName, Integer minSessions, Integer minScorePercent) {}

    /** {@code ruleType} null + {@code teacherName} khác null = giáo viên thưởng tay. */
    public record GrantView(Integer id, PointRewardRuleType ruleType, String teacherName, Integer studentId,
                            String studentName, int points, String note, LocalDateTime createdAt) {}

    public record RewardsView(Integer monthlyBudgetPoints, Integer studentMonthlyCap, Integer teacherMonthlyPoints,
                              Integer teacherMaxPoints, long grantedThisMonth, List<RuleView> rules,
                              List<GrantView> recentGrants) {}

    public record SaveRuleRequest(PointRewardRuleType ruleType, Boolean enabled, Integer points,
                                  Integer scopePartnerId, Integer minSessions, Integer minScorePercent) {}

    public record SettingsRequest(Integer monthlyBudgetPoints, Integer studentMonthlyCap,
                                  Integer teacherMonthlyPoints, Integer teacherMaxPoints) {}

    /** Màn "Thưởng điểm" của giáo viên: hạn mức tháng, đã dùng, và học sinh giáo viên đang dạy. */
    public record TeacherRewardsView(boolean enabled, Integer monthlyPoints, Integer maxPointsPerGrant,
                                     int usedThisMonth, String unitName, List<TeacherStudent> students) {}

    public record TeacherStudent(Integer studentId, String name, String className) {}

    public record TeacherGrantRequest(Integer studentId, Integer points, String reason) {}

    /** Kết quả một lần xét thưởng — job đếm để log. */
    public enum GrantOutcome { GRANTED, ALREADY_GRANTED, NO_PARENT, BUDGET_REACHED, STUDENT_CAP_REACHED,
        TEACHER_ALLOWANCE_REACHED, SKIPPED }

    // ───────────────────────────── admin ─────────────────────────────

    @Transactional(readOnly = true)
    public RewardsView view(CallerContext ctx) {
        Partner root = requireRewardsViewer(ctx);
        PointProgram program = programService.requireProgram(root.getId());
        Map<Integer, Partner> nodes = treeNodes(root);
        List<PointRewardRule> ruleRows = ruleRepository.findByRootPartnerIdOrderByIdAsc(root.getId());
        List<RuleView> rules = ruleRows.stream().map(r -> toView(r, nodes)).toList();
        Map<Integer, PointRewardRuleType> ruleTypes = ruleRows.stream()
                .collect(Collectors.toMap(PointRewardRule::getId, PointRewardRule::getRuleType));
        List<PointRewardGrant> grants = grantRepository.findTop100ByRootPartnerIdOrderByIdDesc(root.getId());
        Map<Integer, String> students = studentRepository.findAllById(grants.stream().map(PointRewardGrant::getStudentId).distinct().toList())
                .stream().collect(Collectors.toMap(Student::getId, s -> s.getFullName() != null ? s.getFullName() : "#" + s.getId()));
        Map<Integer, String> teachers = teacherRepository.findAllById(grants.stream().map(PointRewardGrant::getGrantedByTeacherId)
                        .filter(java.util.Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(Teacher::getId, t -> t.getFullName() != null ? t.getFullName() : "#" + t.getId()));
        List<GrantView> recent = grants.stream().map(g -> new GrantView(g.getId(),
                g.getRuleId() != null ? ruleTypes.get(g.getRuleId()) : null,
                g.getGrantedByTeacherId() != null ? teachers.get(g.getGrantedByTeacherId()) : null,
                g.getStudentId(), students.get(g.getStudentId()), g.getPoints(), g.getNote(), g.getCreatedAt())).toList();
        LocalDateTime[] month = monthWindow(YearMonth.now(ZoneId.of(zone)));
        return new RewardsView(program.getRewardMonthlyBudgetPoints(), program.getRewardStudentMonthlyCap(),
                program.getTeacherRewardMonthlyPoints(), program.getTeacherRewardMaxPoints(),
                grantRepository.sumRootPointsBetween(root.getId(), month[0], month[1]), rules, recent);
    }

    @Transactional
    public RewardsView saveSettings(CallerContext ctx, SettingsRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        for (Integer v : new Integer[]{req.monthlyBudgetPoints(), req.studentMonthlyCap(),
                req.teacherMonthlyPoints(), req.teacherMaxPoints()}) {
            if (v != null && v <= 0) {
                throw new BusinessException("POINT_REWARD_INVALID", "Limits must be positive or empty.");
            }
        }
        PointProgram program = programService.requireProgram(root.getId());
        program.setRewardMonthlyBudgetPoints(req.monthlyBudgetPoints());
        program.setRewardStudentMonthlyCap(req.studentMonthlyCap());
        program.setTeacherRewardMonthlyPoints(req.teacherMonthlyPoints());
        program.setTeacherRewardMaxPoints(req.teacherMaxPoints());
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
        if (req.minScorePercent() != null && (req.minScorePercent() < 1 || req.minScorePercent() > 100)) {
            throw new BusinessException("POINT_REWARD_INVALID", "The minimum score must be between 1 and 100%.");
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
        boolean scored = rule.getRuleType() == PointRewardRuleType.HOMEWORK_SCORE
                || rule.getRuleType() == PointRewardRuleType.REPORT_SCORE;
        rule.setMinScorePercent(scored
                ? (req.minScorePercent() != null ? req.minScorePercent() : DEFAULT_MIN_SCORE_PERCENT) : null);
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

    // ───────────────────────────── giáo viên thưởng tay ─────────────────────────────

    /**
     * Màn "Thưởng điểm" của giáo viên. {@code enabled=false} khi tổ hợp / trung tâm chưa cấp hạn mức (hoặc chưa có ví điểm).
     * Học sinh = bé đang học lớp giáo viên chủ nhiệm HOẶC có buổi giáo viên được xếp dạy (kể cả dạy thay).
     */
    @Transactional(readOnly = true)
    public TeacherRewardsView teacherView(PointOwnerResolver.Owner owner) {
        requireTeacher(owner);
        PointProgram program = programService.findOpen(owner.rootId()).orElse(null);
        if (program == null || program.getTeacherRewardMonthlyPoints() == null) {
            return new TeacherRewardsView(false, null, null, 0, program != null ? program.getUnitName() : null, List.of());
        }
        return new TeacherRewardsView(true, program.getTeacherRewardMonthlyPoints(), program.getTeacherRewardMaxPoints(),
                teacherUsedThisMonth(owner.id()), program.getUnitName(), teacherStudents(owner.rootId(), owner.id()));
    }

    /** Giáo viên thưởng tay một bé. Kiểm: có hạn mức, ≤ tối đa mỗi lần, còn hạn mức tháng, bé do giáo viên dạy. */
    @Transactional
    public TeacherRewardsView teacherGrant(PointOwnerResolver.Owner owner, TeacherGrantRequest req) {
        requireTeacher(owner);
        PointProgram program = programService.findOpen(owner.rootId()).orElseThrow(() ->
                new BusinessException("POINT_PROGRAM_DISABLED", "The points wallet is turned off."));
        Integer monthly = program.getTeacherRewardMonthlyPoints();
        if (monthly == null) {
            throw new BusinessException("POINT_TEACHER_REWARD_OFF", "Teachers cannot give points here yet.");
        }
        int points = req.points() != null ? req.points() : 0;
        if (points <= 0 || (program.getTeacherRewardMaxPoints() != null && points > program.getTeacherRewardMaxPoints())) {
            throw new BusinessException("POINT_TEACHER_REWARD_MAX", "You can give at most %s points at a time."
                    .formatted(program.getTeacherRewardMaxPoints()));
        }
        String reason = req.reason() == null ? "" : req.reason().trim();
        if (reason.isEmpty()) {
            throw new BusinessException("POINT_REWARD_INVALID", "Say why the child earned the points.");
        }
        boolean teaches = teacherStudents(owner.rootId(), owner.id()).stream()
                .anyMatch(s -> s.studentId().equals(req.studentId()));
        if (!teaches) {
            throw new ForbiddenException("You can only reward children you teach.");
        }
        String teacherName = owner.name() != null ? owner.name() : "";
        GrantOutcome outcome = doGrant(owner.rootId(), null, owner.id(), req.studentId(),
                "t-" + UUID.randomUUID().toString().replace("-", ""), points, reason.length() > 200 ? reason.substring(0, 200) : reason,
                Notice.teacher(teacherName, reason));
        switch (outcome) {
            case GRANTED -> log.info("Teacher reward: teacher={}, student={}, +{}", owner.id(), req.studentId(), points);
            case BUDGET_REACHED -> throw new BusinessException("POINT_REWARD_BUDGET", "This month's reward budget is used up.");
            case STUDENT_CAP_REACHED -> throw new BusinessException("POINT_REWARD_STUDENT_CAP",
                    "This child has reached this month's reward limit.");
            case TEACHER_ALLOWANCE_REACHED -> throw new BusinessException("POINT_TEACHER_ALLOWANCE",
                    "Your monthly allowance of %d points is used up.".formatted(monthly));
            default -> throw new BusinessException("POINT_REWARD_INVALID", "This child cannot receive points right now.");
        }
        return teacherView(owner);
    }

    // ───────────────────────────── job ─────────────────────────────

    /**
     * Xét thưởng một bé cho một luật, một kỳ. Transaction riêng (bên gọi là job): một bé lỗi không chặn bé khác.
     *
     * @param notice nội dung push cho phụ huynh ({@link Notice})
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GrantOutcome grant(PointRewardRule rule, Integer studentId, String periodKey, String reasonDetail, Notice notice) {
        return doGrant(rule.getRootPartnerId(), rule.getId(), null, studentId, periodKey, rule.getPoints(), reasonDetail, notice);
    }

    /** Nút thuộc cây được thưởng học tập: chi nhánh / khu do công ty khác vận hành thì không (không nhận thưởng). */
    public static boolean isOutsideRewards(Partner node) {
        return node.getParentId() != null && node.getOperatedBy() == OperatedBy.THIRD_PARTY;
    }

    /** Nội dung push "Bé được thưởng điểm" — mỗi nguồn thưởng một mẫu câu đã dịch, kèm tối đa hai tham số riêng. */
    public record Notice(ParentNotificationI18n.Key body, String arg, String arg2) {
        public static Notice attendance(String monthLabel) {
            return new Notice(ParentNotificationI18n.Key.POINTS_REWARD_ATTENDANCE_BODY, monthLabel, null);
        }
        public static Notice homework() {
            return new Notice(ParentNotificationI18n.Key.POINTS_REWARD_HOMEWORK_BODY, null, null);
        }
        public static Notice score(String grade) {
            return new Notice(ParentNotificationI18n.Key.POINTS_REWARD_SCORE_BODY, grade, null);
        }
        public static Notice report(int percent) {
            return new Notice(ParentNotificationI18n.Key.POINTS_REWARD_REPORT_BODY, percent + "%", null);
        }
        public static Notice teacher(String teacherName, String reason) {
            return new Notice(ParentNotificationI18n.Key.POINTS_REWARD_TEACHER_BODY, teacherName, reason);
        }
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /**
     * Thứ tự: có phụ huynh? → ngân sách → trần bé → ví → dòng thưởng → cộng điểm → báo phụ huynh. Dùng chung cho luật và
     * thưởng tay (đúng một trong {@code ruleId} / {@code teacherId}).
     */
    private GrantOutcome doGrant(Integer rootId, Integer ruleId, Integer teacherId, Integer studentId, String periodKey,
                                 int points, String reasonDetail, Notice notice) {
        Student student = studentRepository.findById(studentId).orElse(null);
        if (student == null || student.getParentId() == null) return GrantOutcome.NO_PARENT;
        PointWallet wallet;
        try {
            wallet = walletService.getOrCreate(rootId, PointWalletOwnerType.PARENT, student.getParentId());
        } catch (ForbiddenException ex) {
            return GrantOutcome.SKIPPED; // phụ huynh không thuộc cây này
        }
        // Lock wallet first, then program. Every grant in this root queues on the program before checking shared budget;
        // grants for the same child also queue on the wallet before checking that child's cap.
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        PointProgram program = programRepository.findByRootPartnerIdForUpdate(rootId)
                .filter(PointProgram::isEnabled).orElse(null);
        if (program == null || !accessGuard.isAvailable(rootId)) return GrantOutcome.SKIPPED;

        if (ruleId != null && grantRepository.existsByRuleIdAndStudentIdAndPeriodKey(ruleId, studentId, periodKey)) {
            return GrantOutcome.ALREADY_GRANTED;
        }
        LocalDateTime[] month = monthWindow(YearMonth.now(ZoneId.of(zone)));
        if (teacherId != null && program.getTeacherRewardMonthlyPoints() != null
                && teacherUsedThisMonth(teacherId) + points > program.getTeacherRewardMonthlyPoints()) {
            return GrantOutcome.TEACHER_ALLOWANCE_REACHED;
        }
        Integer budget = program.getRewardMonthlyBudgetPoints();
        if (budget != null && grantRepository.sumRootPointsBetween(rootId, month[0], month[1]) + points > budget) {
            return GrantOutcome.BUDGET_REACHED;
        }
        Integer cap = program.getRewardStudentMonthlyCap();
        if (cap != null && grantRepository.sumStudentPointsBetween(rootId, studentId, month[0], month[1]) + points > cap) {
            return GrantOutcome.STUDENT_CAP_REACHED;
        }
        String child = student.getFullName() != null ? student.getFullName() : "Bé #" + studentId;
        String note = (teacherId != null ? "Giáo viên thưởng: %s — %s" : "Thưởng học tập: %s %s").formatted(child, reasonDetail);
        PointRewardGrant grant = grantRepository.save(PointRewardGrant.builder()
                .rootPartnerId(rootId)
                .ruleId(ruleId)
                .grantedByTeacherId(teacherId)
                .studentId(studentId)
                .parentId(student.getParentId())
                .walletId(wallet.getId())
                .periodKey(periodKey)
                .points(points)
                .note(note.length() > 300 ? note.substring(0, 300) : note)
                .build());
        PointLedgerEntry entry = walletService.credit(new Credit(wallet.getId(), PointLedgerEntryType.BONUS_GRANT,
                0, points, null, grant.getId(), null, "reward-" + grant.getId(), grant.getNote()));
        grant.setLedgerEntryId(entry.getId());
        grantRepository.save(grant);
        notifyParent(rootId, student, points, program.getUnitName(), notice);
        return GrantOutcome.GRANTED;
    }

    private int teacherUsedThisMonth(Integer teacherId) {
        LocalDateTime[] month = monthWindow(YearMonth.now(ZoneId.of(zone)));
        Object sum = entityManager.createQuery("SELECT COALESCE(SUM(g.points), 0) FROM PointRewardGrant g "
                        + "WHERE g.grantedByTeacherId = :tid AND g.createdAt >= :from AND g.createdAt < :to")
                .setParameter("tid", teacherId).setParameter("from", month[0]).setParameter("to", month[1])
                .getSingleResult();
        return ((Number) sum).intValue();
    }

    /** Bé đang học (chưa rút) lớp giáo viên chủ nhiệm hoặc có buổi giáo viên dạy; bỏ nút do công ty khác vận hành. */
    private List<TeacherStudent> teacherStudents(Integer rootId, Integer teacherId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT s.id, s.full_name, MIN(c.class_name)
                FROM student_classes sc
                JOIN classes c ON c.id = sc.class_id
                JOIN students s ON s.id = sc.student_id
                JOIN partners p ON p.id = c.partner_id
                WHERE COALESCE(sc.is_withdrawn, false) = false
                  AND (c.teacher_id = :tid
                       OR EXISTS (SELECT 1 FROM class_schedules cs WHERE cs.class_id = c.id AND cs.teacher_id = :tid))
                  AND (p.id = :root OR p.parent_id = :root)
                  AND (p.parent_id IS NULL OR p.operated_by <> 'THIRD_PARTY')
                  AND s.parent_id IS NOT NULL
                GROUP BY s.id, s.full_name
                ORDER BY s.full_name
                """)
                .setParameter("tid", teacherId).setParameter("root", rootId).getResultList();
        return rows.stream().map(r -> new TeacherStudent(((Number) r[0]).intValue(),
                r[1] != null ? r[1].toString() : null, r[2] != null ? r[2].toString() : null)).toList();
    }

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

    private void notifyParent(Integer rootId, Student student, int points, String unit, Notice notice) {
        try {
            Integer userId = parentRepository.findById(student.getParentId()).map(p -> p.getUserId()).orElse(null);
            if (userId == null) return;
            String lang = tenantLanguageService.uiLangFor(rootId);
            String child = student.getFullName() != null ? student.getFullName() : "";
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_REWARD_TITLE);
            String body = switch (notice.body()) {
                case POINTS_REWARD_ATTENDANCE_BODY -> ParentNotificationI18n.t(lang, notice.body(), child, notice.arg(), points, unit);
                case POINTS_REWARD_SCORE_BODY, POINTS_REWARD_REPORT_BODY ->
                        ParentNotificationI18n.t(lang, notice.body(), child, notice.arg(), points, unit);
                case POINTS_REWARD_TEACHER_BODY ->
                        ParentNotificationI18n.t(lang, notice.body(), child, notice.arg(), points, unit, notice.arg2());
                default -> ParentNotificationI18n.t(lang, notice.body(), child, points, unit);
            };
            notificationService.notifyParentUser(rootId, userId, title, body, null);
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

    private static void requireTeacher(PointOwnerResolver.Owner owner) {
        if (owner.type() != PointWalletOwnerType.TEACHER) {
            throw new ForbiddenException("Only teachers give learning rewards.");
        }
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
                scope != null ? scope.getName() : null, r.getMinSessions(), r.getMinScorePercent());
    }
}
