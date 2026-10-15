package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.response.PointResponses.StockMovementView;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointStockMovementType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.StaffNotice;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Kho món bán bằng điểm (docs/WALLET_RECEIPTS_VAT_PLAN.md §6 Đợt D). Chỉ đếm số lượng món chính; không giá vốn,
 * không trừ kho cho topping / size (chốt 4.5, 4.13). Mọi thay đổi để lại một dòng ở {@code point_stock_movements}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PointStockService {
    private final PointCatalogItemRepository itemRepository;
    private final PointStockMovementRepository movementRepository;
    private final PartnerRepository partnerRepository;
    private final PointsAccessGuard accessGuard;
    private final NotificationService notificationService;
    private final EntityManager entityManager;

    @Transactional
    public StockMovementView change(CallerContext ctx, Integer userId, Integer itemId, int delta, String note) {
        if (delta == 0) throw new BusinessException("POINT_STOCK_ZERO", "Stock change cannot be zero.");
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointCatalogItem item = lockInOrder(List.of(itemId)).stream().findFirst()
                .filter(i -> i.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found: #" + itemId));
        assertMayManage(ctx, root, item);
        int after;
        try { after = Math.addExact(item.getStockQty(), delta); }
        catch (ArithmeticException e) { throw new BusinessException("POINT_STOCK_INVALID", "Stock quantity is too large."); }
        if (after < 0) throw new BusinessException("POINT_OUT_OF_STOCK", "Stock cannot go below zero.");
        item.setStockQty(after);
        itemRepository.save(item);
        PointStockMovement movement = save(item, delta > 0 ? PointStockMovementType.IN : PointStockMovementType.ADJUST,
                delta, after, null, userId, note.trim());
        return view(movement);
    }

    @Transactional(readOnly = true)
    public List<StockMovementView> history(CallerContext ctx, Integer itemId) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointCatalogItem item = itemRepository.findById(itemId)
                .filter(i -> i.getRootPartnerId().equals(root.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found: #" + itemId));
        assertMayManage(ctx, root, item);
        return movementRepository.findTop100ByItemIdOrderByCreatedAtDescIdDesc(itemId).stream().map(PointStockService::view).toList();
    }

    /**
     * Trừ kho cho một đơn. Gọi SAU khi ví đã khoá (thứ tự khoá: token/thẻ → ví → món quản kho → bộ đếm biên nhận).
     *
     * <p>WHY khoá món theo id tăng dần: hai quầy bán hai giỏ có chung 2 món nhưng sắp theo thứ tự khác nhau sẽ
     * khoá chéo (deadlock). Cùng một thứ tự toàn cục thì chỉ có người đến sau phải đợi.</p>
     *
     * <p>WHY ném lỗi thay vì trừ âm: món cuối cùng bị hai quầy tranh nhau — người khoá trước trừ về 0, người
     * sau thấy 0 &lt; qty và rollback toàn bộ đơn (kể cả điểm đã trừ ở ví).</p>
     *
     * @return các món vừa chạm ngưỡng sắp hết (để gọi {@link #notifyLowStock} sau khi mọi bước đã thành công)
     */
    @Transactional
    public List<PointCatalogItem> sale(Integer rootId, Integer orderId, Integer userId, List<PointOrderItem> lines) {
        Map<Integer, Integer> quantities = lines.stream().filter(l -> l.getItemId() != null)
                .collect(Collectors.toMap(PointOrderItem::getItemId, PointOrderItem::getQuantity, Integer::sum));
        if (quantities.isEmpty()) return List.of();
        List<PointCatalogItem> items = lockInOrder(quantities.keySet());
        List<PointCatalogItem> low = new ArrayList<>();
        for (PointCatalogItem item : items) {
            if (!item.getRootPartnerId().equals(rootId) || !item.isTrackStock()) continue;
            int qty = quantities.getOrDefault(item.getId(), 0);
            int before = item.getStockQty();
            if (before < qty) throw new BusinessException("POINT_OUT_OF_STOCK",
                    item.getName() + " has only " + before + " left.");
            item.setStockQty(before - qty);
            itemRepository.save(item);
            save(item, PointStockMovementType.SALE, -qty, item.getStockQty(), orderId, userId, "Point order sale");
            // Báo MỘT lần lúc vượt ngưỡng đi xuống (không báo lại ở mỗi đơn sau đó). Ngưỡng 0 = chỉ báo khi hết hàng.
            if (before > item.getLowStockThreshold() && item.getStockQty() <= item.getLowStockThreshold()) low.add(item);
        }
        return low;
    }

    /**
     * Báo chủ khu (người sở hữu quầy bán) và chủ tổ hợp khi món chạm ngưỡng. Nuốt mọi lỗi: đơn đã trừ điểm xong,
     * push hỏng không được làm rollback giao dịch của khách (cùng nguyên tắc {@code notifySpent}).
     */
    public void notifyLowStock(List<PointCatalogItem> items) {
        for (PointCatalogItem item : items) {
            try {
                Set<Integer> recipients = new LinkedHashSet<>();
                partnerRepository.findById(item.getSellerNodeId()).map(Partner::getUserId).ifPresent(recipients::add);
                partnerRepository.findById(item.getRootPartnerId()).map(Partner::getUserId).ifPresent(recipients::add);
                String subject = "%s (%d)".formatted(item.getName(), item.getStockQty());
                for (Integer userId : recipients) {
                    notificationService.notifyStaffUser(item.getRootPartnerId(), userId,
                            StaffNotice.POINT_STOCK_LOW, subject, "/admin/points");
                }
            } catch (Exception ex) {
                log.warn("Could not send low-stock notice for catalog item {}: {}", item.getId(), ex.getMessage());
            }
        }
    }

    @Transactional
    public void returnForVoid(Integer rootId, Integer orderId, Integer userId, List<PointOrderItem> lines) {
        if (movementRepository.existsByOrderIdAndMovementType(orderId, PointStockMovementType.VOID_RETURN)) return;
        Map<Integer, Integer> quantities = lines.stream().filter(l -> l.getItemId() != null)
                .collect(Collectors.toMap(PointOrderItem::getItemId, PointOrderItem::getQuantity, Integer::sum));
        List<PointCatalogItem> items = lockInOrder(quantities.keySet());
        for (PointCatalogItem item : items) {
            if (!item.getRootPartnerId().equals(rootId) || !item.isTrackStock()) continue;
            int qty = quantities.getOrDefault(item.getId(), 0);
            item.setStockQty(Math.addExact(item.getStockQty(), qty));
            itemRepository.save(item);
            save(item, PointStockMovementType.VOID_RETURN, qty, item.getStockQty(), orderId, userId, "Voided point order");
        }
    }

    /**
     * Khoá các món theo id TĂNG DẦN và trả về trạng thái mới nhất trong DB.
     *
     * <p><b>WHY {@code refresh(PESSIMISTIC_WRITE)} thay vì query {@code FOR UPDATE}:</b> {@code charge} đã nạp món vào
     * persistence context (lúc dựng dòng đơn) trước khi tới đây. Query khoá vẫn chờ đúng hàng nhưng Hibernate trả về
     * instance CŨ đang nằm trong bộ nhớ, nên quầy đến sau thấy "còn 1" dù quầy kia vừa bán nốt và commit — bán lố kho
     * (test {@code lastItemRace} đã bắt được). {@code refresh} có khoá luôn đọc lại từ DB; cùng lý do và cùng cách với
     * {@code PointWalletService}.</p>
     */
    private List<PointCatalogItem> lockInOrder(Collection<Integer> ids) {
        List<PointCatalogItem> locked = new ArrayList<>();
        for (Integer id : ids.stream().sorted().toList()) {
            PointCatalogItem item = entityManager.find(PointCatalogItem.class, id);
            if (item == null) continue;
            entityManager.refresh(item, LockModeType.PESSIMISTIC_WRITE);
            locked.add(item);
        }
        return locked;
    }

    private void assertMayManage(CallerContext ctx, Partner root, PointCatalogItem item) {
        if (ctx.isRootOwner()) {
            Partner seller = partnerRepository.findById(item.getSellerNodeId()).orElseThrow();
            if (!seller.getId().equals(root.getId()) && seller.getOperatedBy() == OperatedBy.THIRD_PARTY)
                throw new ForbiddenException("Partner-operated zones manage their own stock.");
            return;
        }
        if (ctx.isBranchOwner() && ctx.partnerId().equals(item.getSellerNodeId())) return;
        throw new ForbiddenException("Only the owning unit may manage stock.");
    }

    private PointStockMovement save(PointCatalogItem item, PointStockMovementType type, int delta, int after,
                                    Integer orderId, Integer userId, String note) {
        return movementRepository.save(PointStockMovement.builder().rootPartnerId(item.getRootPartnerId())
                .sellerNodeId(item.getSellerNodeId()).itemId(item.getId()).movementType(type)
                .qtyDelta(delta).qtyAfter(after).orderId(orderId).userId(userId).note(note).build());
    }

    private static StockMovementView view(PointStockMovement m) {
        return new StockMovementView(m.getId(), m.getItemId(), m.getMovementType().name(), m.getQtyDelta(),
                m.getQtyAfter(), m.getOrderId(), m.getUserId(), m.getNote(), m.getCreatedAt());
    }
}
