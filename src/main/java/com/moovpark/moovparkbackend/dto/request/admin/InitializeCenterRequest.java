package com.moovpark.moovparkbackend.dto.request.admin;

import jakarta.validation.constraints.NotBlank;

public record InitializeCenterRequest(
        /** ISO 3166-1 alpha-2, vd "VN", "SG" — Investment không tự có country, admin chọn tay lúc khởi tạo. */
        @NotBlank String country,

        /**
         * Mô hình Complex (STANDARD | FLAGSHIP | RESORT) — CHỈ dùng cho nhánh MOOVPARK_LICENSING
         * (park vật lý nhiều khu = COMPLEX). Quyết định template public FE.
         * Nhánh MOOVOS_FRANCHISE tạo CENTER nên bỏ qua trường này. Null → default STANDARD.
         */
        String complexModel
) {}
