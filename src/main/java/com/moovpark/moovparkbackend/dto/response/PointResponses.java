package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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

    /**
     * Ví của người đang dùng app (W2).
     *
     * @param available {@code false} khi tổ hợp không có / chưa bật ví điểm — app ẩn màn ví; các số
     *                  dư khi đó bằng 0
     * @param paidValue giá trị tiền của điểm nạp = {@code paidBalance × mệnh giá}
     */
    public record WalletView(
            boolean available,
            Integer walletId,
            PointWalletOwnerType ownerType,
            String unitName,
            BigDecimal faceValue,
            String currencyCode,
            int paidBalance,
            int bonusBalance,
            BigDecimal paidValue,
            PointWalletStatus status
    ) {}

    /** Một lần nạp điểm (W2). {@code payerName} = phụ huynh hoặc giáo viên chủ ví. */
    public record TopupView(
            Integer id,
            Integer walletId,
            PointWalletOwnerType ownerType,
            Integer ownerId,
            String payerName,
            Integer packageId,
            PointTopupChannel channel,
            PointTopupStatus status,
            BigDecimal amount,
            String currencyCode,
            int paidPoints,
            int bonusPoints,
            String referenceCode,
            Integer invoiceId,
            LocalDateTime createdAt,
            LocalDateTime paidAt
    ) {}
}
