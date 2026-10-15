package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.ChargeLine;
import com.moovpark.moovparkbackend.dto.request.PointRequests.ChargeRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.PayTokenRequest;
import com.moovpark.moovparkbackend.dto.request.PointRequests.SetPinRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.AppCatalogItemView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.BonusLotView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.LedgerEntryView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.OrderLineView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.OrderView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PayTokenPreview;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PayTokenView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.PinStatusView;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ItemSoldRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ShiftDayRow;
import com.moovpark.moovparkbackend.dto.response.PointResponses.ShiftSummaryView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointCatalogItem;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointOrder;
import com.moovpark.moovparkbackend.models.PointOrderItem;
import com.moovpark.moovparkbackend.models.PointPayToken;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointTopup;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointBonusLotRepository;
import com.moovpark.moovparkbackend.repositories.PointCatalogItemRepository;
import com.moovpark.moovparkbackend.repositories.PointLedgerEntryRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderItemRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderRepository;
import com.moovpark.moovparkbackend.repositories.PointPayTokenRepository;
import com.moovpark.moovparkbackend.repositories.PointTopupRepository;
import com.moovpark.moovparkbackend.repositories.PointWalletRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.services.TenantClock;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver.Owner;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Redeem;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Trả bằng điểm tại quầy — ví điểm đợt W3 (docs/WALLET_POINTS_PLAN.md §4.2, §3.3, §5.2).
 *
 * <ol>
 *   <li>App xin QR ({@link #issuePayToken}): sống 90 giây, dùng 1 lần, mang trần điểm; trần vượt mức
 *       không-PIN thì phải đúng PIN.</li>
 *   <li>Quầy quét ({@link #resolve}): thấy tên và số điểm dùng được TẠI QUẦY NÀY, không thấy lịch sử ví.</li>
 *   <li>Quầy trừ ({@link #charge}), một transaction: khoá QR → khoá ví (lõi) → trừ → đơn + dòng đơn →
 *       sổ doanh thu. {@code Idempotency-Key} chặn bấm 2 lần.</li>
 *   <li>Huỷ ({@link #voidOrder}): dòng đảo ở sổ điểm (điểm thưởng về đúng lô cũ) và sổ doanh thu.</li>
 * </ol>
 *
 * <p><b>WHY một đơn = một người bán:</b> doanh thu, hoa hồng khu và hoá đơn (Q7) đều theo người bán. Đơn
 * trộn quầy của tổ hợp với quầy khu cho thuê sẽ phải tách dòng sổ doanh thu và luật điểm thưởng theo
 * từng món — ngoài đời mỗi quầy cũng tính tiền riêng.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointRedemptionService {

    /** §4.2: QR sống 90 giây. */
    static final Duration TOKEN_TTL = Duration.ofSeconds(90);
    /** §4.2 bước 6: nhân viên tự huỷ đơn của mình trong 15 phút. */
    static final Duration SELF_VOID_WINDOW = Duration.ofMinutes(15);
    /** Sai PIN liên tiếp tới mức này thì khoá nhập PIN {@link #PIN_LOCK}. */
    static final int MAX_PIN_ATTEMPTS = 5;
    static final Duration PIN_LOCK = Duration.ofMinutes(15);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PointWalletService walletService;
    private final PointProgramService programService;
    private final PointOwnerResolver ownerResolver;
    private final PointsAccessGuard accessGuard;
    private final PointWalletRepository walletRepository;
    private final PointPayTokenRepository tokenRepository;
    private final PointOrderRepository orderRepository;
    private final PointOrderItemRepository orderItemRepository;
    private final PointCatalogItemRepository catalogRepository;
    private final PointLedgerEntryRepository ledgerRepository;
    private final PointBonusLotRepository bonusLotRepository;
    private final PointCardService cardService;
    private final PointTopupRepository topupRepository;
    private final InvoiceRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final com.moovpark.moovparkbackend.repositories.UserRepository userRepository;
    private final RevenueLedgerService revenueLedgerService;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final TenantClock tenantClock;
    private final PointReceiptNumberService receiptNumberService;
    private final PointStockService stockService;
    private final PasswordEncoder passwordEncoder;
    private final EntityManager entityManager;

    // ═════════════════════════════ app ═════════════════════════════

    /**
     * QR trả điểm. Token thô chỉ trả về đúng lần này; DB giữ SHA-256.
     *
     * <p>{@code noRollbackFor}: sai PIN phải GHI số lần sai rồi mới báo lỗi — rollback thì bộ đếm không bao
     * giờ tăng và PIN 4 số dò được trong vài phút.</p>
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public PayTokenView issuePayToken(Owner owner, PayTokenRequest req) {
        PointProgram program = requireOpenProgram(owner.rootId());
        PointWallet wallet = walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(
                        owner.rootId(), owner.type(), owner.id())
                .orElseThrow(() -> new BusinessException("POINT_INSUFFICIENT_BALANCE", "This wallet has no points yet."));
        if (wallet.getStatus() == PointWalletStatus.LOCKED) {
            throw new BusinessException("POINT_WALLET_LOCKED", "This points wallet is locked.");
        }
        if (program.getNoPinLimitPoints() != null && req.maxPoints() > program.getNoPinLimitPoints()) {
            verifyPin(lock(wallet), req.pin());
        }

        String token = randomToken();
        LocalDateTime expiresAt = LocalDateTime.now().plus(TOKEN_TTL);
        tokenRepository.save(PointPayToken.builder()
                .walletId(wallet.getId())
                .tokenHash(sha256(token))
                .maxPoints(req.maxPoints())
                .expiresAt(expiresAt)
                .build());
        return new PayTokenView(token, req.maxPoints(), expiresAt);
    }

    @Transactional(readOnly = true)
    public PinStatusView pinStatus(Owner owner) {
        Integer limit = programService.findOpen(owner.rootId()).map(PointProgram::getNoPinLimitPoints).orElse(null);
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(owner.rootId(), owner.type(), owner.id())
                .map(w -> new PinStatusView(w.getPinHash() != null, limit, lockedUntil(w)))
                .orElse(new PinStatusView(false, limit, null));
    }

    /** Đặt / đổi PIN. Đã có PIN thì phải đúng PIN cũ (cùng bộ đếm sai như lúc xin QR). */
    @Transactional(noRollbackFor = BusinessException.class)
    public PinStatusView setPin(Owner owner, SetPinRequest req) {
        PointProgram program = requireOpenProgram(owner.rootId());
        PointWallet wallet = lock(walletService.getOrCreate(owner.rootId(), owner.type(), owner.id()));
        if (wallet.getPinHash() != null) {
            verifyPin(wallet, req.currentPin());
        }
        wallet.setPinHash(passwordEncoder.encode(req.newPin()));
        wallet.setPinFailedAttempts(0);
        wallet.setPinLockedUntil(null);
        walletRepository.save(wallet);
        return new PinStatusView(true, program.getNoPinLimitPoints(), null);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryView> ledger(Owner owner) {
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(owner.rootId(), owner.type(), owner.id())
                .map(w -> ledgerRepository.findTop50ByWalletIdOrderByIdDesc(w.getId()).stream()
                        .map(e -> new LedgerEntryView(e.getId(), e.getEntryType(), e.getRefId(), e.getPaidDelta(), e.getBonusDelta(),
                                e.getPaidAfter(), e.getBonusAfter(), e.getNote(), e.getCreatedAt()))
                        .toList())
                .orElse(List.of());
    }

    /** Lô điểm thưởng còn hạn của chủ ví, hết hạn sớm nhất trước. */
    @Transactional(readOnly = true)
    public List<BonusLotView> bonusLots(Owner owner) {
        LocalDateTime now = LocalDateTime.now();
        return walletRepository.findByRootPartnerIdAndOwnerTypeAndOwnerId(owner.rootId(), owner.type(), owner.id())
                .map(w -> bonusLotRepository.findLiveLots(w.getId(), now).stream()
                        .map(l -> new BonusLotView(l.getRemainingPoints(), l.getExpiresAt()))
                        .toList())
                .orElse(List.of());
    }

    /** Danh mục để khách xem món PAID và quà REWARD. */
    @Transactional(readOnly = true)
    public List<AppCatalogItemView> catalog(Owner owner) {
        return catalog(owner, null);
    }

    /** @param lang ngôn ngữ app (§7.16) — tên món theo bản dịch; {@code null} = tên gốc */
    @Transactional(readOnly = true)
    public List<AppCatalogItemView> catalog(Owner owner, String lang) {
        if (programService.findOpen(owner.rootId()).isEmpty()) return List.of();
        List<PointCatalogItem> items = catalogRepository.findByRootPartnerIdOrderBySortOrderAscIdAsc(owner.rootId())
                .stream().filter(PointCatalogItem::isActive).toList();
        Map<Integer, Partner> sellers = partnerRepository.findAllById(
                        items.stream().map(PointCatalogItem::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, Function.identity()));
        Partner root = partnerRepository.findById(owner.rootId()).orElse(null);
        // Chi nhánh đổi sang nhượng quyền sau khi đã có món: ẩn món đó, quầy cũng không trừ được nữa.
        return items.stream()
                .filter(i -> root == null || sellers.get(i.getSellerNodeId()) == null
                        || !PointsAccessGuard.isExcludedSeller(root, sellers.get(i.getSellerNodeId())))
                .map(i -> {
            Partner seller = sellers.get(i.getSellerNodeId());
            return new AppCatalogItemView(i.getId(), i.getSellerNodeId(), seller != null ? seller.getName() : null,
                    PointNameTranslations.pick(i.getNameI18n(), i.getName(), lang), i.getCategory(), i.getPricePoints(), i.getImageUrl(),
                    i.getPointType(), i.getSku(), i.getBarcode(), i.isTrackStock(), i.getStockQty(),
                    i.isTrackStock() && i.getStockQty() <= 0, i.getOptionGroups());
        }).toList();
    }

    // ═════════════════════════════ quầy ═════════════════════════════

    /** Quầy quét QR: xem trước, không trừ, không đánh dấu đã dùng. */
    @Transactional(readOnly = true)
    public PayTokenPreview resolve(CallerContext ctx, String rawToken, Integer sellerNodeId) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        Partner seller = requireSeller(ctx, root, sellerNodeId);
        PointProgram program = programService.requireProgram(root.getId());
        PointPayToken token = tokenRepository.findByTokenHash(sha256(rawToken)).orElse(null);
        if (token == null) {
            // W6: không phải QR động → thử thẻ MoovPass của con (QR tĩnh = mã thẻ).
            var card = cardService.findChargeable(root, rawToken, false);
            if (card == null) throw invalidToken();
            PointWallet wallet = card.wallet();
            return new PayTokenPreview(ownerResolver.nameOf(wallet.getOwnerType(), wallet.getOwnerId()),
                    wallet.getOwnerType(), wallet.getPaidBalance(), wallet.getBonusBalance(),
                    card.remainingToday(), null, program.getUnitName(), card.key().displayChildName());
        }
        PointWallet wallet = usableTokenWallet(token, root);
        // Không trừ lô hết hạn ở đây (GET không ghi) — lõi ví trừ lúc charge; số này có thể cao hơn vài điểm
        // thưởng vừa hết hạn tối qua nếu job chưa chạy. Chấp nhận: charge mới là con số thật.
        return new PayTokenPreview(ownerResolver.nameOf(wallet.getOwnerType(), wallet.getOwnerId()),
                wallet.getOwnerType(), wallet.getPaidBalance(), wallet.getBonusBalance(),
                token.getMaxPoints(), token.getExpiresAt(), program.getUnitName(), null);
    }

    /**
     * Trừ điểm. Thứ tự khoá: QR → ví (trong lõi). Mọi đường trừ đều theo thứ tự này nên không khoá chéo.
     *
     * @param requestKey header {@code Idempotency-Key}: cùng khoá ở cùng tổ hợp → trả lại đơn cũ
     */
    @Transactional
    public OrderView charge(CallerContext ctx, Integer actorUserId, String requestKey, ChargeRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.assertPlanAllows(root.getId());
        Partner seller = requireSeller(ctx, root, req.sellerNodeId());
        String key = requireRequestKey(requestKey);
        assertCustomPointsAccess(ctx, req);

        PointPayToken token = tokenRepository.findByTokenHashForUpdate(sha256(req.token())).orElse(null);
        // Card setting is the equivalent lock for a static MoovPass code. Lock token/card before replay lookup so
        // concurrent retries queue on the same payer instrument and can see the order committed by the first call.
        PointCardService.ChargeableCard card = token == null ? cardService.findChargeable(root, req.token(), true) : null;
        if (token == null && card == null) throw invalidToken();

        var replay = orderRepository.findByRootPartnerIdAndRequestKey(root.getId(), key);
        if (replay.isPresent()) {
            PointOrder existing = replay.get();
            if (!existing.getSellerNodeId().equals(seller.getId())) {
                throw new BusinessException("POINT_ORDER_KEY_REUSED", "This request key was already used for another order.");
            }
            log.info("Points charge replayed: order={}, key={}", existing.getId(), key);
            return toViews(List.of(existing)).get(0);
        }

        PointProgram program = programService.requireProgram(root.getId());
        PointWallet wallet = token != null ? usableTokenWallet(token, root) : card.wallet();

        List<PointOrderItem> lines = buildLines(root, seller, req);
        PointType pointType = requireSinglePointType(lines);
        int total = sumLinePoints(lines);
        if (token != null && total > token.getMaxPoints()) {
            throw new BusinessException("POINT_TOKEN_LIMIT",
                    "This QR allows at most %d points — ask the customer for a new one.".formatted(token.getMaxPoints()));
        }
        if (card != null && total > card.remainingToday()) {
            throw new BusinessException("POINT_CARD_LIMIT",
                    "This card can spend %d more points today.".formatted(card.remainingToday()));
        }

        // Đơn lưu trước để dòng sổ điểm mang ref_id = đơn; điểm nạp / thưởng thật cập nhật ngay sau khi trừ.
        PointOrder order = orderRepository.save(PointOrder.builder()
                .rootPartnerId(root.getId())
                .walletId(wallet.getId())
                .sellerNodeId(seller.getId())
                .status(PointOrderStatus.COMPLETED)
                .totalPoints(total)
                .paidPoints(total)
                .bonusPoints(0)
                .pointType(pointType)
                .moneyValue(BigDecimal.ZERO)
                .currencyCode(program.getCurrencyCode())
                .staffUserId(actorUserId)
                .payTokenId(token != null ? token.getId() : null)
                .moovPassKeyId(card != null ? card.key().getId() : null)
                .requestKey(key)
                .note(blankToNull(req.note()))
                .build());

        PointLedgerEntry entry = walletService.redeem(new Redeem(wallet.getId(), total, pointType, order.getId(),
                actorUserId, "order-" + order.getId(), "Đơn #%d tại %s".formatted(order.getId(), seller.getName())));

        order.setPaidPoints(-entry.getPaidDelta());
        order.setBonusPoints(-entry.getBonusDelta());
        order.setMoneyValue(pointType == PointType.PAID
                ? program.getFaceValue().multiply(BigDecimal.valueOf(order.getPaidPoints())) : BigDecimal.ZERO);
        // Kho: khoá món quản kho (id tăng dần) SAU ví, TRƯỚC bộ đếm số biên nhận (plan §5, thứ tự khoá).
        // Hết hàng → BusinessException → rollback cả đơn lẫn dòng sổ điểm vừa trừ ở trên.
        lines.forEach(l -> l.setOrderId(order.getId()));
        List<PointCatalogItem> lowStock = stockService.sale(root.getId(), order.getId(), actorUserId, lines);
        // Counter row is the final lock in the transaction.
        order.setReceiptNo(receiptNumberService.next(root.getId(), pointType == PointType.REWARD ? 'G' : 'S'));
        orderRepository.save(order);
        orderItemRepository.saveAll(lines);

        if (token != null) {
            token.setUsedAt(LocalDateTime.now());
            tokenRepository.save(token);
        }

        // §3.3 luật 5: doanh thu ghi lúc tiêu, cho đúng người bán; phần thưởng = 0 nên không ghi.
        revenueLedgerService.recordPointRedemption(order);
        notifySpent(order, seller, wallet.getId(), program.getUnitName());
        stockService.notifyLowStock(lowStock);

        log.info("Points charged: order={}, wallet={}, seller={}, {} points ({} paid + {} bonus), money={} {}, by user={}",
                order.getId(), wallet.getId(), seller.getId(), total, order.getPaidPoints(), order.getBonusPoints(),
                order.getMoneyValue(), order.getCurrencyCode(), actorUserId);
        return toViews(List.of(order)).get(0);
    }

    /**
     * Huỷ đơn (§4.2 bước 6, §5.2).
     * <ul>
     *   <li>Chủ tổ hợp, kế toán gắn tổ hợp: mọi đơn, mọi lúc (hoàn cho khách).</li>
     *   <li>Chủ khu: đơn của khu mình, trong 15 phút.</li>
     *   <li>Lễ tân: đơn CHÍNH MÌNH tạo, trong 15 phút — chặn kiểu "giao hàng rồi huỷ đơn".</li>
     * </ul>
     * Huỷ lại đơn đã huỷ: trả đơn, không đảo lần hai.
     */
    @Transactional
    public OrderView voidOrder(CallerContext ctx, Integer actorUserId, Integer orderId, String reason) {
        return doVoid(ctx, actorUserId, orderId, reason, false);
    }

    /**
     * Huỷ đơn do quản lý DUYỆT yêu cầu (đơn quá 15 phút). Bỏ qua {@link #assertMayVoid} vì quyền đã được
     * {@code PointVoidRequestService} kiểm theo phạm vi người duyệt (chủ / kế toán: mọi đơn; chủ khu: đơn khu mình).
     * Package-private: chỉ service yêu cầu huỷ được gọi, không lộ ra controller.
     */
    @Transactional
    OrderView voidOrderApproved(CallerContext approver, Integer approverUserId, Integer orderId, String reason) {
        return doVoid(approver, approverUserId, orderId, reason, true);
    }

    private OrderView doVoid(CallerContext ctx, Integer actorUserId, Integer orderId, String reason, boolean approved) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointOrder order = orderRepository.findByIdForUpdate(orderId)
                .filter(o -> o.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point order not found: #" + orderId));
        if (order.getStatus() == PointOrderStatus.VOIDED) {
            return toViews(List.of(order)).get(0);
        }
        if (PointMoovPassPayService.isMoovPassTopUp(order)) {
            throw new BusinessException("POINT_ORDER_NOT_VOIDABLE",
                    "This order paid for MoovPass sessions that are already on the card — it cannot be voided here.");
        }
        if (!approved) assertMayVoid(ctx, actorUserId, order);

        PointLedgerEntry redeem = ledgerRepository.findFirstByWalletIdAndEntryTypeAndRefId(
                        order.getWalletId(), PointLedgerEntryType.REDEEM, order.getId())
                .orElseThrow(() -> new IllegalStateException("Point order #" + orderId + " has no REDEEM entry."));
        walletService.voidRedeem(redeem.getId(), actorUserId, "void-order-" + order.getId(),
                "Huỷ đơn #%d: %s".formatted(order.getId(), reason));
        // Hoàn kho cùng transaction với hoàn điểm: huỷ xong mà kho không về thì tồn kho lệch vĩnh viễn.
        // Khoá theo thứ tự đơn → ví → món, khớp luồng charge (token → ví → món) nên không khoá chéo.
        stockService.returnForVoid(root.getId(), order.getId(), actorUserId,
                orderItemRepository.findByOrderIdInOrderByIdAsc(List.of(order.getId())));
        if (order.getMoneyValue().signum() > 0) {
            revenueLedgerService.recordPointRedemptionReversal(order.getId(), reason);
        }

        order.setStatus(PointOrderStatus.VOIDED);
        order.setVoidedAt(LocalDateTime.now());
        order.setVoidedByUserId(actorUserId);
        order.setVoidReason(reason);
        orderRepository.save(order);
        log.info("Points order voided: order={}, by user={}, reason={}", order.getId(), actorUserId, reason);
        notifyVoided(order, programService.findOpen(root.getId()).map(PointProgram::getUnitName).orElse(""));
        return toViews(List.of(order)).get(0);
    }

    /** Chốt ca của người đang đăng nhập trong một ngày: đơn đã trừ + tiền nạp đã thu tại quầy (đối chiếu két). */
    @Transactional(readOnly = true)
    public ShiftSummaryView shiftSummary(CallerContext ctx, Integer actorUserId, LocalDate date) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        LocalDateTime from = tenantClock.toServer(root.getId(), date.atStartOfDay());
        LocalDateTime to = tenantClock.toServer(root.getId(), date.plusDays(1).atStartOfDay()).minusNanos(1);
        List<PointOrder> orders = orderRepository
                .findByStaffUserIdAndRootPartnerIdAndCreatedAtBetweenOrderByCreatedAtDesc(actorUserId, root.getId(), from, to);
        List<PointOrder> done = orders.stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();

        List<PointTopup> topups = topupRepository.findByCreatedByUserIdAndRootPartnerIdAndChannelAndStatusAndPaidAtBetween(
                actorUserId, root.getId(), PointTopupChannel.COUNTER, PointTopupStatus.PAID, from, to);
        Map<Integer, InvoicePaymentMethod> methods = topups.isEmpty() ? Map.of()
                : invoiceRepository.findByPointTopupIdIn(topups.stream().map(PointTopup::getId).toList()).stream()
                        .filter(i -> i.getPaymentMethod() != null)
                        .collect(Collectors.toMap(Invoice::getPointTopupId, Invoice::getPaymentMethod, (a, b) -> a));
        BigDecimal cash = sumTopups(topups, methods, InvoicePaymentMethod.CASH);
        BigDecimal transfer = sumTopups(topups, methods, InvoicePaymentMethod.BANK_TRANSFER);

        String currency = programService.findOpen(root.getId()).map(PointProgram::getCurrencyCode)
                .orElse(done.isEmpty() ? null : done.get(0).getCurrencyCode());
        List<PointOrderItem> doneLines = done.isEmpty() ? List.of()
                : orderItemRepository.findByOrderIdInOrderByIdAsc(done.stream().map(PointOrder::getId).toList());
        // `orders` đang mới trước: đơn đầu ca là phần tử cuối, đơn gần nhất là phần tử đầu.
        return new ShiftSummaryView(date, done.size(), orders.size() - done.size(),
                done.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                done.stream().mapToInt(PointOrder::getPaidPoints).sum(),
                done.stream().mapToInt(PointOrder::getBonusPoints).sum(),
                done.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add),
                topups.size(), cash, transfer, currency, toViews(orders),
                orders.isEmpty() ? null : tenantClock.toLocal(root.getId(), orders.get(orders.size() - 1).getCreatedAt()),
                orders.isEmpty() ? null : tenantClock.toLocal(root.getId(), orders.get(0).getCreatedAt()),
                aggregateItems(doneLines));
    }

    /**
     * Lịch sử ca của người đang đăng nhập: mỗi ngày có hoạt động một dòng, mới trước. Chỉ đọc đơn và lần nạp của chính
     * mình ({@code staffUserId} / {@code createdByUserId}), nên thu ngân xem được mà không lộ việc của người khác.
     */
    @Transactional(readOnly = true)
    public List<ShiftDayRow> shiftHistory(CallerContext ctx, Integer actorUserId, int days) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        LocalDate today = tenantClock.today(root.getId());
        LocalDateTime from = tenantClock.toServer(root.getId(),
                today.minusDays(Math.min(Math.max(days, 1), 90) - 1L).atStartOfDay());
        LocalDateTime to = tenantClock.toServer(root.getId(), today.plusDays(1).atStartOfDay()).minusNanos(1);
        Map<LocalDate, List<PointOrder>> ordersByDay = orderRepository
                .findByStaffUserIdAndRootPartnerIdAndCreatedAtBetweenOrderByCreatedAtDesc(actorUserId, root.getId(), from, to)
                .stream().collect(Collectors.groupingBy(o -> tenantClock.toLocal(root.getId(), o.getCreatedAt()).toLocalDate()));
        Map<LocalDate, List<PointTopup>> topupsByDay = topupRepository
                .findByCreatedByUserIdAndRootPartnerIdAndChannelAndStatusAndPaidAtBetween(actorUserId, root.getId(),
                        PointTopupChannel.COUNTER, PointTopupStatus.PAID, from, to)
                .stream().collect(Collectors.groupingBy(t -> tenantClock.toLocal(root.getId(), t.getPaidAt()).toLocalDate()));
        java.util.TreeSet<LocalDate> dates = new java.util.TreeSet<>(java.util.Comparator.reverseOrder());
        dates.addAll(ordersByDay.keySet());
        dates.addAll(topupsByDay.keySet());
        return dates.stream().map(d -> {
            List<PointOrder> all = ordersByDay.getOrDefault(d, List.of());
            List<PointOrder> done = all.stream().filter(o -> o.getStatus() == PointOrderStatus.COMPLETED).toList();
            List<PointTopup> tops = topupsByDay.getOrDefault(d, List.of());
            return new ShiftDayRow(d, done.size(), all.size() - done.size(),
                    done.stream().mapToInt(PointOrder::getTotalPoints).sum(),
                    done.stream().map(PointOrder::getMoneyValue).reduce(BigDecimal.ZERO, BigDecimal::add),
                    tops.size(),
                    tops.stream().map(PointTopup::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        }).toList();
    }

    /** Gộp dòng đơn theo món (hoặc theo tên với dòng "nhập số điểm"), bán nhiều điểm nhất trước. */
    static List<ItemSoldRow> aggregateItems(List<PointOrderItem> lines) {
        Map<String, int[]> totals = new java.util.LinkedHashMap<>();
        Map<String, Integer> ids = new java.util.HashMap<>();
        Map<String, String> names = new java.util.HashMap<>();
        for (PointOrderItem l : lines) {
            String key = l.getItemId() != null ? "i" + l.getItemId() : "n" + l.getNameSnapshot();
            int[] t = totals.computeIfAbsent(key, k -> new int[2]);
            t[0] += l.getQuantity();
            t[1] += l.getUnitPoints() * l.getQuantity();
            ids.put(key, l.getItemId());
            names.put(key, l.getNameSnapshot());
        }
        return totals.entrySet().stream()
                .map(e -> new ItemSoldRow(ids.get(e.getKey()), names.get(e.getKey()), e.getValue()[0], e.getValue()[1]))
                .sorted(java.util.Comparator.comparingInt(ItemSoldRow::points).reversed())
                .toList();
    }

    // ═════════════════════════════ helpers ═════════════════════════════

    /**
     * Luật 11 (Q9): ai trừ điểm cho người bán nào. Chủ tổ hợp và lễ tân gắn tổ hợp: mọi quầy trong tổ hợp.
     * Chủ khu và lễ tân gắn khu: chỉ quầy của khu mình — cùng luật phạm vi node với quét thẻ MoovPass. Thu ngân
     * (CASHIER, V42) cùng phạm vi với lễ tân nhưng chỉ có trừ điểm / huỷ đơn của mình. Kế
     * toán, quét cổng, học vụ...: không trừ điểm.
     */
    private Partner requireSeller(CallerContext ctx, Partner root, Integer sellerNodeId) {
        Partner seller = root.getId().equals(sellerNodeId) ? root
                : partnerRepository.findById(sellerNodeId)
                        .filter(p -> root.getId().equals(p.getParentId()))
                        .orElseThrow(() -> new ResourceNotFoundException("Counter not found: #" + sellerNodeId));
        accessGuard.requireAllowedSeller(root, seller);
        boolean counterStaff = ctx.role() == StaffRole.RECEPTION || ctx.role() == StaffRole.CASHIER
                || ctx.role() == StaffRole.ACCOUNTANT;
        boolean allowed = switch (ctx.persona()) {
            case ROOT_OWNER -> true;
            case ROOT_STAFF -> counterStaff;
            case BRANCH_OWNER -> ctx.partnerId().equals(seller.getId());
            case BRANCH_STAFF -> (ctx.role() == StaffRole.RECEPTION || ctx.role() == StaffRole.CASHIER)
                    && ctx.partnerId().equals(seller.getId());
            default -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You cannot take points at this counter.");
        }
        return seller;
    }

    private static void assertMayVoid(CallerContext ctx, Integer actorUserId, PointOrder order) {
        boolean anytime = ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
        if (anytime) return;
        boolean fresh = order.getCreatedAt() != null
                && order.getCreatedAt().isAfter(LocalDateTime.now().minus(SELF_VOID_WINDOW));
        boolean zoneOwner = ctx.isBranchOwner() && ctx.partnerId().equals(order.getSellerNodeId());
        boolean ownOrder = (ctx.role() == StaffRole.RECEPTION || ctx.role() == StaffRole.CASHIER)
                && Objects.equals(order.getStaffUserId(), actorUserId);
        if ((zoneOwner || ownOrder) && fresh) return;
        throw new ForbiddenException(fresh
                ? "You can only void your own orders."
                : "Orders older than 15 minutes can only be refunded by the complex owner or accountant.");
    }

    /** QR phải còn hạn, chưa dùng, của ví ở chính tổ hợp này; ví không khoá. */
    private PointWallet usableTokenWallet(PointPayToken token, Partner root) {
        if (token.getUsedAt() != null) {
            throw new BusinessException("POINT_TOKEN_USED", "This QR has already been used — ask the customer for a new one.");
        }
        if (!token.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BusinessException("POINT_TOKEN_EXPIRED", "This QR has expired — ask the customer for a new one.");
        }
        PointWallet wallet = walletRepository.findById(token.getWalletId()).orElseThrow(PointRedemptionService::invalidToken);
        if (!wallet.getRootPartnerId().equals(root.getId())) {
            // QR của tổ hợp khác: nói như QR không tồn tại, không lộ ví ngoài tenant.
            throw invalidToken();
        }
        if (wallet.getStatus() == PointWalletStatus.LOCKED) {
            throw new BusinessException("POINT_WALLET_LOCKED", "This points wallet is locked.");
        }
        return wallet;
    }

    /**
     * Món phải đang bán, thuộc tổ hợp và đúng quầy. Khu vừa chuyển sang cho thuê không được bán quà REWARD cũ.
     */
    private List<PointOrderItem> buildLines(Partner root, Partner seller, ChargeRequest req) {
        List<PointOrderItem> lines = new ArrayList<>();
        List<ChargeLine> items = req.items() != null ? req.items() : List.of();
        if (!items.isEmpty()) {
            Map<Integer, PointCatalogItem> catalog = catalogRepository.findAllById(
                            items.stream().map(ChargeLine::itemId).distinct().toList()).stream()
                    .collect(Collectors.toMap(PointCatalogItem::getId, Function.identity()));
            for (ChargeLine line : items) {
                PointCatalogItem item = catalog.get(line.itemId());
                if (item == null || !item.isActive() || !item.getRootPartnerId().equals(root.getId())
                        || !item.getSellerNodeId().equals(seller.getId())) {
                    throw new BusinessException("POINT_ITEM_NOT_AT_COUNTER",
                            "Item #%d is not sold at this counter.".formatted(line.itemId()));
                }
                if (isLeased(seller) && item.getPointType() == PointType.REWARD) {
                    throw new BusinessException("POINT_ITEM_NOT_AT_COUNTER",
                            "Reward items are not available at partner-operated counters.");
                }
                // Điểm dòng = giá gốc + điểm cộng của size / topping, do MÁY CHỦ tính từ option_groups.
                PointOptionResolver.Resolved options =
                        PointOptionResolver.resolve(item.getName(), item.getOptionGroups(), line.options());
                int unitPoints;
                try {
                    unitPoints = Math.addExact(item.getPricePoints(), options.extraPoints());
                } catch (ArithmeticException ex) {
                    throw new BusinessException("POINT_AMOUNT_TOO_LARGE", "The points total is too large.");
                }
                lines.add(PointOrderItem.builder()
                        .itemId(item.getId())
                        .nameSnapshot(item.getName())
                        .unitPoints(unitPoints)
                        .quantity(line.quantity())
                        .pointType(item.getPointType())
                        .vatRateSnapshot(item.getVatRate())
                        .optionsSnapshot(options.snapshot())
                        .note(blankToNull(line.note()))
                        .build());
            }
        }
        if (req.customPoints() != null) {
            lines.add(PointOrderItem.builder()
                    .nameSnapshot(req.note() != null && !req.note().isBlank() ? truncate(req.note().trim(), 160) : "Nhập số điểm")
                    .unitPoints(req.customPoints())
                    .quantity(1)
                    .pointType(PointType.PAID)
                    .build());
        }
        if (lines.isEmpty()) {
            throw new BusinessException("POINT_ORDER_EMPTY", "Pick at least one item or enter the points to take.");
        }
        return lines;
    }

    private static int linePoints(PointOrderItem line) {
        try {
            return Math.multiplyExact(line.getUnitPoints(), line.getQuantity());
        } catch (ArithmeticException ex) {
            throw new BusinessException("POINT_AMOUNT_TOO_LARGE", "The points total is too large.");
        }
    }

    private static int sumLinePoints(List<PointOrderItem> lines) {
        try {
            int total = 0;
            for (PointOrderItem line : lines) {
                total = Math.addExact(total, linePoints(line));
            }
            return total;
        } catch (ArithmeticException ex) {
            throw new BusinessException("POINT_AMOUNT_TOO_LARGE", "The points total is too large.");
        }
    }

    private static PointType requireSinglePointType(List<PointOrderItem> lines) {
        PointType type = lines.get(0).getPointType();
        if (lines.stream().anyMatch(line -> line.getPointType() != type)) {
            throw new BusinessException("POINT_MIXED_CART",
                    "Paid-point items and reward gifts cannot be in the same order.");
        }
        return type;
    }

    private static boolean isLeased(Partner seller) {
        return seller.getParentId() != null && seller.getOperatedBy() == OperatedBy.THIRD_PARTY;
    }

    private static void assertCustomPointsAccess(CallerContext ctx, ChargeRequest req) {
        boolean custom = req.customPoints() != null;
        boolean accountant = ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT;
        if (!custom) {
            if (accountant) throw new ForbiddenException("Accountants may only enter a custom points charge.");
            return;
        }
        if (req.items() != null && !req.items().isEmpty()) {
            throw new BusinessException("POINT_CUSTOM_MIXED", "A custom points charge cannot include catalog items.");
        }
        if (req.note() == null || req.note().isBlank()) {
            throw new BusinessException("POINT_CUSTOM_REASON_REQUIRED", "Enter a reason for a custom points charge.");
        }
        boolean allowed = ctx.isRootOwner() || ctx.isBranchOwner() || accountant
                || ctx.role() == StaffRole.RECEPTION;
        if (!allowed) throw new ForbiddenException("You cannot enter a custom points charge.");
    }

    private PointProgram requireOpenProgram(Integer rootId) {
        return programService.findOpen(rootId).orElseThrow(() ->
                new BusinessException("POINT_PROGRAM_DISABLED", "The points program is turned off."));
    }

    /** Khoá dòng ví (đọc lại từ DB) trước khi sửa bộ đếm PIN — xem WHY ở {@code PointWalletService}. */
    private PointWallet lock(PointWallet wallet) {
        entityManager.refresh(wallet, LockModeType.PESSIMISTIC_WRITE);
        return wallet;
    }

    private void verifyPin(PointWallet wallet, String pin) {
        LocalDateTime now = LocalDateTime.now();
        if (wallet.getPinLockedUntil() != null && wallet.getPinLockedUntil().isAfter(now)) {
            throw new BusinessException("POINT_PIN_LOCKED", "Too many wrong PINs. Try again later.");
        }
        if (wallet.getPinHash() == null) {
            throw new BusinessException("POINT_PIN_NOT_SET", "Set a payment PIN first.");
        }
        if (pin != null && passwordEncoder.matches(pin, wallet.getPinHash())) {
            if (wallet.getPinFailedAttempts() != 0 || wallet.getPinLockedUntil() != null) {
                wallet.setPinFailedAttempts(0);
                wallet.setPinLockedUntil(null);
                walletRepository.save(wallet);
            }
            return;
        }
        int failed = wallet.getPinFailedAttempts() + 1;
        if (failed >= MAX_PIN_ATTEMPTS) {
            wallet.setPinFailedAttempts(0);
            wallet.setPinLockedUntil(now.plus(PIN_LOCK));
        } else {
            wallet.setPinFailedAttempts(failed);
        }
        walletRepository.save(wallet);
        log.warn("Points PIN rejected: wallet={}, attempts={}", wallet.getId(), failed);
        throw new BusinessException("POINT_PIN_INVALID", "Wrong PIN.");
    }

    private static LocalDateTime lockedUntil(PointWallet w) {
        return w.getPinLockedUntil() != null && w.getPinLockedUntil().isAfter(LocalDateTime.now())
                ? w.getPinLockedUntil() : null;
    }

    private static String requireRequestKey(String key) {
        if (key == null || key.isBlank()) {
            throw new BusinessException("POINT_REQUEST_KEY_REQUIRED", "The Idempotency-Key header is required.");
        }
        String k = key.trim();
        if (k.length() > 64) {
            throw new BusinessException("POINT_REQUEST_KEY_TOO_LONG", "The Idempotency-Key can be at most 64 characters.");
        }
        return k;
    }

    private static BusinessException invalidToken() {
        return new BusinessException("POINT_TOKEN_INVALID", "This QR is not valid here.");
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 hex của token thô — dạng lưu trong {@code point_pay_tokens.token_hash}. */
    public static String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(raw.trim().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static BigDecimal sumTopups(List<PointTopup> topups, Map<Integer, InvoicePaymentMethod> methods,
                                        InvoicePaymentMethod method) {
        return topups.stream().filter(t -> methods.get(t.getId()) == method)
                .map(PointTopup::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * "Đơn #N đã huỷ, hoàn M điểm — số dư Y" (W5b). Khách đã nhận push lúc trừ; huỷ mà im lặng thì khách thấy số dư
     * nhảy mà không biết vì sao. Nuốt mọi lỗi như {@link #notifySpent}.
     */
    private void notifyVoided(PointOrder order, String unit) {
        try {
            PointWallet wallet = walletRepository.findById(order.getWalletId()).orElseThrow();
            Integer userId = ownerResolver.userIdOf(wallet.getOwnerType(), wallet.getOwnerId());
            if (userId == null) return;
            String lang = tenantLanguageService.uiLangFor(order.getRootPartnerId());
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_VOIDED_TITLE);
            String body = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_VOIDED_BODY,
                    order.getId(), order.getTotalPoints(), unit,
                    balanceFor(order, wallet), unit);
            switch (wallet.getOwnerType()) {
                case PARENT -> notificationService.notifyParentUser(order.getRootPartnerId(), userId, title, body, null);
                case TEACHER -> notificationService.notifyTeacherUser(order.getRootPartnerId(), userId, title, body, null);
            }
        } catch (Exception ex) {
            log.warn("Could not notify the owner of voided point order {}: {}", order.getId(), ex.getMessage());
        }
    }

    /** "Đã trừ N điểm tại X — còn Y". Nuốt mọi lỗi: điểm đã trừ xong, push hỏng không được rollback. */
    private void notifySpent(PointOrder order, Partner seller, Integer walletId, String unit) {
        try {
            PointWallet wallet = walletRepository.findById(walletId).orElseThrow();
            Integer userId = ownerResolver.userIdOf(wallet.getOwnerType(), wallet.getOwnerId());
            if (userId == null) return;
            String lang = tenantLanguageService.uiLangFor(order.getRootPartnerId());
            String title = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_SPENT_TITLE);
            String body = ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.POINTS_SPENT_BODY,
                    order.getTotalPoints(), unit, seller.getName(),
                    balanceFor(order, wallet), unit);
            switch (wallet.getOwnerType()) {
                case PARENT -> notificationService.notifyParentUser(order.getRootPartnerId(), userId, title, body, null);
                case TEACHER -> notificationService.notifyTeacherUser(order.getRootPartnerId(), userId, title, body, null);
            }
        } catch (Exception ex) {
            log.warn("Could not notify the owner of point order {}: {}", order.getId(), ex.getMessage());
        }
    }

    /** Package-private: PointAdminService dựng cùng view cho màn quản lý. */
    List<OrderView> toViews(List<PointOrder> orders) {
        if (orders.isEmpty()) return List.of();
        Map<Integer, List<PointOrderItem>> lines = orderItemRepository.findByOrderIdInOrderByIdAsc(
                        orders.stream().map(PointOrder::getId).toList()).stream()
                .collect(Collectors.groupingBy(PointOrderItem::getOrderId));
        Map<Integer, String> sellers = partnerRepository.findAllById(
                        orders.stream().map(PointOrder::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p.getName() != null ? p.getName() : ""));
        Map<Integer, PointWallet> wallets = walletRepository.findAllById(
                        orders.stream().map(PointOrder::getWalletId).distinct().toList()).stream()
                .collect(Collectors.toMap(PointWallet::getId, Function.identity()));
        ownerResolver.prefetchOwners(wallets.values());
        Map<Integer, String> staffNames = userRepository.findAllById(
                        orders.stream().map(PointOrder::getStaffUserId).distinct().toList()).stream()
                .collect(Collectors.toMap(com.moovpark.moovparkbackend.models.User::getId,
                        u -> u.getFullName() != null ? u.getFullName() : u.getUsername()));
        return orders.stream().map(o -> {
            PointWallet w = wallets.get(o.getWalletId());
            return new OrderView(o.getId(), o.getReceiptNo(), o.getSellerNodeId(), sellers.get(o.getSellerNodeId()), o.getStatus(),
                    o.getTotalPoints(), o.getPaidPoints(), o.getBonusPoints(), o.getPointType(), o.getMoneyValue(), o.getCurrencyCode(),
                    w != null ? ownerResolver.nameOf(w.getOwnerType(), w.getOwnerId()) : null,
                    o.getStaffUserId(),
                    lines.getOrDefault(o.getId(), List.of()).stream()
                            .map(l -> new OrderLineView(l.getItemId(), l.getNameSnapshot(), l.getUnitPoints(),
                                    l.getQuantity(), l.getPointType(), l.getOptionsSnapshot(), l.getNote()))
                            .toList(),
                    o.getNote(), o.getCreatedAt(), o.getVoidedAt(), o.getVoidReason(),
                    staffNames.get(o.getStaffUserId()));
        }).toList();
    }

    private static int balanceFor(PointOrder order, PointWallet wallet) {
        return order.getPointType() == PointType.REWARD ? wallet.getBonusBalance() : wallet.getPaidBalance();
    }
}
