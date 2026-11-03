package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Response DTOs cho trang doanh thu toàn nền tảng của SYSTEM_ADMIN
 * (/admin/system/revenue).
 *
 * <p><b>WHY tách khỏi StatisticsResponses?</b> StatisticsResponses phục vụ
 * dashboard vận hành (học sinh, giáo viên, MoovPass keys) — trộn thêm dòng tiền
 * subscription và hoa hồng affiliate vào đó sẽ biến nó thành file gom mọi thứ.
 * Đây là báo cáo TÀI CHÍNH, vòng đời và người đọc khác hẳn.</p>
 *
 * <p><b>QUY ƯỚC TIỀN — đọc trước khi sửa file này:</b> mọi số tiền trong DTO này
 * đã quy về <b>ĐƠN VỊ CHÍNH</b> (S$120.00, 2.400.000 ₫) và dùng BigDecimal.</p>
 *
 * <p>Lý do phải nói rõ: hệ thống có 2 quy ước lưu trữ song song —
 * subscription và hoa hồng affiliate lưu ĐƠN VỊ NHỎ NHẤT (SGD cents), còn phí
 * nền tảng lưu ĐƠN VỊ CHÍNH. Báo cáo này trộn cả 2 nên nếu không quy đổi sẽ
 * cộng S$ với cents ⇒ sai 100 lần cho SGD. Việc quy đổi làm ở AdminRevenueService
 * qua {@code CurrencyResolver.minorToMajor}; FE nhận số đã sạch, KHÔNG được chia
 * 100 lần nữa.</p>
 *
 * <p>Số tiền tách theo currency, KHÔNG BAO GIỜ cộng dồn VND với SGD.</p>
 */
public class AdminRevenueResponses {

    /**
     * 1 dòng = 1 COMPLEX (hoặc CENTER gói Hyper License) chịu phí nền tảng.
     *
     * @param feePercent % ĐANG áp cho chính complex này (5.00 = 5%). Hiện tường
     *                   minh vì từ nay mỗi partner có thể có override riêng
     *                   trong platform_fee_rules — không còn hằng số 5% toàn hệ
     *                   thống, nên không thể suy ra từ tổng.
     * @param baseAmount doanh thu gốc làm căn cứ tính phí (MoovPass + học phí
     *                   zone + sự kiện). feeAmount = baseAmount × feePercent%.
     */
    public record ComplexFeeRow(
            Integer partnerId,
            String partnerName,
            String partnerType,
            String currency,
            BigDecimal baseAmount,
            BigDecimal feePercent,
            BigDecimal feeAmount,
            long transactionCount,
            /** Currency evidence missing/mixed: show the row, but accounting must reconcile before using it. */
            boolean reviewRequired
    ) {}

    /** Doanh thu bán gói subscription, gom theo currency. */
    public record SubscriptionRow(
            String currency,
            BigDecimal totalAmount,
            long invoiceCount,
            /** Tách theo loại mua: UPGRADE / TOP_UP_STUDENT / ... — biết tiền đến từ đâu. */
            List<SubscriptionByType> byType
    ) {}

    public record SubscriptionByType(String purchaseType, BigDecimal amount, long count) {}

    /**
     * Hoa hồng affiliate PHÁT SINH trong kỳ, tách theo trạng thái. Số tiền ĐÃ quy
     * về đơn vị chính (DB lưu đơn vị nhỏ nhất — xem javadoc đầu file).
     *
     * @param holdAmount     chờ duyệt — nghĩa vụ tiềm tàng, chưa chắc phải trả
     * @param approvedAmount đã duyệt, chưa chi — nợ phải trả chắc chắn
     * @param paidAmount     đã chi thật ra khỏi tài khoản
     */
    public record CommissionRow(
            String currency,
            BigDecimal holdAmount,
            BigDecimal approvedAmount,
            BigDecimal paidAmount,
            BigDecimal rejectedAmount,
            long commissionCount
    ) {}

    /**
     * Tổng kết 1 currency: THU = phí nền tảng + subscription; CHI = hoa hồng đã
     * duyệt + đã chi (KHÔNG tính HOLD vì chưa chắc phải trả).
     */
    public record NetByCurrency(
            String currency,
            BigDecimal platformFeeTotal,
            BigDecimal subscriptionTotal,
            BigDecimal grossIncome,
            BigDecimal commissionPayable,
            BigDecimal netIncome
    ) {}

    /** 1 điểm trên biểu đồ: phí nền tảng theo ngày, tách currency. */
    public record DailyPoint(LocalDate date, String currency, BigDecimal platformFee) {}

    public record AdminRevenueReport(
            LocalDate fromDate,
            LocalDate toDate,
            List<NetByCurrency> net,
            List<ComplexFeeRow> complexes,
            List<SubscriptionRow> subscriptions,
            List<CommissionRow> commissions,
            List<DailyPoint> daily
    ) {}
}
