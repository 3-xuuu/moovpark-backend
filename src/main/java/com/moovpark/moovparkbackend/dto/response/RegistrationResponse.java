package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Registration + Invoice module. */
public class RegistrationResponse {

    /** Danh sách đơn đăng ký — kèm student, class, parent info. */
    public record RegistrationSummary(
            Integer id,
            Integer studentId,
            String studentName,
            Integer classId,
            String className,
            // Số buổi mặc định của lớp — prefill ô "Số buổi" lúc confirm (sửa được).
            Integer classNumberOfSessions,
            Integer parentId,
            String parentName,
            RegistrationStatus status,
            LocalDateTime requestedAt,
            LocalDateTime paidAt,
            LocalDateTime confirmedAt,
            String note
    ) {}

    /** Trang ListRegisterForm — cần thêm dropdown data. */
    public record RegisterFormPage(
            List<RegistrationSummary> requests,
            List<StudentDropdown> students,
            List<ClassDropdown> classes,
            List<BankInfo> bankList
    ) {}

    public record StudentDropdown(Integer id, String fullName) {}
    public record ClassDropdown(Integer id, String className) {}
    public record BankInfo(
            int index,
            String bankAccountNumber,
            String bankName,
            String accountHolder,
            String qrCodeUrl,
            boolean active
    ) {}

    public record InvoiceSummary(
            Integer id,
            Integer registrationRequestId,
            BigDecimal amount,
            String status,
            String paymentProofUrl,
            LocalDateTime confirmedAt
    ) {}
}
