package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.Teacher;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Đóng ví điểm và hoàn hàng loạt (docs/WALLET_POINTS_PLAN.md §7.15, §9 "tổ hợp đóng cửa khi khách còn điểm").
 *
 * <p><b>Thứ tự:</b> chủ tắt chương trình ở Cài đặt trước (không còn nạp / tiêu mới), chờ duyệt hết ảnh chuyển khoản và
 * link cổng hết hạn, rồi bấm "Đóng ví điểm": hệ thống huỷ mọi lần nạp PENDING và hoàn từng ví (trừ hết điểm nạp, huỷ điểm
 * thưởng — lõi {@link PointWalletService#refundAll}). Tổ hợp / trung tâm chi tiền ngoài hệ thống theo bảng kê hoàn tiền
 * (CSV). Đây là đường hoàn tiền DUY NHẤT từ §7.17 (khách không được hoàn lẻ); mỗi ví hoàn ghi một dòng doanh thu âm
 * {@code POINT_REFUND} vì doanh thu đã ghi lúc nạp.</p>
 *
 * <p>WHY chặn khi còn ảnh chờ duyệt / link cổng còn hạn: khách đã hoặc đang trả tiền. Huỷ lần nạp rồi tiền mới về thì
 * không cộng được vào ví (chương trình đã tắt) và không nằm trong bảng kê — khách mất tiền mà không ai thấy.</p>
 *
 * <p>WHY không tự tắt chương trình ở đây: tắt trước là bước riêng, chủ thấy ngay app khách không nạp được nữa và có thời
 * gian xử lý ảnh / link đang treo. Đóng ví chạy lại được: ví đã về 0 thì bỏ qua.</p>
 *
 * <p>Khu / chi nhánh đóng cửa thì KHÔNG cần đóng ví: điểm thuộc ví của root, khách tiêu ở khu khác — chỉ cần ngừng bán món
 * của khu đó.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointCloseOutService {

    private final PointsAccessGuard accessGuard;
    private final PointProgramService programService;
    private final PointWalletService walletService;
    private final PointTopupService topupService;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final EntityManager entityManager;
    private final com.moovpark.moovparkbackend.services.RevenueLedgerService revenueLedgerService;
    private final org.springframework.transaction.PlatformTransactionManager transactionManager;
    private final TenantClock tenantClock;
    private final com.moovpark.moovparkbackend.repositories.PointWalletRepository walletRepository;
    private final PointOwnerNotificationService ownerNotificationService;

    /** Số liệu trước khi đóng: còn bao nhiêu điểm phải hoàn, còn gì đang chặn. */
    public record CloseOutPreview(boolean programEnabled, String unitName, String currencyCode, long walletsWithBalance,
                                  long paidPoints, BigDecimal paidAmount, long bonusPoints, long pendingTopups,
                                  long proofsUnderReview, long liveCheckouts) {}

    public record CloseOutResult(int refundedWallets, long refundedPaidPoints, BigDecimal refundAmount,
                                 String currencyCode, long cancelledBonusPoints, int cancelledTopups) {}

    @Transactional(readOnly = true)
    public CloseOutPreview preview(CallerContext ctx) {
        Partner root = requireOwner(ctx);
        return previewOf(root.getId());
    }

    /**
     * Hoàn mọi ví của cây. Mỗi ví / lần nạp một transaction riêng: lỗi giữa chừng thì bấm lại, phần đã hoàn không hoàn lần
     * hai (ví đã về 0).
     */
    public CloseOutResult closeOut(CallerContext ctx, Integer actorUserId, String reason) {
        Partner root = requireOwner(ctx);
        Integer rootId = root.getId();
        CloseOutPreview before = previewOf(rootId);
        if (before.programEnabled()) {
            throw new BusinessException("POINT_CLOSEOUT_PROGRAM_ON",
                    "Turn the points program off in Settings before closing the wallets.");
        }
        if (before.proofsUnderReview() > 0) {
            throw new BusinessException("POINT_CLOSEOUT_PROOFS_PENDING",
                    "%d transfer receipt(s) for top-ups are waiting for review. Approve or reject them first."
                            .formatted(before.proofsUnderReview()));
        }
        if (before.liveCheckouts() > 0) {
            throw new BusinessException("POINT_CLOSEOUT_CHECKOUT_OPEN",
                    "%d payment link(s) for top-ups are still open. Try again after they expire."
                            .formatted(before.liveCheckouts()));
        }
        PointProgram program = programService.requireProgram(rootId);

        int cancelledTopups = 0;
        for (Integer topupId : ids("SELECT id FROM point_topups WHERE root_partner_id = :root AND status = 'PENDING' ORDER BY id", rootId)) {
            if (topupService.cancelForCloseOut(topupId)) cancelledTopups++;
        }

        String run = UUID.randomUUID().toString().substring(0, 8);
        String note = "Đóng ví điểm: " + reason.trim();
        int wallets = 0;
        long paid = 0;
        long bonus = 0;
        for (Integer walletId : ids("""
                SELECT id FROM point_wallets
                WHERE root_partner_id = :root AND (paid_balance > 0 OR bonus_balance > 0) ORDER BY id
                """, rootId)) {
            // Hoàn điểm + dòng doanh thu âm trong CÙNG transaction: từ §7.17 doanh thu ghi lúc nạp, hoàn tiền phải đảo
            // đúng phần đó, không được lệch nếu lỗi giữa chừng.
            String walletNote = note.length() > 300 ? note.substring(0, 300) : note;
            PointLedgerEntry entry = new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                    .execute(status -> {
                        PointLedgerEntry e = walletService.refundAll(walletId, actorUserId, "closeout-" + run, walletNote);
                        if (e != null && e.getPaidDelta() < 0) {
                            revenueLedgerService.recordPointRefund(rootId, e.getId(),
                                    program.getFaceValue().multiply(BigDecimal.valueOf(-e.getPaidDelta())), walletNote, program.getCurrencyCode());
                        }
                        if (e != null) {
                            walletRepository.findById(walletId).ifPresent(wallet -> ownerNotificationService.notify(wallet,
                                    ParentNotificationI18n.Key.POINTS_REFUNDED_TITLE,
                                    ParentNotificationI18n.Key.POINTS_REFUNDED_BODY,
                                    -e.getPaidDelta(), program.getUnitName(), -e.getBonusDelta(), program.getUnitName()));
                        }
                        return e;
                    });
            if (entry == null) continue;
            wallets++;
            paid -= entry.getPaidDelta();
            bonus -= entry.getBonusDelta();
        }
        BigDecimal amount = program.getFaceValue().multiply(BigDecimal.valueOf(paid));
        log.warn("Points close-out: root={}, {} wallet(s), {} paid points = {} {}, {} bonus cancelled, {} top-up(s) cancelled, by user={}",
                rootId, wallets, paid, amount, program.getCurrencyCode(), bonus, cancelledTopups, actorUserId);
        return new CloseOutResult(wallets, paid, amount, program.getCurrencyCode(), bonus, cancelledTopups);
    }

    /**
     * Bảng kê hoàn tiền (CSV) trong kỳ: mọi dòng sổ {@code REFUND} của cây (đóng ví; dữ liệu cũ còn cả hoàn lẻ). Kế toán chi tiền cho
     * khách theo cột {@code amount}. Có BOM UTF-8 để Excel mở đúng tiếng Việt.
     */
    @Transactional(readOnly = true)
    public byte[] refundsCsv(CallerContext ctx, LocalDate from, LocalDate to) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        boolean finance = ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
        if (!finance) throw new ForbiddenException("Only the owner or the accountant can do this.");
        PointProgram program = programService.requireProgram(root.getId());

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT e.created_at, w.id, w.owner_type, w.owner_id, -e.paid_delta, -e.bonus_delta, e.note
                FROM point_ledger e
                JOIN point_wallets w ON w.id = e.wallet_id
                WHERE w.root_partner_id = :root AND e.entry_type = 'REFUND'
                  AND e.created_at >= :from AND e.created_at < :to
                ORDER BY e.id
                """)
                .setParameter("root", root.getId())
                .setParameter("from", tenantClock.toServer(root.getId(), from.atStartOfDay()))
                .setParameter("to", tenantClock.toServer(root.getId(), to.plusDays(1).atStartOfDay()))
                .getResultList();

        DateTimeFormatter ts = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        StringBuilder csv = new StringBuilder("﻿");
        csv.append("refunded_at,wallet_id,owner_type,name,phone,paid_points,amount,currency,bonus_cancelled,note\n");
        for (Object[] r : rows) {
            PointWalletOwnerType type = PointWalletOwnerType.valueOf(r[2].toString());
            Integer ownerId = ((Number) r[3]).intValue();
            String[] who = ownerOf(type, ownerId);
            int paidPoints = ((Number) r[4]).intValue();
            LocalDateTime at = r[0] instanceof java.sql.Timestamp t ? t.toLocalDateTime() : (LocalDateTime) r[0];
            csv.append(at != null ? tenantClock.toLocal(root.getId(), at).format(ts) : "").append(',')
                    .append(((Number) r[1]).intValue()).append(',')
                    .append(type).append(',')
                    .append(cell(who[0])).append(',')
                    .append(cell(who[1])).append(',')
                    .append(paidPoints).append(',')
                    .append(program.getFaceValue().multiply(BigDecimal.valueOf(paidPoints)).toPlainString()).append(',')
                    .append(program.getCurrencyCode()).append(',')
                    .append(((Number) r[5]).intValue()).append(',')
                    .append(cell(r[6] != null ? r[6].toString() : null)).append('\n');
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private CloseOutPreview previewOf(Integer rootId) {
        PointProgram program = programService.requireProgram(rootId);
        Object[] w = (Object[]) entityManager.createNativeQuery("""
                SELECT COUNT(*), COALESCE(SUM(paid_balance), 0), COALESCE(SUM(bonus_balance), 0)
                FROM point_wallets WHERE root_partner_id = :root AND (paid_balance > 0 OR bonus_balance > 0)
                """).setParameter("root", rootId).getSingleResult();
        long paid = ((Number) w[1]).longValue();
        long pending = count("SELECT COUNT(*) FROM point_topups WHERE root_partner_id = :root AND status = 'PENDING'", rootId);
        long proofs = count("""
                SELECT COUNT(*) FROM manual_payment_proofs m
                JOIN point_topups t ON t.id = m.source_ref_id
                WHERE m.source_type = 'POINT_TOPUP' AND m.status = 'PENDING' AND t.root_partner_id = :root
                """, rootId);
        long checkouts = ((Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM tuition_payment_intents i
                JOIN point_topups t ON t.id = i.source_ref_id
                WHERE i.source_type = 'POINT_TOPUP' AND i.status = 'PENDING' AND i.expires_at > :now
                  AND t.status = 'PENDING' AND t.root_partner_id = :root
                """).setParameter("root", rootId).setParameter("now", LocalDateTime.now()).getSingleResult()).longValue();
        return new CloseOutPreview(program.isEnabled(), program.getUnitName(), program.getCurrencyCode(),
                ((Number) w[0]).longValue(), paid, program.getFaceValue().multiply(BigDecimal.valueOf(paid)),
                ((Number) w[2]).longValue(), pending, proofs, checkouts);
    }

    private Partner requireOwner(CallerContext ctx) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        if (!ctx.isRootOwner()) throw new ForbiddenException("Only the owner can close the points wallets.");
        return root;
    }

    private long count(String sql, Integer rootId) {
        return ((Number) entityManager.createNativeQuery(sql).setParameter("root", rootId).getSingleResult()).longValue();
    }

    @SuppressWarnings("unchecked")
    private List<Integer> ids(String sql, Integer rootId) {
        return ((List<Object>) entityManager.createNativeQuery(sql).setParameter("root", rootId).getResultList())
                .stream().map(o -> ((Number) o).intValue()).toList();
    }

    /** [tên, SĐT] của chủ ví. */
    private String[] ownerOf(PointWalletOwnerType type, Integer ownerId) {
        if (type == PointWalletOwnerType.PARENT) {
            Parent p = parentRepository.findById(ownerId).orElse(null);
            return new String[]{p != null ? p.getFullName() : null, p != null ? p.getPhone() : null};
        }
        Teacher t = teacherRepository.findById(ownerId).orElse(null);
        return new String[]{t != null ? t.getFullName() : null, t != null ? t.getPhoneNumber() : null};
    }

    /** Ô CSV: bọc ngoặc kép, nhân đôi ngoặc trong; chặn công thức Excel (=, +, -, @) bằng dấu nháy đơn. */
    private static String cell(String v) {
        if (v == null) return "";
        String s = v;
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
