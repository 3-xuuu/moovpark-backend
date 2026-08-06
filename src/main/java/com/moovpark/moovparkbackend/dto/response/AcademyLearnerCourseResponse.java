package com.moovpark.moovparkbackend.dto.response;

/**
 * 1 dòng trong danh sách "Học của tôi".
 *
 * <p>WHY bọc course + enrollment thay vì nhét progressPct thẳng vào
 * {@link AcademyCourseResponse}? → Cùng một DTO khoá học được dùng ở mặt public
 * (không có người học nào). Nhét trường tiến độ vào đó sẽ tạo ra một đống field
 * luôn null ở nửa số ngữ cảnh sử dụng.</p>
 *
 * <p>{@code enrollment} null = chưa ghi danh (khoá gợi ý).</p>
 */
public record AcademyLearnerCourseResponse(
        AcademyCourseResponse course,
        AcademyEnrollmentResponse enrollment
) {
}
