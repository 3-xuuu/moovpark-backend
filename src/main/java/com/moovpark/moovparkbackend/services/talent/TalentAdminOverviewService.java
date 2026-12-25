package com.moovpark.moovparkbackend.services.talent;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.moovpark.moovparkbackend.services.talentwallet.CreditConversion;

/**
 * Tổng quan Talent cho SYSTEM_ADMIN: bao nhiêu tài khoản Lite, gia sư, lớp phụ huynh đăng, tin tuyển dụng, doanh thu Credits.
 *
 * <p>Chỉ đọc, đếm thẳng bằng SQL gộp (không tải entity). Tiền không cộng lẫn giữa các loại tiền: mỗi loại tiền một dòng,
 * số tiền theo đơn vị nhỏ nhất (đồng / cent) kèm {@code minorPerCredit} để web đổi ra Credits. Số trong kỳ tính theo
 * {@code days} ngày gần nhất; số "tất cả" tính từ đầu.
 */
@Service
@RequiredArgsConstructor
public class TalentAdminOverviewService {

    private static final int MIN_DAYS = 7;
    private static final int MAX_DAYS = 90;

    private final EntityManager em;

    /** Tài khoản Lite. {@code active}: không bị khoá và có đăng tin trong kỳ. */
    public record LiteStats(long total, long active, long suspended, long verified, long upgraded, long newInPeriod,
                            Map<String, Long> byOrgType) {}

    /** Hồ sơ gia sư. {@code represented}: có ít nhất một trung tâm đang đăng hộ (đã đồng ý). */
    public record TutorStats(long total, long publicProfiles, long identityVerified, long withVerifiedCertificate,
                             long represented, long newInPeriod) {}

    /** Lớp phụ huynh đăng công khai, đếm theo trạng thái. */
    public record ClassStats(long total, long newInPeriod, Map<String, Long> byStatus) {}

    /** Yêu cầu phụ huynh gửi cho một trung tâm nhờ đăng tin hộ. */
    public record ParentRequestStats(long total, long pending, long newInPeriod) {}

    public record JobPostStats(long total, long newInPeriod, Map<String, Long> byStatus) {}

    /** Việc đang chờ admin xử lý. */
    public record Queue(long pendingJobPosts, long pendingClasses, long openReports, long certificatesToVerify) {}

    /** Dòng tiền trong một khoảng, theo đơn vị nhỏ nhất của loại tiền. */
    public record Flow(long topUps, long extraPost, long boost, long unlockContact, long fees, long expired) {}

    public record CurrencyRevenue(String currency, long minorPerCredit, Flow period, Flow allTime, long balance, long wallets) {}

    /** Số mới theo ngày. */
    public record DayPoint(LocalDate date, long lite, long tutors, long jobPosts, long classes) {}

    public record Overview(LocalDateTime generatedAt, int days, Queue queue, LiteStats lite, TutorStats tutors,
                           ClassStats classes, ParentRequestStats parentRequests, JobPostStats jobPosts,
                           List<CurrencyRevenue> credits, List<DayPoint> daily) {}

    @Transactional(readOnly = true)
    public Overview overview(Integer days) {
        int d = days == null ? 30 : days;
        if (d < MIN_DAYS || d > MAX_DAYS) {
            throw new BusinessException("The period must be between " + MIN_DAYS + " and " + MAX_DAYS + " days.");
        }
        LocalDateTime since = LocalDate.now().minusDays(d - 1L).atStartOfDay();

        return new Overview(LocalDateTime.now(), d, queue(), lite(since), tutors(since), classes(since),
                parentRequests(since), jobPosts(since), credits(since), daily(since, d));
    }

    private Queue queue() {
        return new Queue(
                count("SELECT COUNT(*) FROM job_posts WHERE status = 'PENDING_REVIEW'"),
                count("SELECT COUNT(*) FROM talent_classes WHERE status = 'PENDING_REVIEW'"),
                count("SELECT COUNT(*) FROM talent_reports WHERE resolved_at IS NULL"),
                count("SELECT COUNT(*) FROM talent_certificates WHERE verified_at IS NULL"));
    }

    private LiteStats lite(LocalDateTime since) {
        String lite = "FROM partners WHERE tenant_kind = 'TALENT_LITE'";
        // Đang hoạt động = không bị khoá + có tin được tạo trong kỳ (chưa có mốc đăng nhập của tổ chức Lite để dùng).
        long active = count("SELECT COUNT(*) FROM partners p WHERE p.tenant_kind = 'TALENT_LITE' AND p.status <> 'SUSPENDED' "
                + "AND EXISTS (SELECT 1 FROM job_posts j WHERE j.partner_id = p.id AND j.created_at >= :since)", since);
        Map<String, Long> byType = new LinkedHashMap<>();
        for (Object[] r : rows("SELECT COALESCE(org_type, 'UNKNOWN'), COUNT(*) " + lite + " GROUP BY org_type ORDER BY COUNT(*) DESC")) {
            byType.put((String) r[0], ((Number) r[1]).longValue());
        }
        return new LiteStats(
                count("SELECT COUNT(*) " + lite),
                active,
                count("SELECT COUNT(*) " + lite + " AND status = 'SUSPENDED'"),
                count("SELECT COUNT(*) " + lite + " AND verified_at IS NOT NULL"),
                // Lite đã nâng cấp lên MoovOS: tenant_kind vẫn TALENT_LITE cho tới khi chuyển, nên đếm theo mốc nâng cấp.
                count("SELECT COUNT(*) FROM partners WHERE talent_upgraded_at IS NOT NULL"),
                count("SELECT COUNT(*) " + lite + " AND created_at >= :since", since),
                byType);
    }

    private TutorStats tutors(LocalDateTime since) {
        return new TutorStats(
                count("SELECT COUNT(*) FROM talent_profiles"),
                count("SELECT COUNT(*) FROM talent_profiles WHERE public_profile = TRUE AND open_to_work = TRUE"),
                count("SELECT COUNT(*) FROM talent_profiles WHERE identity_verified_at IS NOT NULL"),
                count("SELECT COUNT(DISTINCT talent_profile_id) FROM talent_certificates WHERE verified_at IS NOT NULL"),
                count("SELECT COUNT(DISTINCT talent_profile_id) FROM talent_roster WHERE status = 'CONSENTED'"),
                count("SELECT COUNT(*) FROM talent_profiles WHERE created_at >= :since", since));
    }

    private ClassStats classes(LocalDateTime since) {
        Map<String, Long> byStatus = statusCounts("talent_classes");
        return new ClassStats(byStatus.values().stream().mapToLong(Long::longValue).sum(),
                count("SELECT COUNT(*) FROM talent_classes WHERE created_at >= :since", since), byStatus);
    }

    private ParentRequestStats parentRequests(LocalDateTime since) {
        return new ParentRequestStats(
                count("SELECT COUNT(*) FROM talent_parent_requests"),
                count("SELECT COUNT(*) FROM talent_parent_requests WHERE status = 'PENDING'"),
                count("SELECT COUNT(*) FROM talent_parent_requests WHERE created_at >= :since", since));
    }

    private JobPostStats jobPosts(LocalDateTime since) {
        Map<String, Long> byStatus = statusCounts("job_posts");
        return new JobPostStats(byStatus.values().stream().mapToLong(Long::longValue).sum(),
                count("SELECT COUNT(*) FROM job_posts WHERE created_at >= :since", since), byStatus);
    }

    private Map<String, Long> statusCounts(String table) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (Object[] r : rows("SELECT status, COUNT(*) FROM " + table + " GROUP BY status")) {
            out.put(String.valueOf(r[0]), ((Number) r[1]).longValue());
        }
        return out;
    }

    /** Doanh thu Credits: nạp, tiêu theo hành động, phí buổi dạy MoovOS và Credits hết hạn, tách theo loại tiền. */
    private List<CurrencyRevenue> credits(LocalDateTime since) {
        Map<String, long[]> period = flows(since);
        Map<String, long[]> all = flows(null);
        Map<String, long[]> wallets = new TreeMap<>();
        for (Object[] r : rows("SELECT currency_code, COALESCE(SUM(balance), 0), COUNT(*) FROM talent_wallets GROUP BY currency_code")) {
            wallets.put((String) r[0], new long[]{((Number) r[1]).longValue(), ((Number) r[2]).longValue()});
        }
        List<String> currencies = new ArrayList<>(wallets.keySet());
        for (String c : all.keySet()) {
            if (!currencies.contains(c)) currencies.add(c);
        }
        List<CurrencyRevenue> out = new ArrayList<>();
        for (String c : currencies) {
            long[] w = wallets.getOrDefault(c, new long[2]);
            out.add(new CurrencyRevenue(c, CreditConversion.minorPerCredit(c),
                    toFlow(period.get(c)), toFlow(all.get(c)), w[0], w[1]));
        }
        return out;
    }

    /** [nạp, tin thêm, đẩy tin, mở liên hệ, phí ròng, hết hạn] theo loại tiền. Số chi là số dương. */
    private Map<String, long[]> flows(LocalDateTime since) {
        String sql = "SELECT w.currency_code, l.entry_type, COALESCE(SUM(l.amount), 0) FROM talent_wallet_ledger l "
                + "JOIN talent_wallets w ON w.id = l.wallet_id "
                + (since == null ? "" : "WHERE l.created_at >= :since ")
                + "GROUP BY w.currency_code, l.entry_type";
        Map<String, long[]> out = new TreeMap<>();
        for (Object[] r : since == null ? rows(sql) : rows(sql, since)) {
            long[] f = out.computeIfAbsent((String) r[0], k -> new long[6]);
            long amount = ((Number) r[2]).longValue();
            switch ((String) r[1]) {
                case "TOPUP" -> f[0] += amount;
                case "EXTRA_POST" -> f[1] += -amount;
                case "BOOST" -> f[2] += -amount;
                case "UNLOCK_CONTACT" -> f[3] += -amount;
                case "FEE" -> f[4] += -amount;
                case "FEE_REVERSAL" -> f[4] += -amount; // hoàn phí là số dương trong sổ, trừ vào phí ròng
                case "EXPIRY" -> f[5] += -amount;
                default -> { /* loại dòng khác không tính vào doanh thu */ }
            }
        }
        return out;
    }

    private static Flow toFlow(long[] f) {
        long[] v = f == null ? new long[6] : f;
        return new Flow(v[0], v[1], v[2], v[3], v[4], v[5]);
    }

    private List<DayPoint> daily(LocalDateTime since, int days) {
        Map<LocalDate, long[]> byDay = new TreeMap<>();
        for (int i = 0; i < days; i++) {
            byDay.put(since.toLocalDate().plusDays(i), new long[4]);
        }
        fill(byDay, 0, "SELECT CAST(created_at AS date), COUNT(*) FROM partners WHERE tenant_kind = 'TALENT_LITE' AND created_at >= :since GROUP BY 1", since);
        fill(byDay, 1, "SELECT CAST(created_at AS date), COUNT(*) FROM talent_profiles WHERE created_at >= :since GROUP BY 1", since);
        fill(byDay, 2, "SELECT CAST(created_at AS date), COUNT(*) FROM job_posts WHERE created_at >= :since GROUP BY 1", since);
        fill(byDay, 3, "SELECT CAST(created_at AS date), COUNT(*) FROM talent_classes WHERE created_at >= :since GROUP BY 1", since);
        List<DayPoint> out = new ArrayList<>();
        byDay.forEach((day, v) -> out.add(new DayPoint(day, v[0], v[1], v[2], v[3])));
        return out;
    }

    private void fill(Map<LocalDate, long[]> byDay, int slot, String sql, LocalDateTime since) {
        for (Object[] r : rows(sql, since)) {
            long[] cell = byDay.get(LocalDate.parse(r[0].toString()));
            if (cell != null) cell[slot] = ((Number) r[1]).longValue();
        }
    }

    private long count(String sql) {
        return ((Number) em.createNativeQuery(sql).getSingleResult()).longValue();
    }

    private long count(String sql, LocalDateTime since) {
        return ((Number) em.createNativeQuery(sql).setParameter("since", since).getSingleResult()).longValue();
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> rows(String sql) {
        return em.createNativeQuery(sql).getResultList();
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> rows(String sql, LocalDateTime since) {
        return em.createNativeQuery(sql).setParameter("since", since).getResultList();
    }
}
