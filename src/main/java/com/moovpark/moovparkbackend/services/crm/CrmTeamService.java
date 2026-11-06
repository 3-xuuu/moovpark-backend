package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmTerritoryRule;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmAuditEventRepository;
import com.moovpark.moovparkbackend.repositories.CrmTerritoryRuleRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.impl.SystemSalesService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Màn "Đội của tôi" của giám đốc nước (06/11): quản nhân viên sales trong nước mình và xem tổng quan đội.
 *
 * <p>Giám đốc = sales có dòng {@code staff_territories} với {@code is_manager=true}. Mọi kiểm quyền đi qua
 * {@link CrmScope#canReassignIn} giống Luật vùng và Điều phối lead, nên "giám đốc của nước X" chỉ có một định nghĩa.</p>
 *
 * <p><b>Ai thuộc đội của giám đốc:</b> người chỉ có vai SYSTEM_SALES, không là giám đốc ở nước nào, và MỌI vùng sales của họ
 * nằm trong các nước giám đốc quản. Người làm cả ở nước khác thì chỉ HQ xử lý: một giám đốc không được khoá người mà giám đốc
 * nước khác đang dùng.</p>
 *
 * <p><b>Rào chắn khi tạo tài khoản</b> (WHY: trước đây chỉ admin tạo được để một tài khoản sales bị lộ không tự nhân bản):
 * chỉ tạo vai SYSTEM_SALES thường (không phong giám đốc), chỉ ở nước mình quản, tối đa {@code app.crm.team.daily-create-cap}
 * tài khoản mỗi ngày, mọi lần tạo có nhật ký và báo ngay cho mọi admin.</p>
 */
@Service
public class CrmTeamService {

    static final String AUDIT_CREATED = "TEAM_MEMBER_CREATED";
    static final String AUDIT_LOCKED = "TEAM_MEMBER_LOCKED";
    static final String AUDIT_UNLOCKED = "TEAM_MEMBER_UNLOCKED";
    static final String AUDIT_PASSWORD = "TEAM_PASSWORD_RESET";
    private static final String SALES = UserRole.SYSTEM_SALES.name();
    private static final int PASSWORD_RESETS_PER_DAY = 3;

    // ───────────────────────── dữ liệu vào / ra ─────────────────────────

    public record Member(Integer userId, String fullName, String email, String phone, boolean active, boolean manager,
                         List<String> countries, List<Coverage> coverage, LocalDateTime createdAt) {
    }

    public record Coverage(Integer ruleId, String country, String subdivisionCode, String subdivisionName) {
    }

    public record CreateMember(String fullName, String email, String phone, String country, List<String> subdivisionCodes) {
    }

    public record LockMember(Integer handoverUserId) {
    }

    public record LockResult(Integer userId, Integer handoverUserId, int contactsMoved, int dealsMoved, int rulesMoved,
                             int leadsReleased) {
    }

    /** Số liệu một sales trong kỳ; tiền tách theo loại tiền ({@code money}). */
    public record RepOverview(Integer userId, String name, boolean active, boolean manager,
                              Leads leads, Sla sla, Activity activity, Snapshot snapshot, List<Money> money) {
    }

    public record Leads(long open, long pending, long accepted, long declined, long expired) {
    }

    public record Sla(long sample, long met, long breached, Double passRate) {
    }

    public record Activity(long oneToOne, long calls, long notes, long replies, long tasksDone, long dealsCreated, long dealsWon) {
    }

    public record Snapshot(long pendingLeads, long overdueLeads, long staleLeads, long overdueTasks) {
    }

    public record Money(String currency, long openDeals, BigDecimal openValue, long won, long lost, BigDecimal wonValue,
                        BigDecimal collected, BigDecimal commissionEstimated, BigDecimal commissionAwaiting,
                        BigDecimal commissionApproved, BigDecimal commissionPaid) {
    }

    public record Overview(LocalDate from, LocalDate to, List<String> countries, List<RepOverview> reps) {
    }

    private final CrmScopeService scopeService;
    private final UserRepository userRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final CrmTerritoryRuleRepository ruleRepository;
    private final CrmTerritoryRuleService ruleService;
    private final CrmSubdivisions subdivisions;
    private final SystemSalesService accounts;
    private final CrmAssignmentService assignments;
    private final CrmAuditService auditService;
    private final CrmAuditEventRepository auditRepository;
    private final CrmNotificationService notificationService;
    private final CrmLeadBoardService leadBoard;
    private final CrmReportService reports;
    private final CrmCommissionService commissions;
    private final JdbcTemplate jdbc;
    private final int dailyCreateCap;

    public CrmTeamService(CrmScopeService scopeService, UserRepository userRepository, StaffTerritoryRepository territoryRepository,
                          CrmTerritoryRuleRepository ruleRepository, CrmTerritoryRuleService ruleService,
                          CrmSubdivisions subdivisions, SystemSalesService accounts, CrmAssignmentService assignments,
                          CrmAuditService auditService, CrmAuditEventRepository auditRepository,
                          CrmNotificationService notificationService, CrmLeadBoardService leadBoard, CrmReportService reports,
                          CrmCommissionService commissions, JdbcTemplate jdbc,
                          @Value("${app.crm.team.daily-create-cap:5}") int dailyCreateCap) {
        this.scopeService = scopeService;
        this.userRepository = userRepository;
        this.territoryRepository = territoryRepository;
        this.ruleRepository = ruleRepository;
        this.ruleService = ruleService;
        this.subdivisions = subdivisions;
        this.accounts = accounts;
        this.assignments = assignments;
        this.auditService = auditService;
        this.auditRepository = auditRepository;
        this.notificationService = notificationService;
        this.leadBoard = leadBoard;
        this.reports = reports;
        this.commissions = commissions;
        this.jdbc = jdbc;
        this.dailyCreateCap = dailyCreateCap;
    }

    // ───────────────────────── nhân viên ─────────────────────────

    /** Sales có vùng ở các nước người xem quản (admin: mọi nước, hoặc nước chọn). */
    @Transactional(readOnly = true)
    public List<Member> members(User viewer, String country) {
        CrmScope scope = scopeService.of(viewer);
        Set<String> countries = CrmLeadBoardService.managedCountries(scope, country);
        List<StaffTerritory> rows = countries == null ? territoryRepository.findByRole(SALES)
                : territoryRepository.findByCountryInAndRole(countries, SALES);
        Map<Integer, List<StaffTerritory>> byUser = rows.stream()
                .collect(Collectors.groupingBy(t -> t.getUserId().intValue(), LinkedHashMap::new, Collectors.toList()));
        if (byUser.isEmpty()) return List.of();
        Map<Integer, User> users = userRepository.findAllById(byUser.keySet()).stream()
                .collect(Collectors.toMap(User::getId, u -> u));
        // Một câu cho cả đội, không một câu mỗi người.
        Map<Integer, List<CrmTerritoryRule>> rules = ruleRepository.findByUserIdIn(byUser.keySet()).stream()
                .collect(Collectors.groupingBy(CrmTerritoryRule::getUserId));
        List<Member> out = new ArrayList<>();
        for (var e : byUser.entrySet()) {
            User u = users.get(e.getKey());
            if (u == null) continue;
            out.add(member(u, e.getValue(), rules.getOrDefault(e.getKey(), List.of()), countries));
        }
        out.sort(Comparator.comparing((Member m) -> !m.active()).thenComparing(m -> m.fullName() == null ? "" : m.fullName()));
        return out;
    }

    /**
     * Tạo tài khoản sales ở một nước mình quản, kèm tỉnh phụ trách. Cùng một transaction: lỗi ở tỉnh thì không còn tài
     * khoản nửa vời. Email mật khẩu tạm gửi trong transaction như màn admin (gửi lỗi thì cả lần tạo huỷ).
     */
    @Transactional
    public Member create(User actor, CreateMember request) {
        CrmScope scope = scopeService.of(actor);
        String country = normalizeCountry(request.country());
        if (!scope.canReassignIn(country)) {
            throw new ForbiddenException("Bạn chỉ tạo được nhân viên ở nước mình quản lý");
        }
        String fullName = required(request.fullName(), 255, "Họ tên");
        String email = required(request.email(), 100, "Email").toLowerCase(Locale.ROOT);
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BusinessException("TEAM_EMAIL_INVALID", "Email không hợp lệ");
        }
        String phone = request.phone() == null || request.phone().isBlank() ? null : request.phone().trim();
        if (phone != null && phone.length() > 15) {
            throw new BusinessException("TEAM_PHONE_INVALID", "Số điện thoại tối đa 15 ký tự");
        }
        List<String> subs = request.subdivisionCodes() == null ? List.of() : request.subdivisionCodes().stream()
                .filter(Objects::nonNull).map(s -> s.trim().toUpperCase(Locale.ROOT)).filter(s -> !s.isEmpty()).distinct().toList();
        for (String sub : subs) {
            if (!subdivisions.exists(country, sub)) {
                throw new BusinessException("CRM_RULE_SUBDIVISION_INVALID", "Mã tỉnh/thành không có trong danh mục của nước " + country);
            }
        }
        if (!scope.admin()) {
            long today = auditRepository.countByActorUserIdAndActionAndCreatedAtGreaterThanEqual(
                    actor.getId(), AUDIT_CREATED, LocalDate.now().atStartOfDay());
            if (today >= dailyCreateCap) {
                throw new BusinessException("TEAM_CREATE_LIMIT",
                        "Hôm nay bạn đã tạo " + dailyCreateCap + " tài khoản. Liên hệ HQ nếu cần tạo thêm");
            }
        }

        User user = accounts.createAccount(fullName, email, phone);
        territoryRepository.save(StaffTerritory.builder().userId(user.getId().longValue()).country(country).role(SALES)
                .manager(false).createdAt(LocalDateTime.now()).build());
        for (String sub : subs) {
            ruleService.add(actor, scope, country, sub, null, user.getId());
        }
        // Không ghi email vào nhật ký (quy ước của crm_audit_events): chỉ id và nước.
        auditService.record(AUDIT_CREATED, actor.getId(), null, null,
                Map.of("userId", user.getId(), "country", country, "subdivisions", subs));
        notifyAdmins(actor, user, country);
        return member(user, territoryRepository.findByUserIdAndRole(user.getId().longValue(), SALES),
                ruleRepository.findByUserId(user.getId()), null);
    }

    /**
     * Khoá nhân viên và bàn giao việc đang mở. Thứ tự có chủ ý: luật tỉnh chuyển sang người nhận TRƯỚC, rồi khoá tài khoản, rồi
     * trả lead đang chờ nhận về chia lại — để routing (bỏ qua tài khoản đã khoá) chọn đúng người nhận theo luật mới.
     * Hoa hồng đã có giữ nguyên người cũ: tiền đó thuộc deal họ đã chốt.
     */
    @Transactional
    public LockResult lock(User actor, Integer userId, LockMember request) {
        CrmScope scope = scopeService.of(actor);
        User target = requireMember(scope, userId);
        Set<String> countries = salesCountries(target.getId());
        Integer handoverId = request == null || request.handoverUserId() == null ? actor.getId() : request.handoverUserId();
        if (handoverId.equals(target.getId())) {
            throw new BusinessException("TEAM_HANDOVER_INVALID", "Người nhận bàn giao phải là người khác");
        }
        User handover = userRepository.findById(handoverId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người nhận " + handoverId));
        if (!handover.isEnabled() || !handover.getRoles().contains(UserRole.SYSTEM_SALES) && !handover.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            throw new BusinessException("TEAM_HANDOVER_INVALID", "Người nhận bàn giao phải là sales hoặc admin đang hoạt động");
        }
        Set<String> handoverCountries = salesCountries(handover.getId());
        if (!handover.getRoles().contains(UserRole.SYSTEM_ADMIN) && !handoverCountries.containsAll(countries)) {
            throw new BusinessException("TEAM_HANDOVER_INVALID", "Người nhận bàn giao phải có vùng sales ở " + String.join(", ", countries));
        }

        // Luật tỉnh: chỉ chuyển sang người nhận khi họ CÓ vùng sales ở nước của luật (admin không có vùng nên routing bỏ qua họ, luật
        // trỏ vào đó thành mồ côi) và họ chưa có đúng luật đó (ràng buộc duy nhất theo nước, tỉnh, người: chuyển trùng là lỗi 500).
        // Luật không chuyển được thì xoá: tỉnh đó quay về chia chung cho sales của nước, đúng như tỉnh chưa có luật.
        jdbc.update("""
                DELETE FROM crm_territory_rules r
                WHERE r.user_id = ?
                  AND (NOT EXISTS (SELECT 1 FROM staff_territories t
                                   WHERE t.user_id = ? AND t.country = r.country AND t.role = 'SYSTEM_SALES')
                       OR EXISTS (SELECT 1 FROM crm_territory_rules h
                                  WHERE h.user_id = ? AND h.country = r.country
                                    AND COALESCE(h.subdivision_code, '') = COALESCE(r.subdivision_code, '')
                                    AND COALESCE(h.postal_prefix, '') = COALESCE(r.postal_prefix, '')))
                """, target.getId(), handover.getId().longValue(), handover.getId());
        int rules = jdbc.update("UPDATE crm_territory_rules SET user_id = ? WHERE user_id = ?", handover.getId(), target.getId());
        target.setIsActive(false);
        userRepository.saveAndFlush(target);
        int released = assignments.enabled() ? assignments.releasePendingOf(target.getId(), actor.getId()) : 0;
        // Khách đã nhận (không còn PENDING) và deal mở chuyển chủ. Khách đang PENDING đã được chia lại ở bước trên.
        int contacts = jdbc.update("""
                UPDATE crm_contacts SET owner_user_id = ?, owner_assigned_at = now(), updated_at = now()
                WHERE owner_user_id = ? AND erased_at IS NULL AND COALESCE(assignment_status, 'ACCEPTED') <> 'PENDING'
                  AND stage NOT IN ('WON','LOST')
                """, handover.getId(), target.getId());
        int deals = jdbc.update("""
                UPDATE crm_deals SET owner_user_id = ?, updated_at = now()
                WHERE owner_user_id = ? AND stage NOT IN ('WON','LOST')
                """, handover.getId(), target.getId());
        jdbc.update("UPDATE crm_tasks SET assignee_user_id = ? WHERE assignee_user_id = ? AND done_at IS NULL",
                handover.getId(), target.getId());
        auditService.record(AUDIT_LOCKED, actor.getId(), null, null, Map.of("userId", target.getId(),
                "handoverUserId", handover.getId(), "contacts", contacts, "deals", deals, "rules", rules, "leadsReleased", released));
        return new LockResult(target.getId(), handover.getId(), contacts, deals, rules, released);
    }

    /** Mở lại tài khoản. Không lấy lại khách đã bàn giao: người nhận đã làm tiếp, kéo về sẽ gây lẫn. */
    @Transactional
    public Member unlock(User actor, Integer userId) {
        CrmScope scope = scopeService.of(actor);
        User target = requireMember(scope, userId);
        target.setIsActive(true);
        userRepository.save(target);
        auditService.record(AUDIT_UNLOCKED, actor.getId(), null, null, Map.of("userId", target.getId()));
        return member(target, territoryRepository.findByUserIdAndRole(target.getId().longValue(), SALES),
                ruleRepository.findByUserId(target.getId()), null);
    }

    /** Gửi mật khẩu tạm mới tới email của nhân viên. Tối đa 3 lần mỗi người mỗi ngày để nút này không thành công cụ quấy rối. */
    @Transactional
    public void resetPassword(User actor, Integer userId) {
        CrmScope scope = scopeService.of(actor);
        User target = requireMember(scope, userId);
        if (!target.isEnabled()) {
            throw new BusinessException("TEAM_MEMBER_LOCKED", "Tài khoản đang khoá. Mở lại trước khi gửi mật khẩu");
        }
        Long sent = jdbc.queryForObject("""
                SELECT count(*) FROM crm_audit_events
                WHERE action = ? AND created_at >= ? AND detail LIKE ?
                """, Long.class, AUDIT_PASSWORD, LocalDate.now().atStartOfDay(), "%\"userId\":" + target.getId() + "}%");
        if (sent != null && sent >= PASSWORD_RESETS_PER_DAY) {
            throw new BusinessException("TEAM_PASSWORD_LIMIT", "Hôm nay đã gửi " + PASSWORD_RESETS_PER_DAY + " lần cho người này");
        }
        accounts.sendNewTemporaryPassword(target);
        auditService.record(AUDIT_PASSWORD, actor.getId(), null, null, Map.of("userId", target.getId()));
    }

    // ───────────────────────── tổng quan ─────────────────────────

    /**
     * Tổng quan đội trong kỳ. Ghép số từ các truy vấn sẵn có (Điều phối lead, báo cáo hoạt động và SLA, deal và hoa hồng
     * theo từng sales); mỗi nguồn là một hoặc hai câu GROUP BY nên số truy vấn không tăng theo số người.
     */
    @Transactional(readOnly = true)
    public Overview overview(User viewer, String country, LocalDate from, LocalDate to) {
        CrmScope scope = scopeService.of(viewer);
        Set<String> countries = CrmLeadBoardService.managedCountries(scope, country);
        ReportWindow window = reports.windowFor(viewer, from, to);
        String cc = country == null || country.isBlank() ? null : country.trim().toUpperCase(Locale.ROOT);

        Map<Integer, RepBuilder> reps = new LinkedHashMap<>();
        for (Member m : members(viewer, cc)) {
            reps.put(m.userId(), new RepBuilder(m.userId(), m.fullName(), m.active(), m.manager()));
        }

        for (var r : leadBoard.board(scope, cc, window.from(), window.to()).reps()) {
            if (r.userId() == null) continue;
            rep(reps, r.userId(), r.name()).leads = new Leads(r.open(), r.pending(), r.accepted(), r.declined(), r.expired());
        }
        for (var o : reports.responseTime(viewer, scope, window.from(), window.to(), null, cc).byOwner()) {
            Integer id = parseId(o.key());
            if (id == null) continue;
            rep(reps, id, o.label()).sla = new Sla(o.sample(), o.met(), o.breached(), o.passRate() == null ? null : o.passRate().rate());
        }
        for (var o : reports.activity(viewer, scope, window.from(), window.to(), null, cc, null).byOwner()) {
            if (o.userId() == null) continue;
            var c = o.counts();
            rep(reps, o.userId(), o.name()).activity = new Activity(c.oneToOne(), c.calls(), c.notes(), c.replies(),
                    c.tasksDone(), c.dealsCreated(), c.dealsWon());
        }
        for (var s : reports.snapshotByOwner(viewer, scope, cc)) {
            rep(reps, s.ownerId(), null).snapshot = new Snapshot(s.pendingLeads(), s.overdueLeads(), s.staleLeads(), s.overdueTasks());
        }
        for (var d : reports.dealsByOwner(viewer, scope, window.from(), window.to(), cc)) {
            MoneyBuilder m = rep(reps, d.ownerId(), null).money(d.currency());
            m.openDeals = d.openDeals();
            m.openValue = d.openValue();
            m.won = d.won();
            m.lost = d.lost();
            m.wonValue = d.wonValue();
        }
        var commissionFilter = new CrmCommissionService.Filter(null, cc, null, window.from(), window.to());
        for (var t : commissions.totalsByOwner(viewer, commissionFilter)) {
            MoneyBuilder m = rep(reps, t.ownerId(), null).money(t.currency());
            m.collected = t.collected();
            m.estimated = t.estimated();
            m.awaiting = t.awaitingApproval();
            m.approved = t.approved();
            m.paid = t.paid();
        }

        // Người có số liệu nhưng không còn trong đội (đã chuyển nước, tài khoản cũ): lấy tên một lần cho cả nhóm.
        List<Integer> unnamed = reps.values().stream().filter(r -> r.name == null).map(r -> r.userId).toList();
        if (!unnamed.isEmpty()) {
            for (User u : userRepository.findAllById(unnamed)) {
                RepBuilder r = reps.get(u.getId());
                r.name = u.getFullName();
                r.active = u.isEnabled();
            }
        }
        List<RepOverview> out = reps.values().stream().map(RepBuilder::build)
                .sorted(Comparator.comparing((RepOverview r) -> !r.active()).thenComparing(r -> r.name() == null ? "" : r.name()))
                .toList();
        List<String> shown = countries == null ? List.of() : countries.stream().sorted().toList();
        return new Overview(window.from(), window.to(), shown, out);
    }

    // ───────────────────────── nội bộ ─────────────────────────

    /**
     * Người được thao tác: tồn tại, chỉ là sales thường (không admin, không giám đốc ở đâu), và mọi nước sales của họ nằm trong
     * nước người gọi quản. Admin thao tác được mọi sales không phải admin.
     */
    private User requireMember(CrmScope scope, Integer userId) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy nhân viên " + userId));
        if (!target.getRoles().contains(UserRole.SYSTEM_SALES) || target.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
            throw new ForbiddenException("Chỉ quản lý được tài khoản sales");
        }
        if (scope.admin()) return target;
        List<StaffTerritory> rows = territoryRepository.findByUserIdAndRole(target.getId().longValue(), SALES);
        boolean isManager = rows.stream().anyMatch(StaffTerritory::isManager);
        boolean inside = !rows.isEmpty() && rows.stream().allMatch(t -> scope.canReassignIn(t.getCountry()));
        if (isManager || !inside) {
            // 404 thay vì 403 cho người ngoài nước: không xác nhận người đó tồn tại.
            if (!inside) throw new ResourceNotFoundException("Không tìm thấy nhân viên " + userId);
            throw new ForbiddenException("Chỉ HQ quản lý được tài khoản giám đốc");
        }
        return target;
    }

    private Set<String> salesCountries(Integer userId) {
        return territoryRepository.findByUserIdAndRole(userId.longValue(), SALES).stream()
                .map(StaffTerritory::getCountry).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Member member(User u, List<StaffTerritory> territories, List<CrmTerritoryRule> rules, Set<String> onlyCountries) {
        List<String> countries = territories.stream().map(StaffTerritory::getCountry).distinct().sorted().toList();
        boolean manager = territories.stream().anyMatch(StaffTerritory::isManager);
        List<Coverage> coverage = rules.stream()
                .filter(r -> onlyCountries == null || onlyCountries.contains(r.getCountry()))
                .map(r -> new Coverage(r.getId(), r.getCountry(), r.getSubdivisionCode(),
                        r.getSubdivisionCode() == null ? null : subdivisions.nameOf(r.getCountry(), r.getSubdivisionCode())))
                .toList();
        return new Member(u.getId(), u.getFullName(), u.getEmail(), u.getPhoneNumber(), u.isEnabled(), manager, countries,
                coverage, u.getCreatedAt());
    }

    private void notifyAdmins(User actor, User created, String country) {
        Set<Integer> admins = userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream()
                .filter(User::isEnabled).map(User::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        if (admins.isEmpty()) return;
        notificationService.notifyAll(admins, CrmNotificationService.TEAM_MEMBER_CREATED, null,
                Map.of("memberId", created.getId(), "memberName", created.getFullName(), "country", country,
                        "createdBy", actor.getId(), "createdByName", actor.getFullName() == null ? "" : actor.getFullName()),
                "team-created:" + created.getId());
    }

    private static String normalizeCountry(String country) {
        String cc = country == null ? null : country.trim().toUpperCase(Locale.ROOT);
        if (cc == null || !Set.of(Locale.getISOCountries()).contains(cc)) {
            throw new BusinessException("TEAM_COUNTRY_INVALID", "Nước phải là mã ISO-2, ví dụ VN");
        }
        return cc;
    }

    private static String required(String value, int max, String label) {
        if (value == null || value.isBlank()) throw new BusinessException("TEAM_FIELD_REQUIRED", label + " là bắt buộc");
        String v = value.trim();
        if (v.length() > max) throw new BusinessException("TEAM_FIELD_TOO_LONG", label + " tối đa " + max + " ký tự");
        return v;
    }

    private static Integer parseId(String key) {
        try {
            return key == null ? null : Integer.valueOf(key);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static RepBuilder rep(Map<Integer, RepBuilder> reps, Integer id, String name) {
        RepBuilder r = reps.computeIfAbsent(id, k -> new RepBuilder(k, null, true, false));
        if (r.name == null && name != null) r.name = name;
        return r;
    }

    private static final class RepBuilder {
        final Integer userId;
        String name;
        boolean active;
        final boolean manager;
        Leads leads = new Leads(0, 0, 0, 0, 0);
        Sla sla = new Sla(0, 0, 0, null);
        Activity activity = new Activity(0, 0, 0, 0, 0, 0, 0);
        Snapshot snapshot = new Snapshot(0, 0, 0, 0);
        final Map<String, MoneyBuilder> money = new LinkedHashMap<>();

        RepBuilder(Integer userId, String name, boolean active, boolean manager) {
            this.userId = userId;
            this.name = name;
            this.active = active;
            this.manager = manager;
        }

        MoneyBuilder money(String currency) {
            return money.computeIfAbsent(currency, MoneyBuilder::new);
        }

        RepOverview build() {
            return new RepOverview(userId, name, active, manager, leads, sla, activity, snapshot,
                    money.values().stream().map(MoneyBuilder::build).toList());
        }
    }

    private static final class MoneyBuilder {
        final String currency;
        long openDeals;
        BigDecimal openValue = BigDecimal.ZERO;
        long won;
        long lost;
        BigDecimal wonValue = BigDecimal.ZERO;
        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal estimated = BigDecimal.ZERO;
        BigDecimal awaiting = BigDecimal.ZERO;
        BigDecimal approved = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;

        MoneyBuilder(String currency) {
            this.currency = currency;
        }

        Money build() {
            return new Money(currency, openDeals, openValue, won, lost, wonValue, collected, estimated, awaiting, approved, paid);
        }
    }
}
