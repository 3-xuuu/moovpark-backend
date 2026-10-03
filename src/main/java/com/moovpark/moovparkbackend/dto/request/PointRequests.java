package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Request cấu hình ví điểm (docs/WALLET_POINTS_PLAN.md W1). */
public class PointRequests {

    private PointRequests() {}

    /**
     * Lưu chương trình điểm của tổ hợp. Tiền tệ không nằm ở đây: theo nước của tổ hợp, chốt lúc
     * tạo, khoá cùng mệnh giá.
     *
     * @param maxBalancePoints trần điểm nạp mỗi ví; {@code null} = không giới hạn
     */
    public record SaveProgramRequest(
            @NotNull Boolean enabled,
            @NotBlank @Size(max = 40) String unitName,
            @NotNull @DecimalMin(value = "0.01") BigDecimal faceValue,
            @NotNull @Min(1) Integer bonusExpiryDays,
            @Positive Integer maxBalancePoints
    ) {}

    /** Gói nạp. Không gửi giá: giá = {@code paidPoints × mệnh giá} (luật 6), BE tự tính. */
    public record SavePackageRequest(
            @NotBlank @Size(max = 120) String name,
            @NotNull @Positive Integer paidPoints,
            @NotNull @Min(0) Integer bonusPoints,
            Integer sortOrder
    ) {}

    /**
     * Món bán bằng điểm.
     *
     * @param sellerNodeId người bán: tổ hợp hoặc một khu. {@code null} = node của người gọi.
     * @param acceptsBonus bị ép {@code false} khi người bán là khu cho thuê (luật 8)
     */
    public record SaveCatalogItemRequest(
            Integer sellerNodeId,
            @NotBlank @Size(max = 160) String name,
            @NotNull PointCatalogCategory category,
            @NotNull @Positive Integer pricePoints,
            @Size(max = 500) String imageUrl,
            Boolean acceptsBonus,
            @DecimalMin(value = "0") @DecimalMax(value = "100") BigDecimal vatRate,
            Integer sortOrder
    ) {}
}
