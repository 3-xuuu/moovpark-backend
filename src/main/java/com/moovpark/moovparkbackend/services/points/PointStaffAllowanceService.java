package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PointProgramRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Credit;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Điểm phúc lợi hằng tháng cho giáo viên (docs/WALLET_POINTS_PLAN.md §7.17). Chủ tổ hợp đặt số điểm mỗi giáo viên mỗi
 * tháng ({@code point_programs.staff_allowance_points}); đầu tháng job cộng vào ví giáo viên dòng {@code STAFF_GRANT}.
 *
 * <ul>
 *   <li><b>Là điểm thưởng:</b> có hạn theo chương trình, không quy ra tiền, khu cho thuê không nhận (luật 8) — nếu
 *       không, tổ hợp phải trả tiền thật cho khu vì điểm chính mình phát.</li>
 *   <li><b>Không phải doanh thu:</b> không có tiền vào, nên không ghi {@code revenue_ledger}.</li>
 *   <li><b>Thuế:</b> phúc lợi bằng hiện vật là thu nhập chịu thuế TNCN của giáo viên; món giáo viên dùng có thể phải
 *       tính VAT theo giá tương đương. Kế toán kê khai theo bảng kê {@link #exportCsv} (cột {@code value} = điểm ×
 *       mệnh giá).</li>
 *   <li><b>Ai nhận:</b> giáo viên đang hoạt động thuộc tổ hợp ({@code teachers.root_tenant_id}) và có tài khoản.</li>
 * </ul>
 *
 * <p>Mỗi giáo viên một transaction: một ví khoá không chặn người khác. Khoá chống trùng {@code staff-<yyyyMM>} theo ví,
 * nên chạy lại trong tháng (job, hoặc chủ bấm "Phát ngay" sau khi thêm giáo viên mới) chỉ phát cho người chưa nhận.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointStaffAllowanceService {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MM/yyyy");

    private final PointProgramRepository programRepository;
    private final PointProgramService programService;
    private final PointsAccessGuard accessGuard;
    private final PointWalletService walletService;
    private final TeacherRepository teacherRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final EntityManager entityManager;
    private final PlatformTransactionManager transactionManager;

    /** Giờ của tổ hợp — tháng của lần phát tính theo giờ này, cùng múi với cron. */
    @Value("${app.points.zone:Asia/Ho_Chi_Minh}")
    private String zone;

    public record RunResult(String month, int granted, int skipped, int pointsEach) {}

    /** Đầu mỗi tháng, giờ tổ hợp. */
    @Scheduled(cron = "${app.points.staff-allowance-cron:0 30 2 1 * *}", zone = "${app.points.zone:Asia/Ho_Chi_Minh}")
    public void run() {
        YearMonth month = currentMonth();
        for (PointProgram program : programRepository.findAll()) {
            if (!program.isEnabled() || program.getStaffAllowancePoints() == null) continue;
            try {
                if (!accessGuard.isAvailable(program.getRootPartnerId())) continue;
                grantMonth(program.getRootPartnerId(), month);
            } catch (Exception ex) {
                log.error("Staff allowance failed for root {}: {}", program.getRootPartnerId(), ex.getMessage());
            }
        }
    }

    /** Chủ tổ hợp phát ngay cho tháng hiện tại (vd vừa bật tính năng giữa tháng, hoặc có giáo viên mới). */
    public RunResult runNow(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.requireRootOwner(ctx);
        accessGuard.assertPlanAllows(root.getId());
        return grantMonth(root.getId(), currentMonth());
    }

    /** Phát cho mọi giáo viên đủ điều kiện của tổ hợp trong {@code month}. Chạy lại an toàn. */
    public RunResult grantMonth(Integer rootId, YearMonth month) {
        PointProgram program = programService.requireProgram(rootId);
        Integer points = program.getStaffAllowancePoints();
        if (!program.isEnabled() || points == null) {
            throw new BusinessException("POINT_STAFF_ALLOWANCE_OFF",
                    "Monthly staff points are turned off in the points settings.");
        }
        String key = keyOf(month);
        String label = month.format(MONTH);
        String note = "Điểm phúc lợi tháng " + label;
        String lang = tenantLanguageService.uiLangFor(rootId);
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        int granted = 0;
        int skipped = 0;
        for (Teacher teacher : teacherRepository.findByRootTenantId(rootId)) {
            if (!teacher.isActive() || teacher.getUserId() == null) continue;
            try {
                boolean fresh = Boolean.TRUE.equals(tx.execute(status -> {
                    var wallet = walletService.getOrCreate(rootId, PointWalletOwnerType.TEACHER, teacher.getId());
                    long before = countGrants(wallet.getId(), key);
                    walletService.credit(new Credit(wallet.getId(), PointLedgerEntryType.STAFF_GRANT, 0, points, null,
                            null, null, key, note));
                    return before == 0;
                }));
                if (fresh) {
                    granted++;
                    notifyTeacher(rootId, teacher.getUserId(), points, program.getUnitName(), label, lang);
                }
            } catch (Exception ex) {
                // Ví khoá, v.v. — bỏ qua người này, phát tiếp người khác.
                skipped++;
                log.warn("Staff allowance skipped for teacher {} (root {}): {}", teacher.getId(), rootId, ex.getMessage());
            }
        }
        log.info("Staff allowance {}: root={}, {} teacher(s) granted {} point(s) each, {} skipped",
                label, rootId, granted, points, skipped);
        return new RunResult(month.toString(), granted, skipped, points);
    }

    /**
     * Bảng kê điểm phúc lợi một tháng (CSV) — kế toán kê khai thuế TNCN. {@code value} = điểm × mệnh giá. Có BOM UTF-8
     * để Excel mở đúng tiếng Việt.
     *
     * <p>WHY lọc theo khoá {@code staff-<yyyyMM>} chứ không theo {@code created_at}: giờ trong DB là UTC, job chạy 02:30
     * ngày 1 giờ tổ hợp = 19:30 UTC ngày cuối tháng trước — lọc theo ngày sẽ xếp lần phát vào nhầm tháng.</p>
     *
     * @param month {@code null} = tháng hiện tại theo giờ tổ hợp
     */
    @Transactional(readOnly = true)
    public byte[] exportCsv(CallerContext ctx, YearMonth month) {
        if (month == null) month = currentMonth();
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean finance = ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
        if (!finance) throw new ForbiddenException("Only the owner or the accountant can do this.");
        PointProgram program = programService.requireProgram(root.getId());

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT e.created_at, t.id, t.full_name, e.bonus_delta
                FROM point_ledger e
                JOIN point_wallets w ON w.id = e.wallet_id
                JOIN teachers t ON t.id = w.owner_id
                WHERE w.root_partner_id = :root AND w.owner_type = 'TEACHER' AND e.entry_type = 'STAFF_GRANT'
                  AND e.idempotency_key = CONCAT('w', w.id, ':', :key)
                ORDER BY t.full_name, e.id
                """)
                .setParameter("root", root.getId())
                .setParameter("key", keyOf(month))
                .getResultList();

        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("granted_at,teacher_id,teacher,points,value,currency\n");
        for (Object[] r : rows) {
            LocalDateTime at = r[0] instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (LocalDateTime) r[0];
            int pts = ((Number) r[3]).intValue();
            csv.append(at != null ? at.format(ts) : "").append(',')
                    .append(((Number) r[1]).intValue()).append(',')
                    .append(cell(r[2] != null ? r[2].toString() : null)).append(',')
                    .append(pts).append(',')
                    .append(program.getFaceValue().multiply(BigDecimal.valueOf(pts)).toPlainString()).append(',')
                    .append(program.getCurrencyCode()).append('\n');
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private YearMonth currentMonth() {
        return YearMonth.now(ZoneId.of(zone));
    }

    /** Khoá chống trùng của một tháng; lõi ví lưu thành {@code w<walletId>:staff-yyyyMM}. */
    private static String keyOf(YearMonth month) {
        return "staff-" + month.toString().replace("-", "");
    }

    private long countGrants(Integer walletId, String key) {
        return ((Number) entityManager.createNativeQuery(
                        "SELECT COUNT(*) FROM point_ledger WHERE idempotency_key = :k")
                .setParameter("k", "w" + walletId + ":" + key)
                .getSingleResult()).longValue();
    }

    /** Nuốt mọi lỗi — điểm đã cộng xong, push hỏng không được ảnh hưởng. */
    private void notifyTeacher(Integer rootId, Integer userId, int points, String unit, String month, String lang) {
        try {
            notificationService.notifyTeacherUser(rootId, userId,
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_STAFF_ALLOWANCE_TITLE),
                    ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_STAFF_ALLOWANCE_BODY,
                            points, unit, month),
                    null);
        } catch (Exception ex) {
            log.warn("Could not notify teacher user {} of staff points: {}", userId, ex.getMessage());
        }
    }

    /** Ô CSV: bọc ngoặc kép, nhân đôi ngoặc trong; chặn công thức Excel (=, +, -, @) bằng dấu nháy đơn. */
    private static String cell(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
