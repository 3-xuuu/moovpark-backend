package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.PointLedgerEntryType;
import com.moovpark.moovparkbackend.models.enums.PointOrderStatus;
import com.moovpark.moovparkbackend.models.enums.PointCatalogCategory;
import com.moovpark.moovparkbackend.models.enums.PointTopupChannel;
import com.moovpark.moovparkbackend.models.enums.PointTopupStatus;
import com.moovpark.moovparkbackend.models.enums.PointWalletOwnerType;
import com.moovpark.moovparkbackend.models.enums.PointWalletStatus;
import com.moovpark.moovparkbackend.models.enums.PointType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
            boolean faceValueLocked,
            Integer noPinLimitPoints,
            boolean topupGatewayEnabled,
            boolean topupTransferEnabled,
            boolean topupCounterEnabled,
            /** §7.17: điểm phúc lợi mỗi giáo viên mỗi tháng; {@code null} = tắt. */
            Integer staffAllowancePoints,
            BigDecimal topupVatRate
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
            int sortOrder,
            /** W6: chiến dịch đang chạy áp cho gói này (app hiện "+N thưởng khuyến mãi"); 0 / null nếu không có. */
            int campaignBonusPoints,
            String campaignName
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
            PointType pointType,
            BigDecimal vatRate,
            String sku,
            String barcode,
            boolean trackStock,
            int stockQty,
            int lowStockThreshold,
            boolean outOfStock,
            com.fasterxml.jackson.databind.JsonNode optionGroups,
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
            PointWalletStatus status,
            /** W5b: app ẩn nút nạp qua cổng / chuyển khoản khi tổ hợp tắt kênh đó. */
            boolean topupGatewayEnabled,
            boolean topupTransferEnabled,
            /** Lý do nhân viên ghi khi khoá ví (null khi ví không khoá) — app hiện ở banner "ví đang khoá". */
            String lockReason,
            LocalDateTime lockedAt
    ) {}

    /** Một lần nạp điểm (W2). {@code payerName} = phụ huynh hoặc giáo viên chủ ví. */
    public record TopupView(
            Integer id,
            String receiptNo,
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
            LocalDateTime paidAt,
            /** §7.17: huỷ lần nạp nhầm (status VOIDED). */
            LocalDateTime voidedAt,
            String voidReason,
            /** Khách xin hoá đơn công ty cho lần nạp này: null = không xin; PENDING = chờ kế toán xuất; ISSUED = đã xuất. */
            String companyInvoiceStatus,
            /** Số hoá đơn điện tử kế toán nhập khi ISSUED. */
            String einvoiceNumber
    ) {}

    /** QR trả điểm: app hiện {@code token} dạng QR tới {@code expiresAt}. Token chỉ trả về MỘT lần. */
    public record PayTokenView(String token, int maxPoints, LocalDateTime expiresAt) {}

    /** Trạng thái PIN của ví trên app. */
    public record PinStatusView(boolean pinSet, Integer noPinLimitPoints, LocalDateTime lockedUntil) {}

    /**
     * Quầy quét QR: người trả và số điểm DÙNG ĐƯỢC TẠI QUẦY NÀY. Không có lịch sử ví — khu cho thuê / lễ
     * tân gắn khu chỉ thấy đúng thứ cần để bán (§5.2).
     *
     * Trả cả hai số dư. POS chọn số đúng theo loại giỏ.
     */
    public record PayTokenPreview(
            String ownerName,
            PointWalletOwnerType ownerType,
            int usablePaidPoints,
            int usableBonusPoints,
            int tokenMaxPoints,
            LocalDateTime expiresAt,
            String unitName,
            /** W6: quét thẻ MoovPass — tên bé; trần = hạn mức còn lại hôm nay, {@code expiresAt} null. */
            String childName
    ) {}

    public record OrderLineView(Integer itemId, String name, int unitPoints, int quantity, PointType pointType,
                                com.fasterxml.jackson.databind.JsonNode options, String note) {}

    /** Đơn tiêu điểm. {@code moneyValue} = phần điểm nạp × mệnh giá (doanh thu của người bán). */
    public record OrderView(
            Integer id,
            String receiptNo,
            Integer sellerNodeId,
            String sellerName,
            PointOrderStatus status,
            int totalPoints,
            int paidPoints,
            int bonusPoints,
            PointType pointType,
            BigDecimal moneyValue,
            String currencyCode,
            String ownerName,
            Integer staffUserId,
            List<OrderLineView> items,
            String note,
            LocalDateTime createdAt,
            LocalDateTime voidedAt,
            String voidReason,
            /** Nhân viên tạo đơn (§7.18); null khi tài khoản không còn. */
            String staffName
    ) {}

    /** Chốt ca của nhân viên đang đăng nhập: đơn trừ điểm + tiền nạp tại quầy (đối chiếu két). */
    public record ShiftSummaryView(
            LocalDate date,
            int orderCount,
            int voidedCount,
            int totalPoints,
            int paidPoints,
            int bonusPoints,
            BigDecimal moneyValue,
            int counterTopupCount,
            BigDecimal cashTopupAmount,
            BigDecimal transferTopupAmount,
            String currencyCode,
            List<OrderView> orders,
            LocalDateTime firstOrderAt,
            LocalDateTime lastOrderAt,
            List<ItemSoldRow> items
    ) {}

    /** Một món đã bán trong kỳ / ca (đơn đã huỷ không tính). {@code itemId} null = dòng "nhập số điểm". */
    public record ItemSoldRow(Integer itemId, String name, int quantity, int points) {}

    /** Một ngày làm việc của nhân viên đang đăng nhập (lịch sử ca). */
    public record ShiftDayRow(
            LocalDate date,
            int orderCount,
            int voidedCount,
            int totalPoints,
            BigDecimal moneyValue,
            int counterTopupCount,
            BigDecimal counterTopupAmount
    ) {}

    public record StaffDayRow(LocalDate date, int orderCount, int voidedCount, int totalPoints, BigDecimal moneyValue) {}

    /** Chi tiết bán hàng của MỘT nhân viên trong kỳ (§7.18): theo ngày, theo món, danh sách đơn mới trước. */
    public record StaffReportView(
            Integer userId,
            String name,
            LocalDate from,
            LocalDate to,
            String unitName,
            String currencyCode,
            int orderCount,
            int voidedCount,
            int totalPoints,
            int paidPoints,
            int bonusPoints,
            BigDecimal moneyValue,
            List<StaffDayRow> byDay,
            List<ItemSoldRow> byItem,
            List<OrderView> orders
    ) {}

    public record SalesDayRow(LocalDate date, int orderCount, int totalPoints, BigDecimal moneyValue) {}

    public record SalesStaffRow(
            Integer userId, String name, int orderCount, int voidedCount, int totalPoints, BigDecimal moneyValue
    ) {}

    /** Báo cáo bán hàng cho chủ / kế toán / chủ khu: theo ngày, theo món, theo nhân viên. */
    public record SalesReportView(
            LocalDate from,
            LocalDate to,
            String unitName,
            String currencyCode,
            int orderCount,
            int voidedCount,
            int totalPoints,
            int paidPoints,
            int bonusPoints,
            BigDecimal moneyValue,
            List<SalesDayRow> byDay,
            List<ItemSoldRow> byItem,
            List<SalesStaffRow> byStaff
    ) {}

    /** Một dòng lịch sử ví trên app. */
    /** Một lô điểm thưởng còn hạn — app báo "N điểm hết hạn ngày D". */
    public record BonusLotView(int remainingPoints, LocalDateTime expiresAt) {}

    public record LedgerEntryView(
            Integer id,
            PointLedgerEntryType type,
            Integer refId,
            int paidDelta,
            int bonusDelta,
            int paidAfter,
            int bonusAfter,
            String note,
            LocalDateTime createdAt
    ) {}

    /** Món trên app: PAID là món bán; REWARD là quà đổi bằng điểm thưởng. */
    public record AppCatalogItemView(
            Integer id,
            Integer sellerNodeId,
            String sellerName,
            String name,
            PointCatalogCategory category,
            int pricePoints,
            String imageUrl,
            PointType pointType,
            String sku,
            String barcode,
            boolean trackStock,
            int stockQty,
            boolean outOfStock,
            com.fasterxml.jackson.databind.JsonNode optionGroups
    ) {}

    public record StockMovementView(Integer id, Integer itemId, String type, int quantityDelta, int quantityAfter,
                                    Integer orderId, Integer userId, String note, LocalDateTime createdAt) {}

    /** Yêu cầu huỷ đơn quá 15 phút (Đợt E). */
    public record VoidRequestView(
            Integer id,
            Integer orderId,
            String receiptNo,
            Integer sellerNodeId,
            String sellerName,
            int orderPoints,
            PointType pointType,
            PointOrderStatus orderStatus,
            LocalDateTime orderCreatedAt,
            Integer requestedByUserId,
            String requestedByName,
            String reason,
            com.moovpark.moovparkbackend.models.enums.PointVoidRequestStatus status,
            String decidedByName,
            LocalDateTime decidedAt,
            String decisionNote,
            LocalDateTime createdAt
    ) {}

    // ───────────────────────────── W4: quản lý ─────────────────────────────

    /** Kết quả tìm khách ở quầy / màn Ví khách. {@code walletId} null = chưa có ví (chưa nạp lần nào). */
    public record CustomerView(
            PointWalletOwnerType ownerType,
            Integer ownerId,
            String name,
            String phone,
            Integer walletId,
            int paidBalance,
            int bonusBalance,
            PointWalletStatus status
    ) {}

    public record WalletDetailView(
            CustomerView customer,
            String unitName,
            BigDecimal faceValue,
            String currencyCode,
            boolean pinSet,
            List<LedgerEntryView> ledger,
            List<OrderView> recentOrders
    ) {}

    public record OrderPage(List<OrderView> items, int page, int size, long total, int totalPages) {}

    public record TopupPage(List<TopupView> items, int page, int size, long total, int totalPages) {}

    /** Doanh thu tiêu điểm của một người bán trong kỳ. */
    public record SellerSummary(
            Integer sellerNodeId,
            String sellerName,
            OperatedBy operatedBy,
            int orderCount,
            int paidPoints,
            int bonusPoints,
            BigDecimal moneyValue
    ) {}

    /**
     * Tổng quan ví điểm của tổ hợp (W4, §5.1).
     *
     * @param outstandingValue điểm nạp đang lưu hành × mệnh giá = tiền tổ hợp đang nợ khách
     * @param bonusSpentPoints điểm thưởng đã tiêu trong kỳ — chi phí khuyến mãi
     */
    public record PointsSummaryView(
            LocalDate from,
            LocalDate to,
            String unitName,
            String currencyCode,
            long walletCount,
            long outstandingPaidPoints,
            BigDecimal outstandingValue,
            long outstandingBonusPoints,
            long bonusExpiringIn7Days,
            BigDecimal topupAmount,
            long topupCount,
            int orderCount,
            int spentPaidPoints,
            int bonusSpentPoints,
            BigDecimal spentValue,
            List<SellerSummary> bySeller
    ) {}
}
