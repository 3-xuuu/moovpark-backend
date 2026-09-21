package com.moovpark.moovparkbackend.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Request để tạo/save RegistrationRequest.
 *
 * <p>KHÔNG có {@code status}: đơn mới luôn PENDING, trạng thái chỉ đổi qua luồng
 * confirm-invoice / approve (ROLE-AUDIT H1a). Client gửi {@code status} sẽ bị Jackson bỏ qua.</p>
 */
public record RegistrationRequest(
        @NotNull Integer studentId,
        @NotNull Integer classId,
        Integer parentId,
        String note
) {}
