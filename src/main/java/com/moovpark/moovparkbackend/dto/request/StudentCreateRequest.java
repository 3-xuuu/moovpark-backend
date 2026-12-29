package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.List;

/**
 * CreateStudent request — dual-mode:
 * - parentId != null → link to existing parent
 * - parentId == null → create new parent (userName + password required)
 */
public record StudentCreateRequest(
        @NotBlank String fullName,
        String gender,
        @jakarta.validation.constraints.PastOrPresent LocalDate dateOfBirth,
        String status,

        // Existing parent mode
        Integer parentId,

        // New parent mode
        String parentFullName,
        String parentPhone,
        String parentEmail,
        String parentAddress,
        String userName,
        String password,

        /**
         * Branch delegation (P5): center nhà khi ROOT tạo HS (chọn chi nhánh).
         * Bỏ trống → HS cấp chuỗi (branch null). Zone tạo: BE ép branch = zone, bỏ qua field này.
         */
        Integer branchId,

        List<StudentResponse.DescriptionItem> descriptions,

        /**
         * Phụ huynh đã đồng ý nhận ưu đãi / lời mời quay lại của trung tâm (ghi nhận tại quầy, nguồn STAFF). Chỉ {@code true} có tác
         * dụng: bỏ trống hoặc {@code false} không đổi lựa chọn phụ huynh đã có (vd. đã bật trong app).
         */
        Boolean marketingConsent,

        /**
         * TC-C-01: {@code true} = nhân viên đã xem cảnh báo trùng hồ sơ (cùng phụ huynh + họ tên + ngày sinh) và vẫn muốn
         * tạo. Bỏ trống/false: trùng thì trả 409 {@code DUPLICATE_STUDENT}.
         */
        Boolean confirmDuplicate
) {
    /** Giữ chữ ký cũ (14 trường) cho các nơi tạo học viên nội bộ — không bao giờ ghi đè cảnh báo trùng. */
    public StudentCreateRequest(String fullName, String gender, LocalDate dateOfBirth, String status, Integer parentId,
                                String parentFullName, String parentPhone, String parentEmail, String parentAddress,
                                String userName, String password, Integer branchId,
                                List<StudentResponse.DescriptionItem> descriptions, Boolean marketingConsent) {
        this(fullName, gender, dateOfBirth, status, parentId, parentFullName, parentPhone, parentEmail, parentAddress,
                userName, password, branchId, descriptions, marketingConsent, null);
    }
}
