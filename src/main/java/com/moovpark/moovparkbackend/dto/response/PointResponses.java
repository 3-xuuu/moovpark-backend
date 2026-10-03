package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;

import java.math.BigDecimal;

/** Response cấu hình ví điểm (docs/WALLET_POINTS_PLAN.md W1). */
public class PointResponses {

    private PointResponses() {}

    /**
     * @param configured {@code false} = tổ hợp chưa lưu chương trình, các giá trị là mặc định gợi ý
     * @param faceValueLocked đã cộng điểm cho ít nhất một ví — mệnh giá không đổi được nữa
     */
    public record ProgramView(
            Integer id,
            boolean configured,
            boolean enabled,
            String unitName,
            BigDecimal faceValue,
            String currencyCode,
            int bonusExpiryDays,
            Integer maxBalancePoints,
            boolean faceValueLocked
    ) {}

    /** @param price {@code paidPoints × mệnh giá} — tính, không lưu (luật 6) */
    public record PackageView(
            Integer id,
            String name,
            BigDecimal price,
            String currencyCode,
            int paidPoints,
            int bonusPoints,
            boolean active,
            int sortOrder
    ) {}

    /**
     * @param sellerOperatedBy {@code null} khi người bán là chính tổ hợp
     * @param editable người gọi sửa được món này (chủ tổ hợp: món của tổ hợp + khu tự vận hành;
     *                 chủ khu cho thuê: món của khu mình)
     */
    public record CatalogItemView(
            Integer id,
            Integer sellerNodeId,
            String sellerName,
            OperatedBy sellerOperatedBy,
            String name,
            PointCatalogCategory category,
            int pricePoints,
            String imageUrl,
            boolean acceptsBonus,
            BigDecimal vatRate,
            boolean active,
            int sortOrder,
            boolean editable
    ) {}
}
