package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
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
            String note
    ) {}

    public record PeriodSummary(
            Integer id,
            LocalDate period,
            PayrollPeriodStatus status,
            String currency,
            BigDecimal totalGross,
            BigDecimal totalDeduction,
            BigDecimal totalNet,
            int staffCount
    ) {}

    public record ItemView(
            Integer id,
            Integer staffId,
            PayrollSubjectType subjectType,
            String staffName,
            PayrollItemType itemType,
            String label,
            BigDecimal amount,
            String note
    ) {}

    public record BranchProposalView(
            Integer id, Integer branchId, String branchName, Integer staffId, String staffName,
            LocalDate period, PayrollItemType itemType, BigDecimal amount, String label,
            String note, String status, LocalDateTime createdAt
    ) {}

    public record BranchPayrollStaff(Integer id, String name) {}

    /** Dòng gộp theo staff cho bảng chính của kỳ lương — không phải mọi item riêng lẻ. */
    public record StaffRow(
            Integer staffId,
            PayrollSubjectType subjectType,
            String staffName,
            String position,
            BigDecimal base,
            BigDecimal allowance,
            BigDecimal commission,
            BigDecimal bonus,
            BigDecimal deduction,
            BigDecimal adjustment,
            BigDecimal net
    ) {}

    public record PeriodDetail(
            PeriodSummary period,
            List<StaffRow> rows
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
}
