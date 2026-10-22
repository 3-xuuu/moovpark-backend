package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointBonusLot;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerLotUseRepository;
import com.moovpark.moovparkbackend.models.PointLedgerLotUse;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Lõi ví điểm (docs/WALLET_POINTS_PLAN.md §3.3, §4, W1) — chỗ DUY NHẤT được đổi số dư ví.
 *
 * <p>W1 chưa có endpoint gọi vào đây: nạp điểm (W2) và trừ điểm tại quầy (W3) sẽ gọi
 * {@link #credit} / {@link #debit} trong transaction của chúng.</p>
 *
 * <p><b>Mỗi lần ghi theo đúng thứ tự:</b></p>
 * <ol>
 *   <li>Khoá dòng ví ({@code SELECT ... FOR UPDATE}). Hai quầy trừ cùng một ví thì xếp hàng ở đây.</li>
 *   <li>Đã có dòng sổ cùng {@code idempotencyKey} → trả lại dòng đó, không ghi gì (bấm 2 lần, webhook
 *       về 2 lần). Kiểm SAU khi khoá, nên yêu cầu trùng chạy song song cũng thấy dòng của bên trước.</li>
 *   <li>Trừ các lô điểm thưởng đã quá hạn (dòng {@code BONUS_EXPIRE}) — số dư thưởng luôn bằng tổng
 *       các lô còn hạn trước khi làm bất cứ gì khác.</li>
 *   <li>Áp thao tác, ghi đúng một dòng sổ kèm số dư sau.</li>
 * </ol>
 *
 * <p><b>WHY khoá bằng {@code EntityManager.refresh(..., PESSIMISTIC_WRITE)}</b> thay vì một
 * {@code findByIdForUpdate} như các bảng khác: nếu ví đã nằm trong persistence context từ trước (vd
 * vừa {@link #getOrCreate} trong cùng transaction), truy vấn khoá vẫn trả về bản cũ trong bộ nhớ, và
 * trừ điểm trên số dư cũ là mất tiền. {@code refresh} có khoá luôn đọc lại từ DB.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointWalletService {

    private static final Set<PointLedgerEntryType> CREDIT_TYPES = EnumSet.of(
            PointLedgerEntryType.TOPUP, PointLedgerEntryType.BONUS_GRANT,
            PointLedgerEntryType.REDEEM_VOID, PointLedgerEntryType.ADJUST, PointLedgerEntryType.STAFF_GRANT);
    private static final Set<PointLedgerEntryType> DEBIT_TYPES = EnumSet.of(
            PointLedgerEntryType.REDEEM, PointLedgerEntryType.REFUND, PointLedgerEntryType.ADJUST);
    /**
     * Thao tác do khách tạo ra: chương trình phải đang bật và ví không bị khoá. Hoàn tiền, sửa sai,
     * huỷ đơn vẫn chạy được khi tổ hợp đã tắt chương trình hoặc ví đang khoá — đó là lúc cần chúng.
     */
    private static final Set<PointLedgerEntryType> CUSTOMER_FLOWS = EnumSet.of(
            PointLedgerEntryType.TOPUP, PointLedgerEntryType.BONUS_GRANT, PointLedgerEntryType.REDEEM,
            PointLedgerEntryType.STAFF_GRANT);
    /** Cột {@code idempotency_key} dài 80; chừa chỗ cho tiền tố ví {@code w<id>:}. */
    static final int MAX_IDEMPOTENCY_KEY_LENGTH = 64;

    private final PointWalletRepository walletRepository;
    private final PointLedgerEntryRepository ledgerRepository;
    private final PointBonusLotRepository lotRepository;
    private final PointLedgerLotUseRepository lotUseRepository;
    private final PointProgramService programService;
    private final PointTopupRepository topupRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final TeacherRepository teacherRepository;
    private final EntityManager entityManager;

    /**
     * Cộng điểm nạp và / hoặc điểm thưởng.
     *
     * @param bonusExpiresAt hạn của lô thưởng; {@code null} = hôm nay + hạn của chương trình
     */
    public record Credit(Integer walletId, PointLedgerEntryType type, int paidPoints, int bonusPoints,
                         LocalDateTime bonusExpiresAt, Integer refId, Integer actorUserId,
                         String idempotencyKey, String note) {}

    /**
     * Trừ điểm.
     *
     * @param allowBonus món nhận điểm thưởng — khi đó trừ điểm thưởng trước (luật 9)
     */
    public record Debit(Integer walletId, PointLedgerEntryType type, int points, boolean allowBonus,
                        Integer refId, Integer actorUserId, String idempotencyKey, String note) {}

    // ───────────────────────────── ví ─────────────────────────────

    /**
     * Ví của một phụ huynh / giáo viên ở một tổ hợp, tạo nếu chưa có.
     *
     * @throws ForbiddenException người đó không thuộc tổ hợp này
     */
    @Transactional
    public PointWallet getOrCreate(Integer rootId, PointWalletOwnerType ownerType, Integer ownerId) {
        assertOwnerBelongsToRoot(rootId, ownerType, ownerId);
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(rootId, ownerType, ownerId)
                .orElseGet(() -> {
                    walletRepository.insertIfAbsent(rootId, ownerType.name(), ownerId);
                    return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(rootId, ownerType, ownerId)
                            .orElseThrow(() -> new IllegalStateException("Wallet insert did not stick: root="
                                    + rootId + ", " + ownerType + "#" + ownerId));
                });
    }

    // ───────────────────────────── cộng ─────────────────────────────

    @Transactional
    public PointLedgerEntry credit(Credit c) {
        return doCredit(c, true);
    }

    /**
     * Cộng điểm cho một lần nạp ĐÃ THU TIỀN (W2: webhook cổng, duyệt ảnh chuyển khoản, nạp tại quầy).
     *
     * <p><b>WHY bỏ qua các chặn của luồng khách</b> (chương trình tắt, ví khoá, trần điểm nạp): các
     * chặn đó đã chạy lúc TẠO lần nạp. Tới đây tiền đã nằm trong tài khoản tổ hợp — từ chối cộng điểm
     * thì webhook lỗi, cổng gửi lại mãi, và khách mất tiền mà không có điểm. Ví khoá vẫn nhận điểm
     * nhưng không tiêu được; chương trình tắt thì tổ hợp hoàn tiền theo luồng hoàn (§4.3).</p>
     */
    @Transactional
    public PointLedgerEntry creditPaidTopUp(Credit c) {
        if (c.type() != PointLedgerEntryType.TOPUP) {
            throw new IllegalArgumentException("Only TOPUP entries can be credited as a paid top-up: " + c.type());
        }
        return doCredit(c, false);
    }

    private PointLedgerEntry doCredit(Credit c, boolean enforceCustomerGuards) {
        if (!CREDIT_TYPES.contains(c.type())) {
            throw new IllegalArgumentException("Not a credit entry type: " + c.type());
        }
        if (c.paidPoints() < 0 || c.bonusPoints() < 0 || c.paidPoints() + c.bonusPoints() == 0) {
            throw new IllegalArgumentException("Credit must add a positive number of points.");
        }
        if ((c.type() == PointLedgerEntryType.BONUS_GRANT || c.type() == PointLedgerEntryType.STAFF_GRANT)
                && c.paidPoints() != 0) {
            throw new IllegalArgumentException("A bonus grant cannot add paid points.");
        }

        PointWallet wallet = lockWallet(c.walletId());
        PointLedgerEntry replay = replayed(c.idempotencyKey(), wallet);
        if (replay != null) return replay;

        PointProgram program = programService.requireProgram(wallet.getRootPartnerId());
        if (enforceCustomerGuards) {
            assertCustomerFlowAllowed(c.type(), program, wallet);
        }
        expireDueLots(wallet, c.actorUserId());

        int paidAfter = wallet.getPaidBalance() + c.paidPoints();
        // Trần (Q13) chỉ chặn tiền MỚI vào ví. Huỷ đơn (REDEEM_VOID) và sửa sai (ADJUST) trả lại điểm
        // khách đã có — chặn chúng ở trần là để ví chạm trần không huỷ được đơn.
        if (enforceCustomerGuards && c.type() == PointLedgerEntryType.TOPUP && program.getMaxBalancePoints() != null
                && paidAfter > program.getMaxBalancePoints()) {
            throw new BusinessException("POINT_BALANCE_LIMIT",
                    "This wallet can hold at most %d paid points.".formatted(program.getMaxBalancePoints()));
        }
        programService.lockFaceValueIfNeeded(program);

        wallet.setPaidBalance(paidAfter);
        wallet.setBonusBalance(wallet.getBonusBalance() + c.bonusPoints());
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, c.type(), c.paidPoints(), c.bonusPoints(),
                c.refId(), c.actorUserId(), c.idempotencyKey(), c.note());

        if (c.bonusPoints() > 0) {
            LocalDateTime expiresAt = c.bonusExpiresAt() != null
                    ? c.bonusExpiresAt()
                    : LocalDateTime.now().plusDays(program.getBonusExpiryDays());
            lotRepository.save(PointBonusLot.builder()
                    .walletId(wallet.getId())
                    .ledgerId(entry.getId())
                    .grantedPoints(c.bonusPoints())
                    .remainingPoints(c.bonusPoints())
                    .expiresAt(expiresAt)
                    .build());
        }
        log.info("Points credited: wallet={}, type={}, +{} paid, +{} bonus → {} / {}",
                wallet.getId(), c.type(), c.paidPoints(), c.bonusPoints(), entry.getPaidAfter(), entry.getBonusAfter());
        return entry;
    }

    // ───────────────────────────── trừ ─────────────────────────────

    /**
     * Trừ {@code points}: điểm thưởng trước (nếu {@code allowBonus}), lô hết hạn sớm nhất trước;
     * phần còn lại trừ điểm nạp.
     *
     * @throws BusinessException {@code POINT_INSUFFICIENT_BALANCE} khi không đủ điểm
     */
    @Transactional
    public PointLedgerEntry debit(Debit d) {
        return doDebit(d.walletId(), d.type(), d.points(), d.allowBonus() ? d.points() : 0,
                d.refId(), d.actorUserId(), d.idempotencyKey(), d.note());
    }

    /**
     * Trừ điểm cho một đơn. PAID chỉ trừ điểm nạp; REWARD chỉ trừ điểm thưởng, không bù chéo.
     */
    public record Redeem(Integer walletId, int points, PointType pointType, Integer refId, Integer actorUserId,
                         String idempotencyKey, String note) {}

    @Transactional
    public PointLedgerEntry redeem(Redeem r) {
        if (r.pointType() == null) throw new IllegalArgumentException("pointType is required.");
        if (r.points() <= 0) throw new IllegalArgumentException("Redeem must take a positive number of points.");

        PointWallet wallet = lockWallet(r.walletId());
        PointLedgerEntry replay = replayed(r.idempotencyKey(), wallet);
        if (replay != null) return replay;
        PointProgram program = programService.requireProgram(wallet.getRootPartnerId());
        assertCustomerFlowAllowed(PointLedgerEntryType.REDEEM, program, wallet);
        List<PointBonusLot> openLots = expireDueLots(wallet, r.actorUserId());

        int paidUsed = r.pointType() == PointType.PAID ? r.points() : 0;
        int bonusUsed = r.pointType() == PointType.REWARD ? r.points() : 0;
        if (paidUsed > wallet.getPaidBalance() || bonusUsed > wallet.getBonusBalance()) {
            throw new BusinessException("POINT_INSUFFICIENT_BALANCE",
                    r.pointType() == PointType.PAID
                            ? "Not enough paid points in this wallet."
                            : "Not enough reward points in this wallet.");
        }

        Map<Integer, Integer> lotUses = consumeLots(openLots, bonusUsed);
        wallet.setPaidBalance(wallet.getPaidBalance() - paidUsed);
        wallet.setBonusBalance(wallet.getBonusBalance() - bonusUsed);
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, PointLedgerEntryType.REDEEM, -paidUsed, -bonusUsed,
                r.refId(), r.actorUserId(), r.idempotencyKey(), r.note());
        lotUses.forEach((lotId, used) -> lotUseRepository.save(PointLedgerLotUse.builder()
                .ledgerId(entry.getId()).lotId(lotId).points(used).build()));
        log.info("Points redeemed: wallet={}, type={}, -{} -> {} / {}", wallet.getId(), r.pointType(), r.points(),
                entry.getPaidAfter(), entry.getBonusAfter());
        return entry;
    }

    private PointLedgerEntry doDebit(Integer walletId, PointLedgerEntryType type, int points, int maxBonus,
                                     Integer refId, Integer actorUserId, String idempotencyKey, String note) {
        if (!DEBIT_TYPES.contains(type)) {
            throw new IllegalArgumentException("Not a debit entry type: " + type);
        }
        if (points <= 0) {
            throw new IllegalArgumentException("Debit must take a positive number of points.");
        }

        PointWallet wallet = lockWallet(walletId);
        PointLedgerEntry replay = replayed(idempotencyKey, wallet);
        if (replay != null) return replay;

        PointProgram program = programService.requireProgram(wallet.getRootPartnerId());
        assertCustomerFlowAllowed(type, program, wallet);
        List<PointBonusLot> openLots = expireDueLots(wallet, actorUserId);

        int bonusUsed = Math.min(maxBonus, wallet.getBonusBalance());
        int paidUsed = points - bonusUsed;
        if (paidUsed > wallet.getPaidBalance()) {
            throw new BusinessException("POINT_INSUFFICIENT_BALANCE", "Not enough points in this wallet.");
        }

        Map<Integer, Integer> lotUses = consumeLots(openLots, bonusUsed);
        wallet.setPaidBalance(wallet.getPaidBalance() - paidUsed);
        wallet.setBonusBalance(wallet.getBonusBalance() - bonusUsed);
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, type, -paidUsed, -bonusUsed,
                refId, actorUserId, idempotencyKey, note);
        lotUses.forEach((lotId, used) -> lotUseRepository.save(PointLedgerLotUse.builder()
                .ledgerId(entry.getId()).lotId(lotId).points(used).build()));
        log.info("Points debited: wallet={}, type={}, -{} paid, -{} bonus → {} / {}",
                wallet.getId(), type, paidUsed, bonusUsed, entry.getPaidAfter(), entry.getBonusAfter());
        return entry;
    }

    // ───────────────────────────── huỷ đơn ─────────────────────────────

    /**
     * Đảo một dòng REDEEM (huỷ đơn tiêu điểm, §4.2 bước 6): trả điểm nạp, trả điểm thưởng về ĐÚNG lô đã
     * lấy, giữ hạn cũ ({@code point_ledger_lot_use}). Phần thuộc lô đã hết hạn không trả — đó là điểm khách
     * đáng lẽ đã mất.
     *
     * <p>Chạy cả khi ví đang khoá hoặc tổ hợp tắt chương trình: huỷ là sửa sai của quầy.</p>
     *
     * @return dòng REDEEM_VOID, hoặc {@code null} khi không còn gì để trả (toàn điểm thưởng đã hết hạn)
     */
    @Transactional
    public PointLedgerEntry voidRedeem(Integer redeemLedgerId, Integer actorUserId, String idempotencyKey, String note) {
        PointLedgerEntry original = ledgerRepository.findById(redeemLedgerId)
                .orElseThrow(() -> new ResourceNotFoundException("Ledger entry not found: #" + redeemLedgerId));
        if (original.getEntryType() != PointLedgerEntryType.REDEEM) {
            throw new IllegalArgumentException("Only REDEEM entries can be voided: " + original.getEntryType());
        }
        PointWallet wallet = lockWallet(original.getWalletId());
        PointLedgerEntry replay = replayed(idempotencyKey, wallet);
        if (replay != null) return replay;
        expireDueLots(wallet, actorUserId);

        LocalDateTime now = LocalDateTime.now();
        int bonusBack = 0;
        for (PointLedgerLotUse use : lotUseRepository.findByLedgerIdOrderByIdAsc(original.getId())) {
            PointBonusLot lot = lotRepository.findById(use.getLotId()).orElseThrow();
            if (!lot.getExpiresAt().isAfter(now)) continue;
            PointLedgerEntry source = ledgerRepository.findById(lot.getLedgerId()).orElse(null);
            if (source != null && source.getEntryType() == PointLedgerEntryType.TOPUP
                    && source.getRefId() != null
                    && topupRepository.existsByIdAndStatus(source.getRefId(), PointTopupStatus.VOIDED)) {
                continue;
            }
            lot.setRemainingPoints(lot.getRemainingPoints() + use.getPoints());
            lotRepository.save(lot);
            bonusBack += use.getPoints();
        }
        int paidBack = -original.getPaidDelta();
        if (paidBack + bonusBack == 0) {
            log.info("Points void: nothing to return for ledger #{} (bonus expired)", original.getId());
            return null;
        }
        wallet.setPaidBalance(wallet.getPaidBalance() + paidBack);
        wallet.setBonusBalance(wallet.getBonusBalance() + bonusBack);
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, PointLedgerEntryType.REDEEM_VOID, paidBack, bonusBack,
                original.getRefId(), actorUserId, idempotencyKey, note);
        log.info("Points void: wallet={}, ledger #{} → +{} paid, +{} bonus", wallet.getId(), original.getId(),
                paidBack, bonusBack);
        return entry;
    }

    // ───────────────────────────── huỷ lần nạp nhầm ─────────────────────────────

    /**
     * Huỷ lần nạp nhầm (§7.17): trừ lại điểm nạp của lần nạp và phần còn lại của lô thưởng sinh ra từ lần nạp đó, trong
     * một dòng {@code TOPUP_VOID}. Khách đã tiêu một phần điểm nạp thì từ chối — số điểm đó đã thành hàng hoá / dịch vụ,
     * huỷ sẽ làm ví âm.
     *
     * <p>Chạy cả khi ví khoá hoặc chương trình tắt: đây là sửa sai của nhân viên.</p>
     *
     * @throws BusinessException {@code POINT_TOPUP_SPENT} khi ví không còn đủ điểm nạp của lần nạp
     */
    @Transactional
    public PointLedgerEntry voidTopup(Integer topupLedgerId, Integer actorUserId, String idempotencyKey, String note) {
        PointLedgerEntry original = ledgerRepository.findById(topupLedgerId)
                .orElseThrow(() -> new ResourceNotFoundException("Ledger entry not found: #" + topupLedgerId));
        if (original.getEntryType() != PointLedgerEntryType.TOPUP) {
            throw new IllegalArgumentException("Only TOPUP entries can be voided: " + original.getEntryType());
        }
        PointWallet wallet = lockWallet(original.getWalletId());
        PointLedgerEntry replay = replayed(idempotencyKey, wallet);
        if (replay != null) return replay;
        expireDueLots(wallet, actorUserId);

        int paid = original.getPaidDelta();
        if (paid > wallet.getPaidBalance()) {
            throw new BusinessException("POINT_TOPUP_SPENT",
                    "The customer has already spent points from this top-up, so it cannot be voided.");
        }
        Map<Integer, Integer> lotUses = new LinkedHashMap<>();
        int bonus = 0;
        PointBonusLot lot = lotRepository.findFirstByLedgerId(original.getId()).orElse(null);
        if (lot != null && lot.getRemainingPoints() > 0) {
            bonus = lot.getRemainingPoints();
            lotUses.put(lot.getId(), bonus);
            lot.setRemainingPoints(0);
            lotRepository.save(lot);
        }
        wallet.setPaidBalance(wallet.getPaidBalance() - paid);
        wallet.setBonusBalance(wallet.getBonusBalance() - bonus);
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, PointLedgerEntryType.TOPUP_VOID, -paid, -bonus, original.getRefId(),
                actorUserId, idempotencyKey, note);
        lotUses.forEach((lotId, used) -> lotUseRepository.save(PointLedgerLotUse.builder()
                .ledgerId(entry.getId()).lotId(lotId).points(used).build()));
        log.info("Points top-up voided: wallet={}, ledger #{} → -{} paid, -{} bonus", wallet.getId(), original.getId(),
                paid, bonus);
        return entry;
    }

    // ───────────────────────────── hoàn tiền (đóng ví) ─────────────────────────────

    /**
     * Hoàn tiền khi đóng ví (§7.15, §7.17): trừ HẾT điểm nạp còn lại và huỷ điểm thưởng, trong một dòng sổ {@code REFUND}.
     * Số điểm đọc SAU khi khoá ví và trừ lô quá hạn — đọc trước khi khoá thì một đơn trừ chen giữa sẽ làm
     * con số hoàn sai. Tổ hợp chi tiền ngoài hệ thống theo {@code paidDelta} của dòng trả về.
     *
     * @return dòng REFUND, hoặc {@code null} khi ví không còn điểm nào
     */
    @Transactional
    public PointLedgerEntry refundAll(Integer walletId, Integer actorUserId, String idempotencyKey, String note) {
        PointWallet wallet = lockWallet(walletId);
        PointLedgerEntry replay = replayed(idempotencyKey, wallet);
        if (replay != null) return replay;
        List<PointBonusLot> openLots = expireDueLots(wallet, actorUserId);
        int paid = wallet.getPaidBalance();
        int bonus = wallet.getBonusBalance();
        if (paid + bonus == 0) return null;

        Map<Integer, Integer> lotUses = consumeLots(openLots, bonus);
        wallet.setPaidBalance(0);
        wallet.setBonusBalance(0);
        walletRepository.save(wallet);
        PointLedgerEntry entry = record(wallet, PointLedgerEntryType.REFUND, -paid, -bonus, null, actorUserId,
                idempotencyKey, note);
        lotUses.forEach((lotId, used) -> lotUseRepository.save(PointLedgerLotUse.builder()
                .ledgerId(entry.getId()).lotId(lotId).points(used).build()));
        log.info("Points refunded: wallet={}, -{} paid, -{} bonus", wallet.getId(), paid, bonus);
        return entry;
    }

    // ───────────────────────────── hết hạn ─────────────────────────────

    /**
     * Trừ lô thưởng quá hạn của một ví ngay (job hằng đêm, §4.3) — cùng bước lõi chạy trước mọi thao tác,
     * nên ví không ai chạm vẫn được dọn và số "điểm thưởng sắp / đã hết hạn" trên báo cáo đúng.
     *
     * @return số điểm thưởng vừa hết hạn
     */
    @Transactional
    public int expireNow(Integer walletId) {
        PointWallet wallet = lockWallet(walletId);
        int before = wallet.getBonusBalance();
        expireDueLots(wallet, null);
        return before - wallet.getBonusBalance();
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /** Internal reconciliation, independent of program status and current point face value. */
    @Transactional
    public PointLedgerEntry migrateTuitionCredit(Integer walletId, int points, Integer topupId, Integer actor) {
        return migrateTuitionCredit(walletId,points,topupId,actor,"tuition-credit-" + topupId);
    }

    /** Separate receipt keys allow a cancelled historical order's returned points to move later. */
    @Transactional
    public PointLedgerEntry migrateTuitionCredit(Integer walletId, int points, Integer topupId, Integer actor, String key) {
        PointWallet wallet = lockWallet(walletId);
        PointLedgerEntry replay = replayed(key, wallet);
        if (replay != null) return replay;
        if (points <= 0 || wallet.getPaidBalance() < points) {
            throw new BusinessException("LEGACY_CREDIT_REVIEW_REQUIRED", "The historical credit needs reconciliation.");
        }
        wallet.setPaidBalance(wallet.getPaidBalance() - points);
        walletRepository.save(wallet);
        return record(wallet, PointLedgerEntryType.CREDIT_MIGRATION, -points, 0, topupId, actor, key,
                "Legacy withdrawal credit moved to tuition credit");
    }

    private PointWallet lockWallet(Integer walletId) {
        PointWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Points wallet not found: #" + walletId));
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        return wallet;
    }

    /** Dòng sổ đã ghi với cùng khoá trên CÙNG ví, hoặc {@code null}. */
    private PointLedgerEntry replayed(String idempotencyKey, PointWallet wallet) {
        String scoped = scopedKey(idempotencyKey, wallet);
        if (scoped == null) return null;
        PointLedgerEntry existing = ledgerRepository.findByIdempotencyKey(scoped).orElse(null);
        if (existing != null) {
            log.info("Points request replayed: wallet={}, key={}, entry={}", wallet.getId(), scoped, existing.getId());
        }
        return existing;
    }

    /**
     * Khoá lưu trong sổ = {@code w<walletId>:<khoá của bên gọi>}.
     *
     * <p><b>WHY gắn ví vào khoá:</b> cột {@code idempotency_key} UNIQUE trên toàn hệ thống, còn khoá
     * ở quầy (W3) do máy của nhân viên sinh ra. Không gắn ví thì hai tổ hợp trùng khoá sẽ đụng nhau,
     * và lỗi "khoá đã dùng ở ví khác" cho người gọi biết có ví khác dùng khoá đó. Gắn ví thì cùng
     * khoá ở hai ví là hai thao tác độc lập, đúng nghĩa.</p>
     */
    private static String scopedKey(String idempotencyKey, PointWallet wallet) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) return null;
        String key = idempotencyKey.trim();
        if (key.length() > MAX_IDEMPOTENCY_KEY_LENGTH) {
            throw new BusinessException("POINT_IDEMPOTENCY_KEY_TOO_LONG",
                    "The request key can be at most %d characters.".formatted(MAX_IDEMPOTENCY_KEY_LENGTH));
        }
        return "w" + wallet.getId() + ":" + key;
    }

    private static void assertCustomerFlowAllowed(PointLedgerEntryType type, PointProgram program, PointWallet wallet) {
        if (!CUSTOMER_FLOWS.contains(type)) return;
        if (!program.isEnabled()) {
            throw new BusinessException("POINT_PROGRAM_DISABLED", "The points program is turned off.");
        }
        if (wallet.getStatus() == PointWalletStatus.LOCKED) {
            throw new BusinessException("POINT_WALLET_LOCKED", "This points wallet is locked.");
        }
    }

    /**
     * Trừ khỏi ví các lô thưởng đã quá hạn, trả về các lô còn hạn (hết hạn sớm nhất trước) để
     * {@link #debit} dùng tiếp.
     */
    private List<PointBonusLot> expireDueLots(PointWallet wallet, Integer actorUserId) {
        LocalDateTime now = LocalDateTime.now();
        List<PointBonusLot> open = lotRepository
                .findByWalletIdAndRemainingPointsGreaterThanOrderByExpiresAtAscIdAsc(wallet.getId(), 0);
        int expired = 0;
        for (PointBonusLot lot : open) {
            if (lot.getExpiresAt().isAfter(now)) continue;
            expired += lot.getRemainingPoints();
            lot.setRemainingPoints(0);
            lotRepository.save(lot);
        }
        if (expired > 0) {
            wallet.setBonusBalance(wallet.getBonusBalance() - expired);
            walletRepository.save(wallet);
            record(wallet, PointLedgerEntryType.BONUS_EXPIRE, 0, -expired, null, actorUserId, null,
                    "Bonus points expired");
            log.info("Bonus points expired: wallet={}, -{}", wallet.getId(), expired);
        }
        return open.stream().filter(lot -> lot.getRemainingPoints() > 0).toList();
    }

    /** @return lotId → số điểm đã lấy, để ghi {@code point_ledger_lot_use} (huỷ đơn trả đúng lô). */
    private Map<Integer, Integer> consumeLots(List<PointBonusLot> openLots, int bonusUsed) {
        Map<Integer, Integer> uses = new LinkedHashMap<>();
        int left = bonusUsed;
        for (PointBonusLot lot : openLots) {
            if (left == 0) break;
            int take = Math.min(left, lot.getRemainingPoints());
            lot.setRemainingPoints(lot.getRemainingPoints() - take);
            lotRepository.save(lot);
            uses.put(lot.getId(), take);
            left -= take;
        }
        if (left != 0) {
            // Số dư thưởng lệch tổng lô còn hạn — dữ liệu hỏng, dừng hẳn thay vì trừ âm.
            throw new IllegalStateException("Bonus lots do not cover the bonus balance (missing " + left + ").");
        }
        return uses;
    }

    private PointLedgerEntry record(PointWallet wallet, PointLedgerEntryType type, int paidDelta, int bonusDelta,
                                    Integer refId, Integer actorUserId, String idempotencyKey, String note) {
        return ledgerRepository.save(PointLedgerEntry.builder()
                .walletId(wallet.getId())
                .entryType(type)
                .paidDelta(paidDelta)
                .bonusDelta(bonusDelta)
                .paidAfter(wallet.getPaidBalance())
                .bonusAfter(wallet.getBonusBalance())
                .refId(refId)
                .actorUserId(actorUserId)
                .idempotencyKey(scopedKey(idempotencyKey, wallet))
                .note(note)
                .build());
    }

    private void assertOwnerBelongsToRoot(Integer rootId, PointWalletOwnerType ownerType, Integer ownerId) {
        Integer ownerRoot = switch (ownerType) {
            case PARENT -> parentRepository.findById(ownerId)
                    .map(parent -> partnerRepository.findById(parent.getPartnerId())
                            .map(Partner::resolveTenantRootId)
                            .orElse(null))
                    .orElseThrow(() -> new ResourceNotFoundException("Parent not found: #" + ownerId));
            case TEACHER -> teacherRepository.findById(ownerId)
                    .map(teacher -> teacher.getRootTenantId())
                    .orElseThrow(() -> new ResourceNotFoundException("Teacher not found: #" + ownerId));
        };
        if (!Objects.equals(ownerRoot, rootId)) {
            throw new ForbiddenException("This person does not belong to this business.");
        }
    }
}
