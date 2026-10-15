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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PointStockService {
    private final PointCatalogItemRepository itemRepository;
    private final PointStockMovementRepository movementRepository;
    private final PartnerRepository partnerRepository;
    private final PointsAccessGuard accessGuard;

    @Transactional
    public StockMovementView change(CallerContext ctx, Integer userId, Integer itemId, int delta, String note) {
        if (delta == 0) throw new BusinessException("POINT_STOCK_ZERO", "Stock change cannot be zero.");
        Partner root = accessGuard.requirePointsRoot(ctx);
        PointCatalogItem item = itemRepository.findAllByIdForUpdate(List.of(itemId)).stream().findFirst()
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

    /** Called after wallet lock; locks tracked items by ascending id. */
    @Transactional
    public void sale(Integer rootId, Integer orderId, Integer userId, List<PointOrderItem> lines) {
        Map<Integer, Integer> quantities = lines.stream().filter(l -> l.getItemId() != null)
                .collect(Collectors.toMap(PointOrderItem::getItemId, PointOrderItem::getQuantity, Integer::sum));
        List<PointCatalogItem> items = itemRepository.findAllByIdForUpdate(quantities.keySet().stream().sorted().toList());
        for (PointCatalogItem item : items) {
            if (!item.getRootPartnerId().equals(rootId) || !item.isTrackStock()) continue;
            int qty = quantities.getOrDefault(item.getId(), 0);
            if (item.getStockQty() < qty) throw new BusinessException("POINT_OUT_OF_STOCK",
                    item.getName() + " has only " + item.getStockQty() + " left.");
            item.setStockQty(item.getStockQty() - qty);
            itemRepository.save(item);
            save(item, PointStockMovementType.SALE, -qty, item.getStockQty(), orderId, userId, "Point order sale");
        }
    }

    @Transactional
    public void returnForVoid(Integer rootId, Integer orderId, Integer userId, List<PointOrderItem> lines) {
        if (movementRepository.existsByOrderIdAndMovementType(orderId, PointStockMovementType.VOID_RETURN)) return;
        Map<Integer, Integer> quantities = lines.stream().filter(l -> l.getItemId() != null)
                .collect(Collectors.toMap(PointOrderItem::getItemId, PointOrderItem::getQuantity, Integer::sum));
        List<PointCatalogItem> items = itemRepository.findAllByIdForUpdate(quantities.keySet().stream().sorted().toList());
        for (PointCatalogItem item : items) {
            if (!item.getRootPartnerId().equals(rootId) || !item.isTrackStock()) continue;
            int qty = quantities.getOrDefault(item.getId(), 0);
            item.setStockQty(Math.addExact(item.getStockQty(), qty));
            itemRepository.save(item);
            save(item, PointStockMovementType.VOID_RETURN, qty, item.getStockQty(), orderId, userId, "Voided point order");
        }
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
