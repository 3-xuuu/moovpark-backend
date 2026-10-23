package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Request DTOs cho JobPost (center/complex đăng tin tuyển dụng).
 */
public class JobPostRequests {

    public record CreateJobPostRequest(
            /** job_categories.id — taxonomy 5 khối, xem V20260804_01. */
            @NotNull Integer jobCategoryId,
            @NotBlank String title,
            @NotNull EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            @NotBlank String country,
            String province,
            /** NULL = không công bố số lượng cần tuyển. */
            Integer headcount,
            /** NULL = làm việc tại địa chỉ trung tâm. */
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            String contactPhone,
            /** NULL = không đặt hạn, tin sống tới khi tự đóng. */
            LocalDate expiresOn,
            String description,
            /** Mỗi phần tử = 1 dòng yêu cầu — service join bằng "\n" khi lưu. */
            java.util.List<String> requirements,
            java.util.List<String> benefits,
            /** "Hot / Việc làm gấp" — null ở Update = KHÔNG đổi (PATCH semantics). */
            Boolean urgent,
            SalaryUnit salaryUnit,
            /** Mã TutorSubject. */
            java.util.List<String> subjects,
            /** Mã GradeLevel. */
            java.util.List<String> gradeLevels,
            /** Bỏ trống cả hai → lấy toạ độ trung tâm. */
            Double latitude,
            Double longitude,
            Boolean online,
            /** Mã khung giờ, ví dụ MON_MORNING. */
            java.util.List<String> scheduleSlots,
            /** Lớp có sẵn của trung tâm (hoặc chi nhánh) mà tin tuyển cho; Hired điền sẵn lớp này. */
            Integer classId
    ) {}

    /**
     * Bộ lọc lớp gia sư trên trang tìm việc công khai. Mọi trường tuỳ chọn.
     * Có latitude/longitude thì lọc trong radiusKm (mặc định 10) và xếp gần trước;
     * tin online luôn lọt qua lọc khoảng cách. online=true thì chỉ lấy tin online.
     */
    public record TutoringJobFilter(
            String subject,
            String gradeLevel,
            Double latitude,
            Double longitude,
            Integer radiusKm,
            Boolean online
    ) {
        public boolean hasLocation() {
            return latitude != null && longitude != null;
        }
    }

    public record UpdateJobPostRequest(
            Integer jobCategoryId,
            String title,
            EmploymentType employmentType,
            Integer salaryMin,
            Integer salaryMax,
            String salaryCurrency,
            String country,
            String province,
            Integer headcount,
            String workAddress,
            Integer minYearsExp,
            String workingHours,
            LocalDate startsOn,
            String contactName,
            String contactPhone,
            LocalDate expiresOn,
            String description,
            java.util.List<String> requirements,
            java.util.List<String> benefits,
            /** "Hot / Việc làm gấp" — null = KHÔNG đổi (PATCH semantics). */
            Boolean urgent,
            SalaryUnit salaryUnit,
            /** null = không đổi, danh sách rỗng = xoá. Tương tự gradeLevels, scheduleSlots. */
            java.util.List<String> subjects,
            java.util.List<String> gradeLevels,
            /** Gửi cả hai để đổi vị trí; null cả hai = không đổi. */
            Double latitude,
            Double longitude,
            Boolean online,
            java.util.List<String> scheduleSlots,
            /** null = không đổi, 0 = bỏ gắn lớp. */
            Integer classId
    ) {}
}
