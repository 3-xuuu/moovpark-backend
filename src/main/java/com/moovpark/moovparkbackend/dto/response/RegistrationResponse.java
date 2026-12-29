package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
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
            String note,
            /**
             * Đơn đã có khoản thu (TuitionCharge) đang sống chưa — ROLE-AUDIT P0-11
             * (Đợt D, 22/09/2026): FE dùng field này để ẩn/disable 2 nút "Xác nhận
             * thanh toán" / "Tạo link thanh toán" cho staff khi false (staff bị chặn
             * 403 ở backend nếu vẫn cố gọi — xem
             * {@code RegistrationServiceImpl.assertAmountAllowedForRegistration}).
             * Chủ trường không bị ẩn nút vì không bị giới hạn.
             */
            Boolean hasTuitionCharge,
            /** Hạn giữ chỗ của đơn đã duyệt chờ tiền; null = không hết hạn hoặc đơn không ở trạng thái chờ tiền. */
            LocalDateTime holdExpiresAt,
            /** Hạn nhận chỗ khi đơn ở hàng chờ và đã được mời; null nếu chưa được mời. */
            LocalDateTime waitlistOfferExpiresAt,
            /** Place in the class queue (1 = next); null when not WAITLISTED. */
            Integer waitlistPosition
    ) {}

    /** Trang ListRegisterForm — cần thêm dropdown data. */
    public record RegisterFormPage(
            List<RegistrationSummary> requests,
            List<StudentDropdown> students,
            List<ClassDropdown> classes,
            List<BankInfo> bankList
    ) {}

    /**
     * dateOfBirth = disambiguator khi 2 HS trùng fullName. FE render thành sublabel
     * trên dropdown đăng ký. Khớp khoá dedupe import (tên + ngày sinh + phụ huynh).
     */
    public record StudentDropdown(Integer id, String fullName, LocalDate dateOfBirth) {}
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

    /**
     * Chi tiết 1 đơn đăng ký + toàn bộ thông tin thanh toán (cho modal "Xem chi
     * tiết" — dễ quản lý sau khi confirm). Các field invoice* = null khi đơn chưa
     * có Invoice (PENDING/PAID chưa confirm).
     */
    public record RegistrationDetail(
            // ── Registration ──
            Integer id,
            Integer studentId,
            String studentName,
            Integer classId,
            String className,
            Integer parentId,
            String parentName,
            String parentPhone,
            RegistrationStatus status,
            LocalDateTime requestedAt,
            LocalDateTime paidAt,
            LocalDateTime confirmedAt,
            String note,
            // ── Invoice (thanh toán) ──
            BigDecimal amount,
            String invoiceNote,
            String paymentProofUrl,
            LocalDateTime paymentUploadedAt,
            // ── Bank snapshot (tài khoản đã nhận tiền) ──
            String bankName,
            String bankAccountNumber,
            String bankAccountHolder,
            // ── Xuất hóa đơn VAT ──
            boolean invoiceRequested,
            String companyName,
            String taxCode,
            String invoiceAddress,
            String invoiceEmail,
            /** Place in the class queue (1 = next); null when not WAITLISTED. */
            Integer waitlistPosition
    ) {}
}
