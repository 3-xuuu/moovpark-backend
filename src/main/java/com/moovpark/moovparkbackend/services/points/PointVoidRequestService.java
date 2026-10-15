package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.response.PointResponses.VoidRequestView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointOrder;
import com.moovpark.moovparkbackend.models.PointVoidRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointVoidRequestStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointOrderRepository;
import com.moovpark.moovparkbackend.repositories.PointVoidRequestRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Huỷ đơn điểm QUÁ 15 phút (docs/WALLET_RECEIPTS_VAT_PLAN.md §6 Đợt E, chốt 4.4): thu ngân / lễ tân KHÔNG tự huỷ được
 * nữa mà gửi yêu cầu kèm lý do; chủ, kế toán hoặc chủ khu (đơn khu mình) duyệt rồi mới hoàn điểm + kho.
 *
 * <p><b>WHY tách khỏi {@code voidOrder}:</b> người gửi và người duyệt là hai người, và yêu cầu cần dấu vết (ai xin,
 * ai duyệt, lý do, ghi chú). Duyệt xong mới gọi lõi huỷ đơn có sẵn — nên hoàn điểm, hoàn kho, đảo doanh thu và thông
 * báo cho khách dùng đúng một đường, không có bản sao logic.</p>
 *
 * <p><b>WHY chỉ một yêu cầu PENDING mỗi đơn:</b> hai thu ngân bấm cùng lúc không tạo hai việc cho quản lý. Ràng buộc
 * nằm ở partial unique index (V81), nên đúng cả khi hai request chạy song song.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointVoidRequestService {

    private final PointVoidRequestRepository requestRepository;
    private final PointOrderRepository orderRepository;
    private final PartnerRepository partnerRepository;
    private final UserRepository userRepository;
    private final PointsAccessGuard accessGuard;
    private final PointRedemptionService redemptionService;
    private final NotificationService notificationService;

    @Transactional
    public VoidRequestView create(CallerContext ctx, Integer userId, Integer orderId, String reason) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointOrder order = orderRepository.findById(orderId)
                .filter(o -> o.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Point order not found: #" + orderId));
        if (order.getStatus() == PointOrderStatus.VOIDED) {
            throw new BusinessException("POINT_ORDER_ALREADY_VOIDED", "This order is already voided.");
        }
        if (PointMoovPassPayService.isMoovPassTopUp(order)) {
            throw new BusinessException("POINT_ORDER_NOT_VOIDABLE",
                    "This order paid for MoovPass sessions that are already on the card — it cannot be voided here.");
        }
        if (canDecideAnything(ctx)) {
            throw new BusinessException("POINT_VOID_DIRECT_ALLOWED", "You can void this order directly.");
        }
        boolean zoneOwner = ctx.isBranchOwner() && Objects.equals(ctx.partnerId(), order.getSellerNodeId());
        boolean ownOrder = (ctx.role() == StaffRole.RECEPTION || ctx.role() == StaffRole.CASHIER)
                && Objects.equals(order.getStaffUserId(), userId);
        if (!zoneOwner && !ownOrder) {
            throw new ForbiddenException("You can only ask to void your own orders.");
        }
        boolean fresh = order.getCreatedAt() != null
                && order.getCreatedAt().isAfter(LocalDateTime.now().minus(PointRedemptionService.SELF_VOID_WINDOW));
        if (fresh) {
            throw new BusinessException("POINT_VOID_DIRECT_ALLOWED",
                    "Orders under 15 minutes old can be voided directly — no request needed.");
        }
        if (requestRepository.existsByOrderIdAndStatus(orderId, PointVoidRequestStatus.PENDING)) {
            throw new BusinessException("POINT_VOID_REQUEST_EXISTS", "A void request for this order is already pending.");
        }

        PointVoidRequest saved = requestRepository.save(PointVoidRequest.builder()
                .rootPartnerId(root.getId()).orderId(orderId).sellerNodeId(order.getSellerNodeId())
                .requestedByUserId(userId).reason(reason.trim()).status(PointVoidRequestStatus.PENDING).build());
        notifyApprovers(root.getId(), order, saved);
        return views(List.of(saved)).get(0);
    }

    @Transactional(readOnly = true)
    public List<VoidRequestView> list(CallerContext ctx, PointVoidRequestStatus status) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        List<PointVoidRequest> rows;
        if (canDecideAnything(ctx)) {
            rows = status == null ? requestRepository.findTop200ByRootPartnerIdOrderByCreatedAtDescIdDesc(root.getId())
                    : requestRepository.findTop200ByRootPartnerIdAndStatusOrderByCreatedAtDescIdDesc(root.getId(), status);
        } else if (ctx.isBranchOwner()) {
            rows = status == null
                    ? requestRepository.findTop200ByRootPartnerIdAndSellerNodeIdOrderByCreatedAtDescIdDesc(root.getId(), ctx.partnerId())
                    : requestRepository.findTop200ByRootPartnerIdAndSellerNodeIdAndStatusOrderByCreatedAtDescIdDesc(
                            root.getId(), ctx.partnerId(), status);
        } else {
            throw new ForbiddenException("Only the owner, accountant or zone owner can review void requests.");
        }
        return views(rows);
    }

    /** Yêu cầu do chính người đăng nhập gửi — POS dùng để hiện trạng thái trên đơn. */
    @Transactional(readOnly = true)
    public List<VoidRequestView> mine(CallerContext ctx, Integer userId) {
        accessGuard.requirePointsRoot(ctx);
        return views(requestRepository.findTop50ByRequestedByUserIdOrderByCreatedAtDescIdDesc(userId));
    }

    @Transactional
    public VoidRequestView approve(CallerContext ctx, Integer userId, Integer requestId, String note) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointVoidRequest request = lockPending(root, requestId);
        assertMayDecide(ctx, request);
        // Duyệt = huỷ thật. Nếu đơn đã bị huỷ bởi đường khác thì lõi trả đơn đó, không đảo lần hai.
        redemptionService.voidOrderApproved(ctx, userId, request.getOrderId(),
                "Void request #%d: %s".formatted(request.getId(), request.getReason()));
        decide(request, PointVoidRequestStatus.APPROVED, userId, note);
        notifyRequester(root.getId(), request, StaffNotice.POINT_VOID_APPROVED, null);
        return views(List.of(request)).get(0);
    }

    @Transactional
    public VoidRequestView reject(CallerContext ctx, Integer userId, Integer requestId, String note) {
        if (note == null || note.isBlank()) {
            throw new BusinessException("POINT_VOID_NOTE_REQUIRED", "Enter a reason for rejecting this request.");
        }
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointVoidRequest request = lockPending(root, requestId);
        assertMayDecide(ctx, request);
        decide(request, PointVoidRequestStatus.REJECTED, userId, note);
        notifyRequester(root.getId(), request, StaffNotice.POINT_VOID_REJECTED, note.trim());
        return views(List.of(request)).get(0);
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /** Chủ tổ hợp và kế toán gắn tổ hợp quyết định mọi yêu cầu (và tự huỷ trực tiếp được, không cần xin). */
    private static boolean canDecideAnything(CallerContext ctx) {
        return ctx.isRootOwner()
                || (ctx.persona() == CallerContext.Persona.ROOT_STAFF && ctx.role() == StaffRole.ACCOUNTANT);
    }

    private static void assertMayDecide(CallerContext ctx, PointVoidRequest request) {
        if (canDecideAnything(ctx)) return;
        if (ctx.isBranchOwner() && Objects.equals(ctx.partnerId(), request.getSellerNodeId())) return;
        throw new ForbiddenException("You cannot decide this void request.");
    }

    private PointVoidRequest lockPending(Partner root, Integer requestId) {
        PointVoidRequest request = requestRepository.findByIdForUpdate(requestId)
                .filter(r -> r.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Void request not found: #" + requestId));
        if (request.getStatus() != PointVoidRequestStatus.PENDING) {
            throw new BusinessException("POINT_VOID_REQUEST_DECIDED", "This request was already decided.");
        }
        return request;
    }

    private void decide(PointVoidRequest request, PointVoidRequestStatus status, Integer userId, String note) {
        request.setStatus(status);
        request.setDecidedByUserId(userId);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecisionNote(note == null || note.isBlank() ? null : note.trim());
        requestRepository.save(request);
    }

    /** Chủ + kế toán (notifyStaffRole luôn kèm chủ) và chủ khu của đơn. Nuốt lỗi: yêu cầu đã lưu xong. */
    private void notifyApprovers(Integer rootId, PointOrder order, PointVoidRequest request) {
        try {
            String subject = "%s — %s".formatted(order.getReceiptNo() != null ? order.getReceiptNo() : "#" + order.getId(),
                    request.getReason());
            notificationService.notifyStaffRole(rootId, StaffRole.ACCOUNTANT, StaffNotice.POINT_VOID_REQUESTED, subject,
                    "/admin/points");
            if (!order.getSellerNodeId().equals(rootId)) {
                partnerRepository.findById(order.getSellerNodeId()).map(Partner::getUserId).ifPresent(zoneOwner ->
                        notificationService.notifyStaffUser(rootId, zoneOwner, StaffNotice.POINT_VOID_REQUESTED, subject,
                                "/admin/points"));
            }
        } catch (Exception ex) {
            log.warn("Could not notify approvers of void request {}: {}", request.getId(), ex.getMessage());
        }
    }

    private void notifyRequester(Integer rootId, PointVoidRequest request, StaffNotice notice, String extra) {
        try {
            PointOrder order = orderRepository.findById(request.getOrderId()).orElse(null);
            String receipt = order != null && order.getReceiptNo() != null ? order.getReceiptNo() : "#" + request.getOrderId();
            notificationService.notifyStaffUser(rootId, request.getRequestedByUserId(), notice,
                    extra == null ? receipt : receipt + " — " + extra, "/admin/points/pos");
        } catch (Exception ex) {
            log.warn("Could not notify requester of void request {}: {}", request.getId(), ex.getMessage());
        }
    }

    private List<VoidRequestView> views(List<PointVoidRequest> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Integer, PointOrder> orders = orderRepository.findAllById(
                        rows.stream().map(PointVoidRequest::getOrderId).distinct().toList()).stream()
                .collect(Collectors.toMap(PointOrder::getId, Function.identity()));
        Map<Integer, String> sellers = partnerRepository.findAllById(
                        rows.stream().map(PointVoidRequest::getSellerNodeId).distinct().toList()).stream()
                .collect(Collectors.toMap(Partner::getId, p -> p.getName() != null ? p.getName() : ""));
        Map<Integer, String> users = userRepository.findAllById(rows.stream()
                        .flatMap(r -> java.util.stream.Stream.of(r.getRequestedByUserId(), r.getDecidedByUserId()))
                        .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(User::getId, u -> u.getFullName() != null ? u.getFullName() : u.getUsername()));
        return rows.stream().map(r -> {
            PointOrder o = orders.get(r.getOrderId());
            return new VoidRequestView(r.getId(), r.getOrderId(), o != null ? o.getReceiptNo() : null,
                    r.getSellerNodeId(), sellers.get(r.getSellerNodeId()), o != null ? o.getTotalPoints() : 0,
                    o != null ? o.getPointType() : null, o != null ? o.getStatus() : null,
                    o != null ? o.getCreatedAt() : null, r.getRequestedByUserId(), users.get(r.getRequestedByUserId()),
                    r.getReason(), r.getStatus(), r.getDecidedByUserId() != null ? users.get(r.getDecidedByUserId()) : null,
                    r.getDecidedAt(), r.getDecisionNote(), r.getCreatedAt());
        }).toList();
    }
}
