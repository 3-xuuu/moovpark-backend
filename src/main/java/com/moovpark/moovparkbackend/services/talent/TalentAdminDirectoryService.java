package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Danh sách chi tiết Talent cho SYSTEM_ADMIN: tài khoản Lite, gia sư, lớp phụ huynh và sổ Credits.
 *
 * <p>Chỉ đọc, SQL thuần như {@link TalentAdminOverviewService} để đếm gộp một lượt, không tải entity.
 * Cố ý KHÔNG trả dữ liệu liên hệ (email, SĐT của gia sư, trung tâm, phụ huynh): các cột đó mã hoá at rest và kế hoạch
 * Talent giữ liên hệ kín tới khi có đồng ý. Admin cần liên hệ thì dùng màn xác minh / duyệt có sẵn.
 * Cột sắp xếp và điều kiện lọc đều lấy từ danh sách cố định trong code, giá trị người dùng chỉ vào qua tham số có tên.
 */
@Service
@RequiredArgsConstructor
public class TalentAdminDirectoryService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 50;
    private static final Set<String> LITE_STATES = Set.of("ACTIVE", "SUSPENDED");
    private static final Set<String> ORG_TYPES = Set.of("CENTER", "SCHOOL", "TRAINING_SYSTEM", "TUTOR_CENTER");
    private static final Set<String> YES_NO = Set.of("YES", "NO");
    private static final Set<String> ENTRY_TYPES = Set.of("TOPUP", "FEE", "FEE_REVERSAL", "EXTRA_POST", "BOOST", "UNLOCK_CONTACT", "EXPIRY");
    private static final Set<String> CURRENCIES = Set.of("VND", "USD");

    private final EntityManager em;

    public record PageOf<T>(List<T> items, long total, int page, int size) {}

    public record LiteRow(int id, String name, String orgType, String status, LocalDateTime verifiedAt, LocalDateTime upgradedAt,
                          LocalDateTime createdAt, long postsTotal, long postsLive, long postsPending, String currency, Long balance) {}

    public record PostRef(int id, String title, String status, LocalDateTime createdAt) {}

    public record LedgerRef(int id, String entryType, long amount, long balanceAfter, LocalDateTime createdAt) {}

    public record LiteDetail(LiteRow row, long openReports, List<PostRef> recentPosts, List<LedgerRef> recentLedger) {}

    public record TutorRow(int id, String fullName, String headline, String country, String province, Integer yearsExp,
                           boolean publicProfile, boolean openToWork, LocalDateTime identityVerifiedAt, long certificates,
                           long certificatesVerified, long centers, LocalDateTime reportHiddenAt, LocalDateTime createdAt) {}

    public record CertRef(int id, String name, LocalDateTime verifiedAt) {}

    public record CenterRef(int partnerId, String name, String status, LocalDateTime consentedAt) {}

    public record TutorDetail(TutorRow row, String subjects, String gradeLevels, long openReports, List<CertRef> certs, List<CenterRef> centers) {}

    public record ClassRow(int id, String slug, String subject, String gradeLevels, boolean online, String province, String district,
                           int feeAmount, String feeUnit, String feeCurrency, String status, long takes, String riskFlags,
                           String rejectionReason, LocalDateTime createdAt, LocalDateTime publishedAt, LocalDateTime expiresAt) {}

    public record TakeRef(String takerType, int takerRef, String takerName, String status, LocalDateTime createdAt) {}

    public record ClassDetail(ClassRow row, String note, long openReports, List<TakeRef> takes) {}

    public record LedgerRow(int id, LocalDateTime createdAt, int partnerId, String partnerName, String currency, String entryType,
                            long amount, long balanceAfter) {}

    // ───────────────────────────── Lite ─────────────────────────────

    private static final String LITE_SELECT = "SELECT p.id, p.name, p.org_type, p.status, p.verified_at, p.talent_upgraded_at, p.created_at, "
            + "(SELECT COUNT(*) FROM job_posts j WHERE j.partner_id = p.id), "
            + "(SELECT COUNT(*) FROM job_posts j WHERE j.partner_id = p.id AND j.status = 'PUBLISHED'), "
            + "(SELECT COUNT(*) FROM job_posts j WHERE j.partner_id = p.id AND j.status = 'PENDING_REVIEW'), "
            + "w.currency_code, w.balance "
            + "FROM partners p LEFT JOIN talent_wallets w ON w.root_partner_id = p.id ";

    @Transactional(readOnly = true)
    public PageOf<LiteRow> lites(String q, String state, String orgType, Integer page, Integer size) {
        Where w = new Where("p.tenant_kind = 'TALENT_LITE'");
        w.like("p.name", q);
        w.oneOf("state", state, LITE_STATES, s -> s.equals("SUSPENDED") ? "p.status = 'SUSPENDED'" : "p.status <> 'SUSPENDED'");
        w.oneOf("orgType", orgType, ORG_TYPES, s -> "p.org_type = :orgType");
        return page("FROM partners p " + w.sql(), w, LITE_SELECT + w.sql() + " ORDER BY p.created_at DESC, p.id DESC", page, size, TalentAdminDirectoryService::liteRow);
    }

    @Transactional(readOnly = true)
    public LiteDetail lite(int id) {
        Query rowQ = em.createNativeQuery(LITE_SELECT + "WHERE p.tenant_kind = 'TALENT_LITE' AND p.id = :id").setParameter("id", id);
        List<?> rows = rowQ.getResultList();
        if (rows.isEmpty()) throw new ResourceNotFoundException("Talent Lite account not found.");
        long reports = count("SELECT COUNT(*) FROM talent_reports r JOIN job_posts j ON r.target_type = 'JOB_POST' AND r.target_id = j.id "
                + "WHERE j.partner_id = :id AND r.resolved_at IS NULL", Map.of("id", id));
        List<PostRef> posts = new ArrayList<>();
        for (Object[] r : rows("SELECT id, title, status, created_at FROM job_posts WHERE partner_id = :id ORDER BY created_at DESC LIMIT 8", Map.of("id", id))) {
            posts.add(new PostRef(i(r[0]), (String) r[1], (String) r[2], ts(r[3])));
        }
        List<LedgerRef> ledger = new ArrayList<>();
        for (Object[] r : rows("SELECT l.id, l.entry_type, l.amount, l.balance_after, l.created_at FROM talent_wallet_ledger l "
                + "JOIN talent_wallets w ON w.id = l.wallet_id WHERE w.root_partner_id = :id ORDER BY l.created_at DESC, l.id DESC LIMIT 10", Map.of("id", id))) {
            ledger.add(new LedgerRef(i(r[0]), (String) r[1], l(r[2]), l(r[3]), ts(r[4])));
        }
        return new LiteDetail(liteRow((Object[]) rows.get(0)), reports, posts, ledger);
    }

    private static LiteRow liteRow(Object[] r) {
        return new LiteRow(i(r[0]), (String) r[1], (String) r[2], (String) r[3], ts(r[4]), ts(r[5]), ts(r[6]),
                l(r[7]), l(r[8]), l(r[9]), (String) r[10], r[11] == null ? null : l(r[11]));
    }

    // ───────────────────────────── Gia sư ─────────────────────────────

    private static final String TUTOR_SELECT = "SELECT t.id, t.full_name, t.headline, t.country, t.province, t.years_exp, t.public_profile, t.open_to_work, "
            + "t.identity_verified_at, "
            + "(SELECT COUNT(*) FROM talent_certificates c WHERE c.talent_profile_id = t.id), "
            + "(SELECT COUNT(*) FROM talent_certificates c WHERE c.talent_profile_id = t.id AND c.verified_at IS NOT NULL), "
            + "(SELECT COUNT(*) FROM talent_roster r WHERE r.talent_profile_id = t.id AND r.status = 'CONSENTED'), "
            + "t.report_hidden_at, t.created_at FROM talent_profiles t ";

    @Transactional(readOnly = true)
    public PageOf<TutorRow> tutors(String q, String identity, String publicProfile, Integer page, Integer size) {
        Where w = new Where("1 = 1");
        w.like("t.full_name", q);
        w.oneOf("identity", identity, YES_NO, s -> s.equals("YES") ? "t.identity_verified_at IS NOT NULL" : "t.identity_verified_at IS NULL");
        w.oneOf("publicProfile", publicProfile, YES_NO, s -> s.equals("YES") ? "t.public_profile = TRUE" : "t.public_profile = FALSE");
        return page("FROM talent_profiles t " + w.sql(), w, TUTOR_SELECT + w.sql() + " ORDER BY t.created_at DESC, t.id DESC", page, size, TalentAdminDirectoryService::tutorRow);
    }

    @Transactional(readOnly = true)
    public TutorDetail tutor(int id) {
        List<?> rows = em.createNativeQuery(TUTOR_SELECT + "WHERE t.id = :id").setParameter("id", id).getResultList();
        if (rows.isEmpty()) throw new ResourceNotFoundException("Talent tutor profile not found.");
        Object[] extra = (Object[]) em.createNativeQuery("SELECT subjects, grade_levels FROM talent_profiles WHERE id = :id")
                .setParameter("id", id).getSingleResult();
        long reports = count("SELECT COUNT(*) FROM talent_reports WHERE target_type = 'TUTOR' AND target_id = :id AND resolved_at IS NULL", Map.of("id", id));
        List<CertRef> certs = new ArrayList<>();
        for (Object[] r : rows("SELECT id, name, verified_at FROM talent_certificates WHERE talent_profile_id = :id ORDER BY created_at DESC", Map.of("id", id))) {
            certs.add(new CertRef(i(r[0]), (String) r[1], ts(r[2])));
        }
        List<CenterRef> centers = new ArrayList<>();
        for (Object[] r : rows("SELECT p.id, p.name, r.status, r.consented_at FROM talent_roster r JOIN partners p ON p.id = r.partner_id "
                + "WHERE r.talent_profile_id = :id ORDER BY r.created_at DESC LIMIT 20", Map.of("id", id))) {
            centers.add(new CenterRef(i(r[0]), (String) r[1], (String) r[2], ts(r[3])));
        }
        return new TutorDetail(tutorRow((Object[]) rows.get(0)), (String) extra[0], (String) extra[1], reports, certs, centers);
    }

    private static TutorRow tutorRow(Object[] r) {
        return new TutorRow(i(r[0]), (String) r[1], (String) r[2], (String) r[3], (String) r[4], r[5] == null ? null : i(r[5]),
                (Boolean) r[6], (Boolean) r[7], ts(r[8]), l(r[9]), l(r[10]), l(r[11]), ts(r[12]), ts(r[13]));
    }

    // ───────────────────────────── Lớp phụ huynh ─────────────────────────────

    private static final String CLASS_SELECT = "SELECT c.id, c.slug, c.subject, c.grade_levels, c.online, c.province, c.district, c.fee_amount, "
            + "c.fee_unit, c.fee_currency, c.status, (SELECT COUNT(*) FROM talent_class_takes k WHERE k.class_id = c.id), c.risk_flags, "
            + "c.rejection_reason, c.created_at, c.published_at, c.expires_at FROM talent_classes c ";

    @Transactional(readOnly = true)
    public PageOf<ClassRow> classes(String q, String status, Integer page, Integer size) {
        Where w = new Where("1 = 1");
        w.like("c.subject", q);
        if (status != null && !status.isBlank()) {
            w.clauses.add("c.status = :status");
            w.params.put("status", status.trim().toUpperCase());
        }
        return page("FROM talent_classes c " + w.sql(), w, CLASS_SELECT + w.sql() + " ORDER BY c.created_at DESC, c.id DESC", page, size, TalentAdminDirectoryService::classRow);
    }

    @Transactional(readOnly = true)
    public ClassDetail talentClass(int id) {
        List<?> rows = em.createNativeQuery(CLASS_SELECT + "WHERE c.id = :id").setParameter("id", id).getResultList();
        if (rows.isEmpty()) throw new ResourceNotFoundException("Talent class not found.");
        String note = (String) em.createNativeQuery("SELECT note FROM talent_classes WHERE id = :id").setParameter("id", id).getSingleResult();
        long reports = count("SELECT COUNT(*) FROM talent_reports WHERE target_type = 'CLASS' AND target_id = :id AND resolved_at IS NULL", Map.of("id", id));
        List<TakeRef> takes = new ArrayList<>();
        for (Object[] r : rows("SELECT k.taker_type, k.taker_ref, COALESCE(p.name, t.full_name), k.status, k.created_at FROM talent_class_takes k "
                + "LEFT JOIN partners p ON k.taker_type = 'EMPLOYER' AND p.id = k.taker_ref "
                + "LEFT JOIN talent_profiles t ON k.taker_type = 'TUTOR' AND t.id = k.taker_ref "
                + "WHERE k.class_id = :id ORDER BY k.created_at", Map.of("id", id))) {
            takes.add(new TakeRef((String) r[0], i(r[1]), (String) r[2], (String) r[3], ts(r[4])));
        }
        return new ClassDetail(classRow((Object[]) rows.get(0)), note, reports, takes);
    }

    private static ClassRow classRow(Object[] r) {
        return new ClassRow(i(r[0]), (String) r[1], (String) r[2], (String) r[3], (Boolean) r[4], (String) r[5], (String) r[6], i(r[7]),
                (String) r[8], (String) r[9], (String) r[10], l(r[11]), (String) r[12], (String) r[13], ts(r[14]), ts(r[15]), ts(r[16]));
    }

    // ───────────────────────────── Sổ Credits ─────────────────────────────

    @Transactional(readOnly = true)
    public PageOf<LedgerRow> ledger(String q, String entryType, String currency, Integer page, Integer size) {
        Where w = new Where("1 = 1");
        w.like("p.name", q);
        w.oneOf("entryType", entryType, ENTRY_TYPES, s -> "l.entry_type = :entryType");
        w.oneOf("currency", currency, CURRENCIES, s -> "w.currency_code = :currency");
        String from = "FROM talent_wallet_ledger l JOIN talent_wallets w ON w.id = l.wallet_id JOIN partners p ON p.id = w.root_partner_id ";
        return page(from + w.sql(), w, "SELECT l.id, l.created_at, p.id, p.name, w.currency_code, l.entry_type, l.amount, l.balance_after "
                + from + w.sql() + " ORDER BY l.created_at DESC, l.id DESC",
                page, size, r -> new LedgerRow(i(r[0]), ts(r[1]), i(r[2]), (String) r[3], (String) r[4], (String) r[5], l(r[6]), l(r[7])));
    }

    // ───────────────────────────── Dùng chung ─────────────────────────────

    /** Điều kiện lọc: vế SQL chỉ lấy từ chuỗi cố định trong code, giá trị người dùng chỉ đi qua tham số có tên. */
    private static final class Where {
        final List<String> clauses = new ArrayList<>();
        final Map<String, Object> params = new LinkedHashMap<>();

        Where(String base) {
            clauses.add(base);
        }

        void like(String column, String q) {
            if (q == null || q.isBlank()) return;
            // Thoát % _ \ để ô tìm kiếm không thành mẫu khớp tuỳ ý.
            String esc = q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            clauses.add("LOWER(" + column + ") LIKE :q ESCAPE '\\'");
            params.put("q", "%" + esc.toLowerCase() + "%");
        }

        void oneOf(String name, String value, Set<String> allowed, java.util.function.Function<String, String> clause) {
            if (value == null || value.isBlank()) return;
            String v = value.trim().toUpperCase();
            if (!allowed.contains(v)) throw new BusinessException("Invalid filter value for " + name + ".");
            clauses.add(clause.apply(v));
            params.put(name, v);
        }

        String sql() {
            return "WHERE " + String.join(" AND ", clauses) + " ";
        }
    }

    private <T> PageOf<T> page(String countFrom, Where w, String selectSql, Integer page, Integer size, java.util.function.Function<Object[], T> map) {
        int s = size == null ? DEFAULT_SIZE : Math.max(5, Math.min(MAX_SIZE, size));
        int p = page == null ? 0 : Math.max(0, page);
        long total = count("SELECT COUNT(*) " + countFrom, w.params);
        Query q = em.createNativeQuery(selectSql + " LIMIT :limit OFFSET :offset");
        w.params.forEach((k, v) -> {
            // Chỉ gắn tham số mà câu truy vấn thực sự dùng (Hibernate báo lỗi với tham số thừa).
            if (selectSql.contains(":" + k)) q.setParameter(k, v);
        });
        q.setParameter("limit", s).setParameter("offset", p * s);
        List<T> items = new ArrayList<>();
        for (Object r : q.getResultList()) items.add(map.apply((Object[]) r));
        return new PageOf<>(items, total, p, s);
    }

    private long count(String sql, Map<String, Object> params) {
        Query q = em.createNativeQuery(sql);
        params.forEach((k, v) -> {
            if (sql.contains(":" + k)) q.setParameter(k, v);
        });
        return ((Number) q.getSingleResult()).longValue();
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> rows(String sql, Map<String, Object> params) {
        Query q = em.createNativeQuery(sql);
        params.forEach(q::setParameter);
        return q.getResultList();
    }

    private static int i(Object o) {
        return ((Number) o).intValue();
    }

    private static long l(Object o) {
        return ((Number) o).longValue();
    }

    private static LocalDateTime ts(Object o) {
        if (o == null) return null;
        if (o instanceof java.sql.Timestamp t) return t.toLocalDateTime();
        if (o instanceof LocalDateTime t) return t;
        if (o instanceof java.time.Instant t) return LocalDateTime.ofInstant(t, java.time.ZoneId.systemDefault());
        return LocalDateTime.parse(o.toString().replace(' ', 'T'));
    }
}
