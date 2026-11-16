package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointLedgerEntry;
import com.moovpark.moovparkbackend.models.PointOrder;
import com.moovpark.moovparkbackend.models.PointOrderItem;
import com.moovpark.moovparkbackend.models.PointProgram;
import com.moovpark.moovparkbackend.models.PointWallet;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderItemRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderRepository;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.points.PointOwnerResolver.Owner;
import com.moovpark.moovparkbackend.services.points.PointWalletService.Redeem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Trả yêu cầu nạp buổi MoovPass bằng điểm (W6, docs/WALLET_POINTS_PLAN.md §7.12) — đường thứ ba bên cạnh cổng và
 * chuyển khoản, cho yêu cầu đã được trung tâm DUYỆT (số buổi + giá đã chốt).
 *
 * <ul>
 *   <li><b>Chỉ điểm nạp</b> (thưởng = 0): điểm thưởng không có tiền đứng sau, còn nạp buổi là doanh thu học phí
 *       thật của trung tâm / khu. Số điểm = giá ÷ mệnh giá, làm tròn LÊN (phần lẻ ≤ 1 điểm thuộc về người bán).</li>
 *   <li><b>Doanh thu đã ghi lúc nạp điểm</b> (§7.17): dòng {@code MOOVPASS_TOPUP} của người bán vẫn ghi để đối soát với
 *       khu, kèm dòng bù âm {@code POINT_SPEND_OFFSET} ở root; người giữ tiền = root. Chứng từ phương thức {@code POINTS}
 *       không tính doanh thu / phí nền tảng lần hai ({@code InvoiceRepository.findConfirmedInRange} loại nó). KHÔNG ghi
 *       thêm {@code POINT_REDEMPTION}.</li>
 *   <li>Vẫn tạo một đơn điểm (gắn {@code moov_pass_topup_request_id}) để sổ điểm, lịch sử và bảng kê có dòng này;
 *       đơn này không huỷ ở quầy được vì buổi đã cộng vào thẻ.</li>
 * </ul>
 *
 * <p>Thứ tự khoá: yêu cầu nạp buổi → thẻ → ví (lõi) — cùng chiều với webhook nạp buổi (intent → yêu cầu).
 * Đọc lại request đã khoá vì bước kiểm sở hữu đã đưa bản chưa khoá vào persistence context.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointMoovPassPayService {

    private final MoovPassTopUpRequestRepository requestRepository;
    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final PointOrderRepository orderRepository;
    private final PointOrderItemRepository orderItemRepository;
    private final InvoiceRepository invoiceRepository;
    private final PointWalletService walletService;
    private final PointProgramService programService;
    private final PointsAccessGuard accessGuard;
    private final RevenueLedgerService revenueLedgerService;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final PointReceiptNumberService receiptNumberService;
    private final jakarta.persistence.EntityManager entityManager;

    public record PayResult(Integer requestId, int sessions, int pointsSpent, int paidBalanceAfter) {}

    /** Số điểm cần để trả một yêu cầu đã duyệt — app hiện trước khi bấm. */
    @Transactional(readOnly = true)
    public int quotePoints(Owner owner, Integer requestId) {
        MoovPassTopUpRequest request = ownedRequest(owner, requestId);
        // WHY: giá chốt (totalAmount) chỉ có sau khi trung tâm duyệt — báo giá trước đó từng NPE → 500.
        if (request.getStatus() != MoovPassTopUpRequestStatus.APPROVED || request.getTotalAmount() == null) {
            throw new BusinessException("POINT_MP_TOPUP_NOT_PAYABLE",
                    "This top-up request is not approved yet or has already been paid.");
        }
        PointProgram program = requireProgramFor(request, owner);
        return pointsFor(request.getTotalAmount(), program);
    }

    @Transactional
    public PayResult pay(Owner owner, Integer requestId) {
        ownedRequest(owner, requestId);
        MoovPassTopUpRequest request = requestRepository.findByIdForUpdate(requestId).orElseThrow();
        entityManager.refresh(request,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (!Objects.equals(request.getParentId(),owner.id())) {
            throw new ResourceNotFoundException("Top-up request not found: #"+requestId);
        }
        if (request.getStatus() != MoovPassTopUpRequestStatus.APPROVED) {
            throw new BusinessException("POINT_MP_TOPUP_NOT_PAYABLE",
                    "This top-up request is not approved yet or has already been paid.");
        }
        PointProgram program = requireProgramFor(request, owner);
        Partner root = partnerRepository.findById(owner.rootId()).orElseThrow();
        Partner seller = partnerRepository.findById(request.getPartnerId()).orElseThrow();
        accessGuard.requireAllowedSeller(root, seller);
        MoovPassKey key = keyRepository.findByIdForUpdate(request.getMoovPassKeyId())
                .orElseThrow(() -> new ResourceNotFoundException("MoovPass card not found: #" + request.getMoovPassKeyId()));
        int sessions = request.getApprovedSessions() != null ? request.getApprovedSessions() : 0;
        if (sessions <= 0) {
            throw new BusinessException("POINT_MP_TOPUP_NOT_PAYABLE", "This top-up request has no approved sessions.");
        }

        int points = pointsFor(request.getTotalAmount(), program);
        PointWallet wallet = walletService.getOrCreate(owner.rootId(), PointWalletOwnerType.PARENT, owner.id());
        String label = "Nạp %d buổi MoovPass%s".formatted(sessions,
                key.displayChildName() != null ? " — " + key.displayChildName() : "");

        PointOrder order = orderRepository.save(PointOrder.builder()
                .rootPartnerId(root.getId())
                .walletId(wallet.getId())
                .sellerNodeId(seller.getId())
                .status(PointOrderStatus.COMPLETED)
                .totalPoints(points)
                .paidPoints(points)
                .bonusPoints(0)
                .pointType(PointType.PAID)
                .moneyValue(BigDecimal.ZERO)
                .currencyCode(program.getCurrencyCode())
                // Customer-created app order: attribute to approver (or seller owner for legacy rows), never parent user.
                .staffUserId(request.getApprovedBy() != null ? request.getApprovedBy() : seller.getUserId())
                .moovPassTopUpRequestId(request.getId())
                .requestKey("mp-topup-" + request.getId())
                .note(label)
                .build());

        // maxBonusPoints = 0: chỉ điểm nạp. Thiếu điểm nạp → lõi ví báo POINT_INSUFFICIENT_BALANCE, rollback cả đơn.
        PointLedgerEntry entry = walletService.redeem(new Redeem(wallet.getId(), points, PointType.PAID, order.getId(),
                owner.userId(), "order-" + order.getId(), "Đơn #%d: %s".formatted(order.getId(), label)));
        order.setPaidPoints(-entry.getPaidDelta());
        order.setMoneyValue(program.getFaceValue().multiply(BigDecimal.valueOf(order.getPaidPoints())));
        order.setReceiptNo(receiptNumberService.next(root.getId(), 'S'));
        orderRepository.save(order);
        orderItemRepository.save(PointOrderItem.builder()
                .orderId(order.getId())
                .nameSnapshot(label)
                .unitPoints(points)
                .quantity(1)
                .pointType(PointType.PAID)
                .build());

        key.addSessions(sessions);
        keyRepository.save(key);
        sessionLedgerService.recordPurchase(key, sessions, "TOPUP_POINTS", request.getId(), null, request.getTotalAmount(), request.getCurrencyCode());
        String note = "Phụ huynh trả %d buổi bằng %d điểm (đơn điểm #%d, yêu cầu #%d)"
                .formatted(sessions, points, order.getId(), request.getId());
        // L5: tiền nạp điểm nằm ở root → người giữ tiền của khoản này là root.
        revenueLedgerService.recordMoovPassPaidWithPoints(key, request.getTotalAmount(), note, root.getId(), request.getCurrencyCode());
        LocalDateTime now = LocalDateTime.now();
        invoiceRepository.save(Invoice.builder()
                .moovPassKeyId(key.getId())
                .currencyCode(CurrencyResolver.snapshotCode(request.getCurrencyCode()))
                .partnerId(key.getPartnerId())
                .custodianNodeId(root.getId())
                .amount(request.getTotalAmount())
                .note(note)
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(now)
                .createdAt(now)
                .paymentMethod(InvoicePaymentMethod.POINTS)
                .paymentReference("point-order-" + order.getId())
                .invoiceRequested(false)
                .build());

        request.setStatus(MoovPassTopUpRequestStatus.PAID);
        request.setPaidAt(now);
        requestRepository.save(request);

        log.info("MoovPass top-up paid with points: request={}, key={}, +{} sessions, {} points, order={}, wallet={}",
                request.getId(), key.getId(), sessions, points, order.getId(), wallet.getId());
        return new PayResult(request.getId(), sessions, points, entry.getPaidAfter());
    }

    // ───────────────────────────── helpers ─────────────────────────────

    private MoovPassTopUpRequest ownedRequest(Owner owner, Integer requestId) {
        if (owner.type() != PointWalletOwnerType.PARENT) {
            throw new ForbiddenException("MoovPass top-ups belong to parents.");
        }
        MoovPassTopUpRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up request not found: #" + requestId));
        if (!Objects.equals(request.getParentId(), owner.id())) {
            throw new ResourceNotFoundException("Top-up request not found: #" + requestId);
        }
        return request;
    }

    /** Chương trình điểm của cây chứa yêu cầu — phải trùng cây của ví phụ huynh. */
    private PointProgram requireProgramFor(MoovPassTopUpRequest request, Owner owner) {
        Integer requestRoot = partnerRepository.findById(request.getPartnerId())
                .map(Partner::resolveTenantRootId).orElse(null);
        if (!owner.rootId().equals(requestRoot)) {
            throw new BusinessException("POINT_MP_TOPUP_NOT_PAYABLE", "This card belongs to another venue's wallet.");
        }
        PointProgram program = programService.findOpen(owner.rootId()).orElseThrow(() ->
                new BusinessException("POINT_PROGRAM_DISABLED", "The points wallet is turned off."));
        if (!request.getCurrencyCode().equalsIgnoreCase(program.getCurrencyCode())) {
            throw new BusinessException("POINT_MP_TOPUP_NOT_PAYABLE", "This top-up is priced in another currency.");
        }
        return program;
    }

    static int pointsFor(BigDecimal amount, PointProgram program) {
        return amount.divide(program.getFaceValue(), 0, RoundingMode.CEILING).intValueExact();
    }

    /** Dùng ở {@link PointRedemptionService#voidOrder}: đơn trả nạp buổi không huỷ ở quầy. */
    static boolean isMoovPassTopUp(PointOrder order) {
        return order.getMoovPassTopUpRequestId() != null;
    }
}
