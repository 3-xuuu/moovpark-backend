package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import com.moovpark.moovparkbackend.models.enums.PayrollPayType;
import com.moovpark.moovparkbackend.models.enums.PayrollPeriodStatus;
import com.moovpark.moovparkbackend.models.enums.PayrollSubjectType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class PayrollResponses {

    private PayrollResponses() {}

    public record CompensationView(
            Integer id,
            Integer staffId,
            PayrollSubjectType subjectType,
            String staffName,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            BigDecimal baseAmount,
            String currency,
            String note,
            List<AllowanceView> allowances,
            PayrollPayType payType
    ) {}

    public record DeductionRuleView(
            Integer id,
            String label,
            BigDecimal percent,
            BigDecimal capAmount,
            String appliesTo,
            boolean active
    ) {}

    /** Mẫu gợi ý theo quốc gia — chỉ là gợi ý, tenant sửa số trước khi lưu. */
    public record DeductionRuleSuggestion(String label, BigDecimal percent, String appliesTo) {}

    public record AuditView(
            Integer id,
            String action,
            String detail,
            Integer itemId,
            String userName,
            LocalDateTime createdAt
    ) {}

    public record AllowanceView(
            Integer id,
            PayrollItemType itemType,
            String label,
            BigDecimal amount
    ) {}

    public record PeriodSummary(
            Integer id,
            LocalDate period,
            PayrollPeriodStatus status,
            String currency,
            BigDecimal totalGross,
            BigDecimal totalDeduction,
            BigDecimal totalNet,
            int staffCount,
            // --- Timeline: ai làm bước nào, lúc nào (null = chưa tới bước đó) ---
            LocalDateTime lockedAt,
            String lockedByName,
            LocalDateTime approvedAt,
            String approvedByName,
            LocalDateTime paidAt,
            String paidByName,
            // --- P4.10: đơn vị trả lương của kỳ (root hoặc chi nhánh tự chạy lương) ---
            Integer partnerId,
            String partnerName,
            /*
             * Đơn vị của NGƯỜI GỌI được sửa dòng / chốt / chi kỳ này không — cùng luật với
             * PayrollServiceImpl.findWritablePeriod. Trả sẵn vì FE không tự suy được ca trụ sở
             * tiếp quản kỳ dở dang của chi nhánh vừa tắt "Tự chạy bảng lương" (FE không biết
             * công tắc của chi nhánh). Duyệt là quyền riêng của trụ sở, không nằm ở cờ này.
             */
            boolean writable
    ) {}

    /**
     * Người mà đơn vị đang trả lương (P4.10) — danh sách chọn người khi ký hợp đồng lương.
     *
     * <p>WHY không dùng danh bạ nhân viên/giáo viên: hai danh bạ đó mở theo quyền quản lý NHÂN
     * SỰ (chủ, HR) chứ không theo quyền quản LƯƠNG, nên kế toán không đọc được; và chúng liệt kê
     * cả người mà đơn vị không trả (nhân viên của chi nhánh tự chạy lương) — chọn vào là 404.</p>
     *
     * @param branchId node nhân viên đang gắn; {@code null} với giáo viên (thuộc pool của root)
     */
    public record PayrollSubject(
            Integer id,
            PayrollSubjectType subjectType,
            String name,
            String position,
            Integer branchId,
            String branchName
    ) {}

    /**
     * Card "Lương tháng này" trên dashboard chủ trường / kế toán.
     *
     * <p>{@code currentPeriod} null = tháng này chưa tạo kỳ. {@code subjectsWithoutContract}
     * = số nhân sự/GV đang hoạt động mà chưa ký lương — họ sẽ KHÔNG có dòng BASE.</p>
     */
    /**
     * Chi phí lương của MỘT chi nhánh theo tháng — cho chủ / kế toán chi nhánh, kể cả khi trụ sở
     * đang trả lương thay (chưa bật "Tự chạy bảng lương"). Chỉ đọc; chỉ kỳ đã chốt trở đi.
     *
     * @param paidByHeadquarters true = trụ sở đang chạy lương cho chi nhánh này
     */
    public record BranchPayrollCost(String currency, boolean paidByHeadquarters, List<MonthCost> months) {}

    /** {@code period} = mùng 1 của tháng; {@code amount} = tổng các dòng lương ghi cho chi nhánh. */
    public record MonthCost(LocalDate period, BigDecimal amount) {}

    public record PayrollOverview(
            PeriodSummary currentPeriod,
            /** Kỳ của chi nhánh đã chốt, chờ trụ sở duyệt (P4.10). Luôn 0 với chi nhánh. */
            int pendingBranchApprovals,
            int activeContracts,
            int subjectsWithoutContract
    ) {}

    public record ItemView(
            Integer id,
            Integer staffId,
            PayrollSubjectType subjectType,
            String staffName,
            PayrollItemType itemType,
            String label,
            BigDecimal amount,
            String note,
            /** false = dòng sinh tự động (BASE / phụ cấp cố định / hoa hồng) — sửa ở nguồn, không sửa dòng. */
            boolean editable
    ) {}

    /** Dòng gộp theo staff cho bảng chính của kỳ lương — không phải mọi item riêng lẻ. */
    public record StaffRow(
            Integer staffId,
            PayrollSubjectType subjectType,
            Integer branchId,
            String branchName,
            String staffName,
            String position,
            BigDecimal base,
            BigDecimal allowance,
            BigDecimal commission,
            BigDecimal bonus,
            BigDecimal deduction,
            BigDecimal adjustment,
            BigDecimal net,
            PayrollPayType payType,
            BigDecimal unitRate,
            BigDecimal workUnits,
            /** Đã chuyển tiền cho người này (payroll_payouts). null = chưa. */
            LocalDateTime paidAt
    ) {}

    public record PeriodDetail(
            PeriodSummary period,
            List<StaffRow> rows,
            /** Cảnh báo lúc sinh kỳ (vd hợp đồng lệch tiền tệ bị bỏ qua). Rỗng khi không có. */
            List<String> warnings
    ) {}

    /**
     * Một kỳ lương mà chính người đang đăng nhập được xem phiếu.
     *
     * <p>WHY không tái dùng {@link PeriodSummary}: bản tóm tắt của quản lý mang tổng
     * chi toàn trung tâm ({@code totalNet}, {@code staffCount}) — số không ai ngoài chủ
     * trường/kế toán được biết. Ở đây chỉ có số của riêng người xem.</p>
     */
    public record MyPeriod(
            Integer periodId,
            LocalDate period,
            PayrollPeriodStatus status,
            String currency,
            BigDecimal net
    ) {}

    /**
     * Phiếu lương của một người, dùng cho cả UI xem trước lẫn cấp dữ liệu render PDF.
     *
     * <p>WHY mang cả thông tin trung tâm: phiếu lương là chứng từ nhân sự cầm đi đối chiếu,
     * nên phải tự nói được nó do đơn vị nào phát hành. Gộp vào đây thay vì để tầng render
     * tự query lại — service đã có sẵn Partner của kỳ lương.</p>
     */
    public record Payslip(
            String staffName,
            String position,
            LocalDate period,
            String currency,
            List<ItemView> items,
            BigDecimal net,
            // --- Đơn vị phát hành ---
            String centerName,
            String centerAddress,
            String centerPhone,
            String centerLogoUrl,
            // --- Nhận diện nhân sự ---
            String staffEmail,
            String staffPhone,
            // --- Trạng thái kỳ + tổng đã tách sẵn (tránh FE/PDF tự cộng lại lệch nhau) ---
            PayrollPeriodStatus status,
            BigDecimal gross,
            BigDecimal deduction
    ) {}

    /** Một lần ứng lương theo buổi. */
    public record AdvanceView(
            Integer id,
            Integer teacherId,
            String teacherName,
            /** Ngày mùng 1 của tháng có các buổi được ứng. */
            java.time.LocalDate period,
            BigDecimal amount,
            String currency,
            com.moovpark.moovparkbackend.models.enums.PayrollAdvanceStatus status,
            String note,
            java.time.LocalDateTime requestedAt,
            java.time.LocalDateTime decidedAt,
            /** Kỳ lương đã trừ lại khoản này; null = chưa trừ. */
            Integer settledPeriodId
    ) {}

    /**
     * Phần lương giáo viên trả theo buổi đã kiếm trong tháng và còn xin nhận trước được. {@code eligible} = false khi không có hợp
     * đồng trả theo buổi đang mở; khi đó các số tiền bằng 0.
     */
    public record MyAdvance(
            boolean eligible,
            String currency,
            BigDecimal ratePerSession,
            java.time.LocalDate period,
            long sessionsEarned,
            BigDecimal earned,
            /** Đã xin (đang chờ) + đã nhận trong tháng. */
            BigDecimal advanced,
            BigDecimal available,
            /** Có yêu cầu đang chờ trung tâm xử lý: chưa xin thêm được. */
            boolean pending,
            List<AdvanceView> history
    ) {}
}
