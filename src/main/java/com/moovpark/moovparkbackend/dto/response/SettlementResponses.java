package com.moovpark.moovparkbackend.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P3 (docs/ROLE_FUNCTION_MAP.md §10) — đối soát nội bộ root ↔ chi nhánh theo kỳ, và bản
 * chỉ-xem của kỳ royalty MoovPark ↔ root.
 *
 * <p><b>WHY tách khỏi {@code RevenueResponses}:</b> trang Doanh thu trả lời "bán được bao
 * nhiêu", trang Đối soát trả lời "ai còn nợ ai bao nhiêu" — hai câu hỏi khác nhau và
 * khác cả kỳ dữ liệu (doanh thu xem theo khoảng ngày tuỳ ý, đối soát luôn theo THÁNG để
 * khớp kỳ royalty).</p>
 */
public final class SettlementResponses {

    private SettlementResponses() {}

    /**
     * Vòng đời một kỳ đối soát nội bộ. Chỉ CLOSED/SETTLED có dòng trong DB — xem
     * {@code BranchSettlementPeriod} và migration V9.
     */
    public enum SettlementStatus {
        /** Chưa chốt: số tính trực tiếp từ sổ, còn thay đổi khi phát sinh giao dịch. */
        OPEN,
        /** Đã chốt: số đóng băng, chờ chuyển tiền. */
        CLOSED,
        /** Đã chuyển tiền. */
        SETTLED
    }

    /** Chiều chuyển tiền của một kỳ đối soát — mỗi kỳ chỉ chuyển MỘT lần, MỘT chiều. */
    public enum SettlementDirection {
        /** Root giữ hộ nhiều hơn hoa hồng phải thu → root trả chi nhánh. */
        ROOT_PAYS_BRANCH,
        /** Hoa hồng phải thu nhiều hơn tiền đang giữ hộ → chi nhánh trả root. */
        BRANCH_PAYS_ROOT,
        /** Cấn trừ bằng 0 — không phải chuyển gì. */
        SETTLED
    }

    /**
     * Một dòng đối soát = một chi nhánh trong một kỳ.
     *
     * @param sellerGross      doanh thu chi nhánh là NGƯỜI BÁN, đã trừ khoản huỷ (gồm dòng đảo)
     * @param commission       hoa hồng chi nhánh nợ root, theo tỷ lệ ĐÃ SNAPSHOT từng dòng sổ
     * @param currentRatePercent tỷ lệ HIỆN HÀNH của chi nhánh (chỉ để hiển thị/đối chiếu —
     *                           số {@code commission} không tính lại theo tỷ lệ này)
     * @param collected        tiền đã thu trong kỳ (không tính dòng đảo) = 3 cột giữ tiền cộng lại
     * @param heldByBranch     phần vào STK/cổng/két của chính chi nhánh
     * @param heldByRoot       phần vào STK/cổng/két của root → root đang giữ hộ
     * @param unknownCustody   chưa ghi nơi giữ (dữ liệu trước V7)
     * @param netTransfer      {@code heldByRoot − commission}; dương = root trả chi nhánh
     */
    public record BranchSettlementRow(
            Integer branchId,
            String branchName,
            BigDecimal sellerGross,
            BigDecimal commission,
            BigDecimal currentRatePercent,
            BigDecimal collected,
            BigDecimal heldByBranch,
            BigDecimal heldByRoot,
            BigDecimal unknownCustody,
            BigDecimal netTransfer,
            SettlementDirection direction,
            long entryCount,
            /**
             * OPEN = số đang tính trực tiếp từ sổ. CLOSED/SETTLED = số đã đóng băng lúc chốt;
             * mọi cột tiền ở trên khi đó là snapshot, KHÔNG phải số tính lại hôm nay — nếu
             * tính lại thì hai bên đã chuyển tiền theo một con số mà bảng không còn hiện.
             */
            SettlementStatus status,
            /** Id kỳ đã chốt — cần để bấm "đã chuyển tiền". {@code null} khi kỳ còn mở. */
            Long periodId,
            LocalDateTime closedAt,
            LocalDateTime settledAt,
            String proofUrl
    ) {}

    /**
     * Bảng đối soát của một kỳ.
     *
     * @param scope  "ROOT" = góc nhìn root (mọi chi nhánh), "BRANCH" = chi nhánh xem phần mình
     * @param rootOwnGross doanh thu root TỰ BÁN trong kỳ (§2.4 phương án A) — không sinh
     *                     hoa hồng, để riêng cho khỏi lẫn vào số phải đối soát. {@code null}
     *                     ở scope BRANCH.
     */
    public record SettlementReport(
            String period,
            LocalDate from,
            LocalDate to,
            String scope,
            Integer scopeId,
            String scopeName,
            String currencyCode,
            BigDecimal totalSellerGross,
            BigDecimal totalCommission,
            BigDecimal totalHeldByRoot,
            BigDecimal totalNetTransfer,
            BigDecimal rootOwnGross,
            List<BranchSettlementRow> branches
    ) {}

    /**
     * Bản chỉ-xem kỳ royalty MoovPark ↔ root (tab "Với MoovPark"). Không tạo/không sửa gì:
     * kỳ do MoovPark chốt ở {@code /admin/system/royalty}.
     *
     * @param applicable false = loại tenant này không chịu phí nền tảng (CENTER gói thường)
     * @param status     DRAFT / CLOSED / COLLECTED khi MoovPark đã mở kỳ, hoặc
     *                   {@code ESTIMATED} khi chưa có kỳ nào cho tháng đó — số khi đó là
     *                   TẠM TÍNH từ cùng nguồn MoovPark sẽ dùng, không phải cam kết
     * @param feeRatePercent % phí nền tảng (5.00 = 5%)
     */
    public record RoyaltyPeriodView(
            String period,
            boolean applicable,
            String status,
            BigDecimal grossSnapshot,
            BigDecimal adjustmentTotal,
            BigDecimal feeRatePercent,
            BigDecimal feeAmount,
            String currencyCode,
            LocalDateTime closedAt,
            LocalDateTime collectedAt,
            String proofUrl,
            /** Fee sources need currency reconciliation; the number is visible but not final evidence. */
            boolean reviewRequired
    ) {}

    /** Tab "Với MoovPark": kỳ đang xem + lịch sử các kỳ đã mở (mới nhất trước). */
    public record RoyaltyReport(
            boolean applicable,
            RoyaltyPeriodView current,
            List<RoyaltyPeriodView> history
    ) {}
}
