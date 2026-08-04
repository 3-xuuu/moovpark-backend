package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.StaffRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTOs cho Staff module (gộp Reception, Academic, Sales, Gate Scanner).
 */
public class StaffRequests {

    public record CreateStaffRequest(
            @NotBlank(message = "Full name is required")
            String fullName,
            /**
             * Bắt buộc khi jobCategoryId trỏ tới category có needsSystemAccount=true
             * (validate ở service, không phải @NotBlank ở đây) — category
             * needsSystemAccount=false (Bảo mẫu/IT Support/Thủ kho/Tạp vụ/Bảo trì)
             * KHÔNG tạo tài khoản đăng nhập nên không cần email.
             */
            @Email(message = "Invalid email format")
            String email,
            String phone,
            String position,
            /** Bắt buộc khi category needsSystemAccount=true — validate ở service, xem email. */
            StaffRole role,
            /**
             * Chức danh (khối/nghề) — xem job_categories. Quyết định luồng tạo có kèm
             * tài khoản đăng nhập hay không (category.needsSystemAccount).
             */
            @NotNull(message = "Job category is required")
            Integer jobCategoryId,
            /**
             * Chi nhánh gán nhân viên (Phase 1 — branch delegation).
             *
             * <p>NULL  → gán ở ROOT (nhân viên toàn chuỗi, hành vi cũ).<br>
             * Non-null → 1 zone/sub-partner CON TRỰC TIẾP của root → nhân viên cô
             * lập trong chi nhánh đó (PartnerScopeResolver tự cô lập view).</p>
             *
             * <p>WHY validate ở server: client có thể gửi branchId của chuỗi khác
             * → BE bắt buộc kiểm tra {@code branchId ∈ {root} ∪ children(root)}.</p>
             */
            Integer branchId
    ) {}

    public record UpdateStaffRequest(
            String fullName,
            String email,
            String phone,
            String position,
            StaffRole role,
            Boolean isActive,
            /** Chức danh — null = KHÔNG đổi (PATCH semantics, giống fullName/email/...). */
            Integer jobCategoryId,
            /**
             * Chuyển chi nhánh cho nhân viên (branch delegation — đổi sau khi tạo).
             *
             * <p>NULL  → ROOT (nhân viên TOÀN CHUỖI — đây là "pool" của staff).<br>
             * Non-null → 1 zone CON TRỰC TIẾP của root → cô lập trong chi nhánh đó.</p>
             *
             * <p>CHỈ root đổi được (resolveTargetBranch validate branchId ∈ {root} ∪
             * children(root); zone caller không có con → giữ nguyên). FE PHẢI prefill
             * branchId hiện tại rồi gửi lại, kẻo bỏ trống = vô tình kéo staff về root.</p>
             */
            Integer branchId
    ) {}
}
