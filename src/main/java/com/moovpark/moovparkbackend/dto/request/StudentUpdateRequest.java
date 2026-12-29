package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/** Update student + parent info together — no class changes here (use BulkAssign/Withdraw). */
public record StudentUpdateRequest(
        @NotNull Integer id,
        @NotBlank String fullName,
        String gender,
        @jakarta.validation.constraints.PastOrPresent LocalDate dateOfBirth,
        String status,

        @NotNull Integer parentId,
        String parentFullName,
        String parentPhone,
        String parentEmail,
        String parentAddress,

        /**
         * Branch delegation (P5): center nhà của HS — CHỈ root đổi được.
         *   - null  = đẩy HS lên pool CẤP CHUỖI (học chéo mọi chi nhánh).
         *   - <id>  = gán về 1 chi nhánh cụ thể (validate là con của root).
         * Zone caller: BE ép = zone (không đổi được ownership).
         */
        Integer branchId,

        List<StudentResponse.DescriptionItem> descriptions,

        /** Đồng ý nhận ưu đãi của phụ huynh (nguồn STAFF). {@code null} = không đổi. */
        Boolean parentMarketingConsent
) {}
