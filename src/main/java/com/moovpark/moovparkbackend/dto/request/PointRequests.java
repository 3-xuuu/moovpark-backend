package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import com.moovpark.moovparkbackend.models.enums.PointType;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/** Request cấu hình ví điểm (docs/WALLET_POINTS_PLAN.md W1). */
public class PointRequests {

    /** Hard API limit. Prevents integer overflow and accidental multi-million-point operations. */
    public static final int MAX_POINT_OPERATION = 1_000_000;

    private PointRequests() {}

    /**
     * Lưu chương trình điểm của tổ hợp. Tiền tệ không nằm ở đây: theo nước của tổ hợp, chốt lúc
     * tạo, khoá cùng mệnh giá.
     *
     * @param maxBalancePoints trần điểm nạp mỗi ví; {@code null} = không giới hạn
     * @param noPinLimitPoints trần điểm của QR không cần PIN (W3); {@code null} = giữ giá trị đang có
     *                         (chương trình mới: mặc định theo nước)
     */
    public record SaveProgramRequest(
            @NotNull Boolean enabled,
            @NotBlank @Size(max = 40) String unitName,
            @NotNull @DecimalMin(value = "0.01") BigDecimal faceValue,
            @NotNull @Min(1) Integer bonusExpiryDays,
            @Positive Integer maxBalancePoints,
            @Positive Integer noPinLimitPoints,
            /** Explicit clear flags; omitted numeric fields preserve existing limits. */
            Boolean clearMaxBalancePoints,
            Boolean clearNoPinLimitPoints,
            /** W5b: {@code null} = giữ nguyên (FE cũ không gửi). */
            Boolean topupGatewayEnabled,
            Boolean topupTransferEnabled,
            Boolean topupCounterEnabled,
            /** §7.17: điểm phúc lợi mỗi giáo viên mỗi tháng. {@code null} = giữ nguyên, 0 = tắt. */
            @Min(0) Integer staffAllowancePoints,
            @DecimalMin("0") @DecimalMax("100") BigDecimal topupVatRate
    ) {
        /** Constructor cũ (W1–W2) — chưa gửi {@code noPinLimitPoints}. */
        public SaveProgramRequest(Boolean enabled, String unitName, BigDecimal faceValue, Integer bonusExpiryDays,
                                  Integer maxBalancePoints) {
            this(enabled, unitName, faceValue, bonusExpiryDays, maxBalancePoints, null);
        }

        /** Constructor W3–W5 — chưa có công tắc kênh nạp. */
        public SaveProgramRequest(Boolean enabled, String unitName, BigDecimal faceValue, Integer bonusExpiryDays,
                                  Integer maxBalancePoints, Integer noPinLimitPoints) {
            this(enabled, unitName, faceValue, bonusExpiryDays, maxBalancePoints, noPinLimitPoints,
                    null, null, null, null, null, null, null);
        }
    }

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
     * @param pointType PAID = món bán bằng điểm nạp; REWARD = quà chỉ đổi bằng điểm thưởng
     */
    public record SaveCatalogItemRequest(
            Integer sellerNodeId,
            @NotBlank @Size(max = 160) String name,
            @NotNull PointCatalogCategory category,
            @NotNull @Positive @Max(MAX_POINT_OPERATION) Integer pricePoints,
            @Size(max = 500) String imageUrl,
            PointType pointType,
            @DecimalMin(value = "0") @DecimalMax(value = "100") BigDecimal vatRate,
            Integer sortOrder,
            @Size(max = 80) String sku,
            @Size(max = 120) String barcode,
            Boolean trackStock,
            @Min(0) Integer lowStockThreshold,
            com.fasterxml.jackson.databind.JsonNode optionGroups
    ) {}

    /** Khách tự nạp trên app (W2). Số tiền / số điểm KHÔNG gửi lên: lấy từ gói ở BE. */
    public record AppTopupRequest(
            @NotNull Integer packageId
    ) {}

    /**
     * Nạp tại quầy (W2). Lễ tân / kế toán / chủ tổ hợp đã thu tiền xong rồi mới bấm.
     *
     * @param paymentMethod {@code CASH} hoặc {@code BANK_TRANSFER} (khách chuyển khoản ngay tại quầy)
     * @param requestKey    khoá máy quầy sinh cho MỖI lần bấm — bấm lại cùng khoá trả lần nạp cũ
     */
    public record CounterTopupRequest(
            @NotNull PointWalletOwnerType ownerType,
            @NotNull Integer ownerId,
            @NotNull Integer packageId,
            @NotNull InvoicePaymentMethod paymentMethod,
            @NotBlank @Size(max = 64) String requestKey,
            @Size(max = 500) String note
    ) {}

    /**
     * Xin QR trả điểm (W3, §4.2).
     *
     * @param maxPoints trần điểm quầy được trừ bằng QR này
     * @param pin       bắt buộc khi {@code maxPoints} vượt trần không-PIN của tổ hợp
     */
    public record PayTokenRequest(
            @NotNull @Positive @Max(MAX_POINT_OPERATION) Integer maxPoints,
            @Pattern(regexp = "\\d{4,6}") String pin
    ) {}

    /** Đặt / đổi PIN trả điểm. Đã có PIN thì phải nhập PIN cũ. */
    public record SetPinRequest(
            @Pattern(regexp = "\\d{4,6}") String currentPin,
            @NotBlank @Pattern(regexp = "\\d{4,6}") String newPin
    ) {}

    /** Quầy quét QR, xem trước ví (không trừ gì). */
    public record ResolvePayTokenRequest(
            @NotBlank @Size(max = 100) String token,
            @NotNull Integer sellerNodeId
    ) {}

    /** Một dòng của đơn: món trong danh mục của quầy. */
    public record ChargeLine(
            @NotNull Integer itemId,
            @NotNull @Min(1) @Max(99) Integer quantity,
            com.fasterxml.jackson.databind.JsonNode options,
            @Size(max = 200) String note
    ) {}

    public record StockChangeRequest(
            @NotNull Integer quantityDelta,
            @NotBlank @Size(max = 300) String note
    ) {}

    /**
     * Trừ điểm (W3). Chọn món ({@code items}) và / hoặc nhập số điểm ({@code customPoints}). Khoá chống
     * bấm 2 lần đi ở header {@code Idempotency-Key}.
     */
    public record ChargeRequest(
            @NotBlank @Size(max = 100) String token,
            @NotNull Integer sellerNodeId,
            @Valid @Size(max = 50) List<ChargeLine> items,
            @Positive @Max(MAX_POINT_OPERATION) Integer customPoints,
            @Size(max = 500) String note
    ) {}

    /** Huỷ đơn tiêu điểm — bắt buộc lý do (audit chốt ca). */
    public record VoidOrderRequest(
            @NotBlank @Size(max = 500) String reason
    ) {}

    /** Thu ngân / lễ tân xin huỷ đơn quá 15 phút (Đợt E): bắt buộc lý do. */
    public record VoidRequestCreate(@NotBlank @Size(max = 300) String reason) {}

    /** Quản lý duyệt / từ chối yêu cầu huỷ; từ chối thì bắt buộc ghi chú (kiểm ở service). */
    public record VoidRequestDecision(@Size(max = 300) String note) {}

    /** Khoá / mở ví (W4): khách báo mất điện thoại, nghi gian lận. Bắt buộc lý do. */
    public record WalletReasonRequest(
            @NotBlank @Size(max = 500) String reason
    ) {}

    /**
     * Điều chỉnh ví (W4). {@code bonus=false}: cộng / trừ điểm NẠP (sửa sai, có audit). {@code bonus=true}:
     * tặng điểm thưởng — chỉ số dương, chỉ chủ tổ hợp.
     */
    public record AdjustWalletRequest(
            @NotNull @Min(-MAX_POINT_OPERATION) @Max(MAX_POINT_OPERATION) Integer points,
            boolean bonus,
            @NotBlank @Size(max = 500) String reason
    ) {}

    /** W6: phụ huynh bật / tắt thẻ MoovPass của con và hạn mức điểm mỗi ngày. */
    public record SaveCardRequest(
            @NotNull Boolean enabled,
            @NotNull @Positive Integer dailyLimitPoints
    ) {}
}
