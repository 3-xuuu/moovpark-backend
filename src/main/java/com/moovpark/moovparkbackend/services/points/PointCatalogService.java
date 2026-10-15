package com.moovpark.moovparkbackend.services.points;

import com.moovpark.moovparkbackend.dto.request.PointRequests.SaveCatalogItemRequest;
import com.moovpark.moovparkbackend.dto.response.PointResponses.CatalogItemView;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PointCatalogItem;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.PointCatalogItemRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Danh mục món bán bằng điểm (docs/WALLET_POINTS_PLAN.md §3.3 luật 8, 10, 12, §5.2).
 *
 * <p>Ai sửa món nào:</p>
 * <ul>
 *   <li>Chủ tổ hợp: món của tổ hợp và của khu tự vận hành (khu chỉ là khu vực, không cầm tiền).</li>
 *   <li>Chủ khu cho thuê: món của chính khu. Tổ hợp chỉ xem — cùng luật "đồ của đối tác chỉ xem" ở
 *       P4.3.</li>
 *   <li>Nhân viên: chỉ đọc.</li>
 * </ul>
 *
 * <p>Người gắn khu chỉ thấy món của khu mình; người gắn tổ hợp thấy mọi món, lọc được theo khu.</p>
 */
@Service
@RequiredArgsConstructor
public class PointCatalogService {

    private final PointCatalogItemRepository itemRepository;
    private final PartnerRepository partnerRepository;
    private final PointsAccessGuard accessGuard;
    private final CallerContextService callerContextService;
    private final PointNameTranslations translations;

    @Transactional(readOnly = true)
    public List<CatalogItemView> list(CallerContext ctx, Integer zoneId, boolean includeInactive) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        Map<Integer, Partner> nodes = treeNodes(root);
        List<PointCatalogItem> items;
        if (!ctx.isRootNode()) {
            items = itemRepository.findByRootPartnerIdAndSellerNodeIdOrderBySortOrderAscIdAsc(root.getId(), ctx.partnerId());
        } else if (zoneId != null) {
            Integer seller = callerContextService.requireNodeInScope(ctx, zoneId);
            items = itemRepository.findByRootPartnerIdAndSellerNodeIdOrderBySortOrderAscIdAsc(root.getId(), seller);
        } else {
            items = itemRepository.findByRootPartnerIdOrderBySortOrderAscIdAsc(root.getId());
        }
        return items.stream()
                .filter(item -> includeInactive || item.isActive())
                .map(item -> toView(item, nodes, ctx, root))
                .toList();
    }

    @Transactional
    public CatalogItemView create(CallerContext ctx, SaveCatalogItemRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.assertPlanAllows(root.getId());
        Map<Integer, Partner> nodes = treeNodes(root);
        Partner seller = requireEditableSeller(ctx, root, nodes,
                req.sellerNodeId() != null ? req.sellerNodeId() : ctx.partnerId());

        PointCatalogItem item = PointCatalogItem.builder()
                .rootPartnerId(root.getId())
                .active(true)
                .build();
        apply(item, req, seller, root);
        PointCatalogItem saved = itemRepository.save(item);
        translations.saved(PointNameTranslations.CATALOG_ITEM, saved.getId(), "name", saved.getName(), root.getId());
        return toView(saved, nodes, ctx, root);
    }

    @Transactional
    public CatalogItemView update(CallerContext ctx, Integer itemId, SaveCatalogItemRequest req) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.assertPlanAllows(root.getId());
        Map<Integer, Partner> nodes = treeNodes(root);
        PointCatalogItem item = findOwned(itemId, root.getId());
        requireEditableSeller(ctx, root, nodes, item.getSellerNodeId());
        Partner seller = requireEditableSeller(ctx, root, nodes,
                req.sellerNodeId() != null ? req.sellerNodeId() : item.getSellerNodeId());
        apply(item, req, seller, root);
        PointCatalogItem saved = itemRepository.save(item);
        translations.saved(PointNameTranslations.CATALOG_ITEM, saved.getId(), "name", saved.getName(), root.getId());
        return toView(saved, nodes, ctx, root);
    }

    @Transactional
    public CatalogItemView setActive(CallerContext ctx, Integer itemId, boolean active) {
        Partner root = accessGuard.requirePointsRoot(ctx);
        accessGuard.assertPlanAllows(root.getId());
        Map<Integer, Partner> nodes = treeNodes(root);
        PointCatalogItem item = findOwned(itemId, root.getId());
        requireEditableSeller(ctx, root, nodes, item.getSellerNodeId());
        item.setActive(active);
        return toView(itemRepository.save(item), nodes, ctx, root);
    }

    // ───────────────────────────── luật quyền ─────────────────────────────

    private Partner requireEditableSeller(CallerContext ctx, Partner root, Map<Integer, Partner> nodes, Integer sellerId) {
        Partner seller = nodes.get(sellerId);
        if (seller == null) {
            throw new ForbiddenException("Unit " + sellerId + " is not part of this business.");
        }
        String refusal = editRefusal(ctx, root, nodes, seller);
        if (refusal != null) {
            throw new ForbiddenException(refusal);
        }
        return seller;
    }

    /** {@code null} = được sửa; khác {@code null} = lý do bị chặn (dùng làm thông báo 403). */
    private static String editRefusal(CallerContext ctx, Partner root, Map<Integer, Partner> nodes, Partner seller) {
        if (PointsAccessGuard.isExcludedSeller(root, seller)) {
            return "\"" + seller.getName() + "\" is a franchise branch — franchise branches do not sell for points yet.";
        }
        if (ctx.isRootOwner()) {
            if (isLeasedZone(seller, root)) {
                return "\"" + seller.getName() + "\" is run by a partner company — it manages its own items.";
            }
            return null;
        }
        if (ctx.isBranchOwner()) {
            Partner zone = nodes.get(ctx.partnerId());
            if (zone == null || !isLeasedZone(zone, root)) {
                return "The complex manages the items of its own zones.";
            }
            if (!zone.getId().equals(seller.getId())) {
                return "A zone can only manage its own items.";
            }
            return null;
        }
        return "Only the complex owner or the owner of a leased zone can change items.";
    }

    private static boolean isLeasedZone(Partner node, Partner root) {
        return !node.getId().equals(root.getId()) && node.getOperatedBy() == OperatedBy.THIRD_PARTY;
    }

    // ───────────────────────────── helpers ─────────────────────────────

    /** Khu cho thuê chỉ bán món PAID; quà REWARD do tổ hợp hoặc khu tự vận hành quản lý. */
    private void apply(PointCatalogItem item, SaveCatalogItemRequest req, Partner seller, Partner root) {
        boolean leased = isLeasedZone(seller, root);
        item.setSellerNodeId(seller.getId());
        item.setName(req.name().trim());
        item.setCategory(req.category());
        item.setPricePoints(req.pricePoints());
        item.setImageUrl(req.imageUrl() == null || req.imageUrl().isBlank() ? null : req.imageUrl().trim());
        item.setPointType(leased ? PointType.PAID
                : (req.pointType() != null ? req.pointType() : PointType.PAID));
        item.setVatRate(req.vatRate());
        String sku = clean(req.sku());
        String barcode = clean(req.barcode());
        int selfId = item.getId() != null ? item.getId() : -1;
        if (sku != null && itemRepository.existsByRootPartnerIdAndSkuAndIdNot(root.getId(), sku, selfId)) {
            throw new BusinessException("POINT_SKU_DUPLICATE", "SKU already exists in this business.");
        }
        if (barcode != null && itemRepository.existsByRootPartnerIdAndBarcodeAndIdNot(root.getId(), barcode, selfId)) {
            throw new BusinessException("POINT_BARCODE_DUPLICATE", "Barcode already exists in this business.");
        }
        validateOptionGroups(req.optionGroups());
        item.setSku(sku);
        item.setBarcode(barcode);
        item.setTrackStock(Boolean.TRUE.equals(req.trackStock()));
        item.setLowStockThreshold(req.lowStockThreshold() != null ? req.lowStockThreshold() : 0);
        item.setOptionGroups(req.optionGroups());
        if (req.sortOrder() != null) item.setSortOrder(req.sortOrder());
    }

    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private static void validateOptionGroups(JsonNode groups) {
        if (groups == null || groups.isNull()) return;
        if (!groups.isArray() || groups.size() > 20) throw new BusinessException("POINT_OPTIONS_INVALID", "Option groups must be an array of at most 20 groups.");
        java.util.Set<String> groupIds = new java.util.HashSet<>();
        for (JsonNode group : groups) {
            String id = group.path("id").asText("").trim();
            String name = group.path("name").asText("").trim();
            JsonNode choices = group.path("choices");
            int max = group.path("maxSelect").asInt(1);
            if (id.isEmpty() || name.isEmpty() || !groupIds.add(id) || !choices.isArray() || choices.isEmpty()
                    || choices.size() > 50 || max < 1 || max > choices.size()) {
                throw new BusinessException("POINT_OPTIONS_INVALID", "Each option group needs a unique id, name, choices and valid maxSelect.");
            }
            java.util.Set<String> choiceIds = new java.util.HashSet<>();
            for (JsonNode choice : choices) {
                if (choice.path("id").asText("").isBlank() || choice.path("name").asText("").isBlank()
                        || !choiceIds.add(choice.path("id").asText())
                        // canConvertToInt: asInt() cắt bớt số lớn hơn int → giá trị khổng lồ có thể thành số âm / nhỏ.
                        || !choice.path("extraPoints").canConvertToInt() || choice.path("extraPoints").asInt(-1) < 0) {
                    throw new BusinessException("POINT_OPTIONS_INVALID", "Option choices need unique ids, names and non-negative extraPoints.");
                }
            }
        }
    }

    private Map<Integer, Partner> treeNodes(Partner root) {
        Map<Integer, Partner> nodes = new HashMap<>();
        nodes.put(root.getId(), root);
        partnerRepository.findByParentId(root.getId()).forEach(child -> nodes.put(child.getId(), child));
        return nodes;
    }

    /** Món của tổ hợp khác coi như không tồn tại — không lộ id chéo tenant. */
    private PointCatalogItem findOwned(Integer itemId, Integer rootId) {
        return itemRepository.findById(itemId)
                .filter(i -> i.getRootPartnerId().equals(rootId))
                .orElseThrow(() -> new ResourceNotFoundException("Catalog item not found: #" + itemId));
    }

    private static CatalogItemView toView(PointCatalogItem item, Map<Integer, Partner> nodes, CallerContext ctx, Partner root) {
        Partner seller = nodes.get(item.getSellerNodeId());
        boolean isRootSeller = item.getSellerNodeId().equals(root.getId());
        return new CatalogItemView(
                item.getId(),
                item.getSellerNodeId(),
                seller != null ? seller.getName() : null,
                isRootSeller || seller == null ? null : seller.getOperatedBy(),
                item.getName(),
                item.getCategory(),
                item.getPricePoints(),
                item.getImageUrl(),
                item.getPointType(),
                item.getVatRate(),
                item.getSku(), item.getBarcode(), item.isTrackStock(), item.getStockQty(), item.getLowStockThreshold(),
                item.isTrackStock() && item.getStockQty() <= 0, item.getOptionGroups(),
                item.isActive(),
                item.getSortOrder(),
                seller != null && editRefusal(ctx, root, nodes, seller) == null);
    }
}
