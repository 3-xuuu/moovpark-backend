package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CrmLeadAssignment;
import com.moovpark.moovparkbackend.models.CrmUserSettings;
import com.moovpark.moovparkbackend.models.StaffTerritory;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.CrmContactRepository;
import com.moovpark.moovparkbackend.repositories.CrmUserSettingsRepository;
import com.moovpark.moovparkbackend.repositories.StaffTerritoryRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.repositories.CrmLeadAssignmentRepository;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Màn "Điều phối lead" cho giám đốc nước và HQ: số liệu tổng, bảng theo từng sales, hàng chờ xử lý, và nhật ký chuyển.
 *
 * <p>WHY SQL gộp ở DB thay vì tải khách rồi đếm trong Java: bảng khách có thể lên hàng trăm nghìn dòng (xem CRM-04), một
 * lần mở màn không được kéo hết về bộ nhớ. Số liệu chỉ tính trong các nước người gọi quản lý (admin: mọi nước).</p>
 */
@Service
@RequiredArgsConstructor
public class CrmLeadBoardService {

    private static final int QUEUE_LIMIT = 50;

    public record Totals(long newLeads, long pending, LocalDateTime oldestPendingAt, long needsAction, long stale,
                         Double acceptRate, Double avgAcceptMinutes, long declined, long expired) {
    }

    public record RepRow(Integer userId, String name, long open, long pending, long accepted, long declined, long expired) {
    }

    /** {@code centerName}: tên trung tâm để giám đốc nhận ra lead trong hàng chờ (trước đây chỉ có #id). */
    public record QueueRow(Integer contactId, String country, String assignmentStatus, LocalDateTime since, String centerName) {
    }

    public record CountRow(String key, long count) {
    }

    public record Board(Totals totals, List<RepRow> reps, List<QueueRow> queue, List<CountRow> bySource,
                        List<CountRow> declineReasons) {
    }

    public record AssignmentRow(Long id, Integer contactId, Integer toUserId, Integer fromUserId, String via, String status,
                                String reasonCode, String reasonText, int attempt, LocalDateTime createdAt,
                                LocalDateTime expiresAt, LocalDateTime decidedAt) {
    }

    /** Một người có thể nhận lead, kèm thông tin giúp giám đốc chọn: số việc đang mở, vắng mặt, ngôn ngữ. */
    public record Candidate(Integer userId, String name, long open, boolean away, List<String> languages) {
    }

    private final JdbcTemplate jdbc;
    private final CrmLeadAssignmentRepository assignmentRepository;
    private final CrmUserNames userNames;
    private final CrmLeadConfig config;
    private final CrmContactRepository contactRepository;
    private final StaffTerritoryRepository territoryRepository;
    private final UserRepository userRepository;
    private final CrmUserSettingsRepository settingsRepository;

    @Transactional(readOnly = true)
    public Board board(CrmScope scope, String country, LocalDate from, LocalDate to) {
        // UAT 10.2.1: SYSTEM_SALES (REP) vẫn mở được màn lead; các màn quản trị khác giữ guard cũ.
        Set<String> countries = scope.level() == CrmScope.Level.REP ? null : managedCountries(scope, country);
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(29);
        Timestamp t0 = Timestamp.valueOf(start.atStartOfDay());
        Timestamp t1 = Timestamp.valueOf(end.plusDays(1).atStartOfDay());
        Timestamp staleCutoff = Timestamp.valueOf(LocalDateTime.now().minusDays(config.staleDays()));

        Clause cc = clause(countries);
        String open = "c.stage NOT IN ('WON', 'LOST') AND c.erased_at IS NULL";

        long newLeads = count("SELECT count(*) FROM crm_contacts c WHERE c.created_at >= ? AND c.created_at < ? AND c.erased_at IS NULL"
                + cc.sql, concat(List.of(t0, t1), cc.args));
        Map<String, Object> pendingRow = jdbc.queryForMap("SELECT count(*) AS n, min(a.created_at) AS oldest FROM crm_lead_assignments a "
                + "JOIN crm_contacts c ON c.id = a.contact_id WHERE a.status = 'PENDING'" + cc.sql, cc.args.toArray());
        long needsAction = count("SELECT count(*) FROM crm_contacts c WHERE (c.assignment_status = 'ESCALATED' OR c.owner_user_id IS NULL) AND "
                + open + cc.sql, cc.args);
        long stale = count("SELECT count(*) FROM crm_contacts c WHERE c.owner_user_id IS NOT NULL AND COALESCE(c.assignment_status, 'ACCEPTED') = 'ACCEPTED' AND "
                + open + " AND COALESCE(c.last_activity_at, c.owner_assigned_at, c.created_at) < ?" + cc.sql,
                concat(List.of(staleCutoff), cc.args));

        // Quyết định trong khoảng ngày. CLAIM (tự nhận) bỏ ra: không có "hạn nhận" nên làm méo tỷ lệ và thời gian nhận.
        Map<String, Long> decided = new LinkedHashMap<>();
        Double avgAccept = null;
        for (Map<String, Object> r : jdbc.queryForList("SELECT a.status, count(*) AS n, "
                + "avg(extract(epoch FROM (a.decided_at - a.created_at)) / 60.0) AS avg_min FROM crm_lead_assignments a "
                + "JOIN crm_contacts c ON c.id = a.contact_id WHERE a.decided_at >= ? AND a.decided_at < ? "
                + "AND a.via <> 'CLAIM' AND a.status IN ('ACCEPTED', 'DECLINED', 'EXPIRED')" + cc.sql + " GROUP BY a.status",
                concat(List.of(t0, t1), cc.args).toArray())) {
            decided.put((String) r.get("status"), ((Number) r.get("n")).longValue());
            if ("ACCEPTED".equals(r.get("status")) && r.get("avg_min") != null) {
                avgAccept = ((Number) r.get("avg_min")).doubleValue();
            }
        }
        long accepted = decided.getOrDefault("ACCEPTED", 0L);
        long declined = decided.getOrDefault("DECLINED", 0L);
        long expired = decided.getOrDefault("EXPIRED", 0L);
        Double rate = accepted + declined + expired == 0 ? null : (double) accepted / (accepted + declined + expired);

        Totals totals = new Totals(newLeads, ((Number) pendingRow.get("n")).longValue(),
                pendingRow.get("oldest") == null ? null : ((Timestamp) pendingRow.get("oldest")).toLocalDateTime(),
                needsAction, stale, rate, avgAccept, declined, expired);

        return new Board(totals, reps(cc, t0, t1, open), queue(cc, open), countRows("SELECT COALESCE(c.source, 'UNKNOWN') AS k, count(*) AS n FROM crm_contacts c "
                + "WHERE c.created_at >= ? AND c.created_at < ? AND c.erased_at IS NULL" + cc.sql + " GROUP BY 1 ORDER BY n DESC",
                concat(List.of(t0, t1), cc.args)),
                countRows("SELECT COALESCE(a.reason_code, 'UNKNOWN') AS k, count(*) AS n FROM crm_lead_assignments a "
                        + "JOIN crm_contacts c ON c.id = a.contact_id WHERE a.status = 'DECLINED' AND a.decided_at >= ? AND a.decided_at < ?"
                        + cc.sql + " GROUP BY 1 ORDER BY n DESC", concat(List.of(t0, t1), cc.args)));
    }

    /**
     * Nhật ký gán/chuyển. Giám đốc và HQ thấy mọi lần gán của khách trong nước mình quản; sales thường chỉ thấy lần gán có
     * mình là người nhận hoặc người giao.
     */
    @Transactional(readOnly = true)
    public Page<AssignmentRow> assignments(Integer userId, CrmScope scope, Integer contactId, String country, LocalDate from,
                                           LocalDate to, int page, int size) {
        Specification<CrmLeadAssignment> spec = (root, q, cb) -> cb.conjunction();
        if (contactId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("contactId"), contactId));
        }
        if (from != null) {
            Timestamp t0 = Timestamp.valueOf(from.atStartOfDay());
            spec = spec.and((root, q, cb) -> cb.greaterThanOrEqualTo(root.<java.time.LocalDateTime>get("createdAt"), t0.toLocalDateTime()));
        }
        if (to != null) {
            // Ngày kết thúc tính trọn ngày: nhỏ hơn 00:00 của ngày kế tiếp.
            LocalDateTime t1 = to.plusDays(1).atStartOfDay();
            spec = spec.and((root, q, cb) -> cb.lessThan(root.<java.time.LocalDateTime>get("createdAt"), t1));
        }
        boolean manages = scope.admin() || scope.manager();
        if (manages) {
            Set<String> countries = managedCountries(scope, country);
            if (countries != null) {
                spec = spec.and((root, q, cb) -> {
                    Subquery<Integer> sub = q.subquery(Integer.class);
                    var c = sub.from(com.moovpark.moovparkbackend.models.CrmContact.class);
                    sub.select(c.get("id")).where(c.get("country").in(countries));
                    return root.get("contactId").in(sub);
                });
            }
        } else {
            spec = spec.and((root, q, cb) -> cb.or(cb.equal(root.get("toUserId"), userId), cb.equal(root.get("fromUserId"), userId)));
        }
        var result = assignmentRepository.findAll(spec, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"),
                        org.springframework.data.domain.Sort.Order.desc("id"))));
        return result.map(a -> new AssignmentRow(a.getId(), a.getContactId(), a.getToUserId(), a.getFromUserId(), a.getVia(),
                a.getStatus(), a.getReasonCode(), a.getReasonText(), a.getAttempt(), a.getCreatedAt(), a.getExpiresAt(),
                a.getDecidedAt()));
    }

    /**
     * Sales có thể nhận lead này: có vùng SYSTEM_SALES ở nước của khách, tài khoản đang hoạt động, bớt người đang giữ lead.
     * Chỉ người phụ trách (đã nhận) hoặc giám đốc nước của khách xem được, giống điều kiện chuyển lead.
     */
    @Transactional(readOnly = true)
    public List<Candidate> candidates(Integer contactId, User actor, CrmScope scope) {
        var contact = contactRepository.findById(contactId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy khách " + contactId));
        // TC-J-037: an erased contact has no assignable owner/country. Returning an empty
        // list is correct; continuing used to surface a 500 from downstream lookups.
        if (contact.getErasedAt() != null || contact.getCountry() == null || contact.getCountry().isBlank()) {
            return List.of();
        }
        boolean isOwner = actor.getId().equals(contact.getOwnerUserId());
        if (!isOwner && !scope.canReassignIn(contact.getCountry())) {
            throw new ForbiddenException("Chỉ người phụ trách hoặc giám đốc nước mới xem được danh sách người nhận");
        }
        Set<Integer> ids = new TreeSet<>();
        for (StaffTerritory t : territoryRepository.findByCountryAndRole(contact.getCountry(), UserRole.SYSTEM_SALES.name())) {
            if (t.getUserId() != null) ids.add(Math.toIntExact(t.getUserId()));
        }
        if (contact.getOwnerUserId() != null) {
            ids.remove(contact.getOwnerUserId());
        }
        if (ids.isEmpty()) return List.of();
        List<User> users = userRepository.findAllById(ids).stream().filter(CrmAccess::canOwn).toList();
        Map<Integer, CrmUserSettings> settings = new LinkedHashMap<>();
        settingsRepository.findAllById(ids).forEach(st -> settings.put(st.getUserId(), st));
        Map<Integer, Long> load = new LinkedHashMap<>();
        contactRepository.openLoadByOwner(ids).forEach(l -> load.put(l.getOwnerUserId(), l.getOpen()));
        Map<Integer, String> names = userNames.namesOf(users.stream().map(User::getId).toList());
        LocalDateTime now = LocalDateTime.now();
        return users.stream().map(u -> {
            CrmUserSettings st = settings.get(u.getId());
            return new Candidate(u.getId(), names.getOrDefault(u.getId(), "#" + u.getId()), load.getOrDefault(u.getId(), 0L),
                    st != null && st.awayAt(now), st == null ? List.of() : st.languageList());
        }).sorted((a, b) -> Long.compare(a.open(), b.open())).toList();
    }

    // ------------------------------------------------------------------ nội bộ

    private List<RepRow> reps(Clause cc, Timestamp t0, Timestamp t1, String open) {
        Map<Integer, long[]> rows = new LinkedHashMap<>(); // open, pending, accepted, declined, expired
        for (Map<String, Object> r : jdbc.queryForList("SELECT c.owner_user_id AS u, count(*) AS n FROM crm_contacts c WHERE c.owner_user_id IS NOT NULL AND "
                + open + cc.sql + " GROUP BY 1", cc.args.toArray())) {
            rows.computeIfAbsent(((Number) r.get("u")).intValue(), k -> new long[5])[0] = ((Number) r.get("n")).longValue();
        }
        for (Map<String, Object> r : jdbc.queryForList("SELECT a.to_user_id AS u, a.status AS s, count(*) AS n FROM crm_lead_assignments a "
                + "JOIN crm_contacts c ON c.id = a.contact_id WHERE a.via <> 'CLAIM' AND (a.status = 'PENDING' OR (a.decided_at >= ? AND a.decided_at < ?))"
                + cc.sql + " GROUP BY 1, 2", concat(List.of(t0, t1), cc.args).toArray())) {
            long[] v = rows.computeIfAbsent(((Number) r.get("u")).intValue(), k -> new long[5]);
            int idx = switch ((String) r.get("s")) {
                case "PENDING" -> 1;
                case "ACCEPTED" -> 2;
                case "DECLINED" -> 3;
                case "EXPIRED" -> 4;
                default -> -1;
            };
            if (idx > 0) v[idx] = ((Number) r.get("n")).longValue();
        }
        Map<Integer, String> names = userNames.namesOf(new TreeSet<>(rows.keySet()));
        List<RepRow> out = new ArrayList<>();
        rows.forEach((u, v) -> out.add(new RepRow(u, names.getOrDefault(u, "#" + u), v[0], v[1], v[2], v[3], v[4])));
        out.sort((a, b) -> Long.compare(b.open(), a.open()));
        return out;
    }

    private List<QueueRow> queue(Clause cc, String open) {
        List<Object> args = new ArrayList<>(cc.args);
        args.add(QUEUE_LIMIT);
        return jdbc.query("SELECT c.id, c.country, c.assignment_status, c.center_name, COALESCE(c.owner_assigned_at, c.created_at) AS since FROM crm_contacts c "
                        + "WHERE (c.assignment_status = 'ESCALATED' OR c.owner_user_id IS NULL) AND " + open + cc.sql
                        + " ORDER BY since, c.id LIMIT ?",
                (rs, i) -> new QueueRow(rs.getInt("id"), rs.getString("country"), rs.getString("assignment_status"),
                        rs.getTimestamp("since").toLocalDateTime(), rs.getString("center_name")), args.toArray());
    }

    private List<CountRow> countRows(String sql, List<Object> args) {
        return jdbc.query(sql, (rs, i) -> new CountRow(rs.getString("k"), rs.getLong("n")), args.toArray());
    }

    private long count(String sql, List<Object> args) {
        Long n = jdbc.queryForObject(sql, Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    /**
     * Nước được phép xem: admin (mọi nước, hoặc đúng nước chọn), giám đốc (nước mình quản, thu hẹp theo nước chọn).
     * null = mọi nước (chỉ admin không chọn nước). Sales thường không vào đây.
     */
    static Set<String> managedCountries(CrmScope scope, String country) {
        if (!scope.admin() && !scope.manager()) {
            throw new ForbiddenException("Chỉ giám đốc nước hoặc HQ xem được màn điều phối lead");
        }
        String wanted = country == null || country.isBlank() ? null : country.trim().toUpperCase();
        if (scope.admin()) {
            return wanted == null ? null : Set.of(wanted);
        }
        if (wanted != null) {
            if (!scope.managerCountries().contains(wanted)) {
                throw new ForbiddenException("Bạn không quản lý nước " + wanted);
            }
            return Set.of(wanted);
        }
        return scope.managerCountries();
    }

    private record Clause(String sql, List<Object> args) {
    }

    private static Clause clause(Set<String> countries) {
        if (countries == null) return new Clause("", List.of());
        if (countries.isEmpty()) return new Clause(" AND FALSE", List.of());
        List<String> sorted = countries.stream().sorted().toList();
        return new Clause(" AND c.country IN (" + String.join(",", java.util.Collections.nCopies(sorted.size(), "?")) + ")",
                new ArrayList<>(sorted));
    }

    private static List<Object> concat(List<?> a, List<Object> b) {
        List<Object> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }
}
