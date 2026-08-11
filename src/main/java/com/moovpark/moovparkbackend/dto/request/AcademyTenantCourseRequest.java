package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.AcademyAccessMode;
import com.moovpark.moovparkbackend.models.enums.AcademyCourseLevel;
import jakarta.validation.constraints.NotBlank;

/**
 * Payload tạo/sửa khoá học RIÊNG của 1 tenant (Phase 7).
 *
 * <p>WHY thiếu {@code isMandatory} và {@code certificateTemplateId} so với
 * {@link AcademyCourseRequest} của SYSTEM_ADMIN?
 * <ul>
 *   <li>{@code isMandatory}: cổng onboarding CENTER ({@code OnboardingServiceImpl})
 *   chỉ đọc khoá {@code partnerId IS NULL}. Cho tenant tự bật cờ này sẽ hiện badge
 *   "Bắt buộc" trên khoá của họ mà không hề có tác dụng chặn gì — gây hiểu lầm.</li>
 *   <li>{@code certificateTemplateId}: template chứng chỉ thuộc về 1 rootTenantId
 *   khác nhau; cho phép nhập tự do id sẽ mở đường xem lén layout mẫu chứng chỉ
 *   của tenant khác. Khoá tenant tự tạo dùng LUÔN bố cục Academy mặc định (đã có
 *   sẵn trong {@code AcademyCertificateServiceImpl}), không cần chọn mẫu.</li>
 * </ul>
 */
public record AcademyTenantCourseRequest(
        String slug,
        @NotBlank String title,
        String summary,
        String description,
        String coverImageUrl,
        String audienceRoles,
        AcademyAccessMode accessMode,
        AcademyCourseLevel level,
        Boolean isPublished,
        Integer sortOrder
) {
}
