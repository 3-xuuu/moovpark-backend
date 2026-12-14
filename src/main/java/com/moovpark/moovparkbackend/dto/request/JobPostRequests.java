package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.EducationReq;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.models.enums.ExperienceReq;
import com.moovpark.moovparkbackend.models.enums.JobLevel;
import com.moovpark.moovparkbackend.models.enums.WorkMode;
import com.moovpark.moovparkbackend.models.enums.SalaryUnit;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Request DTOs cho JobPost (center/complex đăng tin tuyển dụng).
 */
public class JobPostRequests {

    public record CreateJobPostRequest(
            /** job_categories.id — taxonomy 5 khối, xem V20260804_01. */
            @NotNull Integer jobCategoryId,
            @NotBlank @Size(max = 200) String title,
            @NotNull EmploymentType employmentType,
            @PositiveOrZero Integer salaryMin,
            @PositiveOrZero Integer salaryMax,
            @Size(max = 10) String salaryCurrency,
            @NotBlank String country,
            @Size(max = 120) String province,
            /** NULL = không công bố số lượng cần tuyển. */
            @Positive Integer headcount,
            /** NULL = làm việc tại địa chỉ trung tâm. */
            @Size(max = 255) String workAddress,
            @PositiveOrZero Integer minYearsExp,
            @Size(max = 255) String workingHours,
            LocalDate startsOn,
            @Size(max = 150) String contactName,
            @Size(max = 50) String contactPhone,
            /** NULL = không đặt hạn, tin sống tới khi tự đóng. */
            LocalDate expiresOn,
            @Size(max = 20000) String description,
            /** Mỗi phần tử = 1 dòng yêu cầu — service join bằng "\n" khi lưu. */
            @Size(max = 50) java.util.List<@Size(max = 500) String> requirements,
            @Size(max = 50) java.util.List<@Size(max = 500) String> benefits,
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
            Integer classId,
            // ── Bộ lọc kiểu JobsGo (Phase 4). Tất cả nullable: nháp lưu thiếu được, kiểm đủ ở bước gửi/đăng (JobPostPublishValidator). ──
            JobLevel jobLevel,
            ExperienceReq experienceReq,
            EducationReq educationReq,
            @Size(max = 10) java.util.List<@Size(max = 40) String> certificateCodes,
            WorkMode workMode,
            Boolean salaryNegotiable,
            @Size(max = 40) String provinceCode,
            @Size(max = 40) String wardCode,
            @Size(max = 5) java.util.List<@Size(max = 40) String> fieldCodes
    ) {
        /** Lương tối thiểu không được lớn hơn tối đa (chỉ kiểm khi gửi cả hai). */
        @AssertTrue(message = "salaryMin must not be greater than salaryMax")
        public boolean isSalaryRangeValid() {
            return salaryMin == null || salaryMax == null || salaryMin <= salaryMax;
        }
    }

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
            @Size(max = 200) String title,
            EmploymentType employmentType,
            @PositiveOrZero Integer salaryMin,
            @PositiveOrZero Integer salaryMax,
            @Size(max = 10) String salaryCurrency,
            String country,
            @Size(max = 120) String province,
            @Positive Integer headcount,
            @Size(max = 255) String workAddress,
            @PositiveOrZero Integer minYearsExp,
            @Size(max = 255) String workingHours,
            LocalDate startsOn,
            @Size(max = 150) String contactName,
            @Size(max = 50) String contactPhone,
            LocalDate expiresOn,
            @Size(max = 20000) String description,
            @Size(max = 50) java.util.List<@Size(max = 500) String> requirements,
            @Size(max = 50) java.util.List<@Size(max = 500) String> benefits,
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
            Integer classId,
            // ── Bộ lọc kiểu JobsGo (Phase 4). Tất cả nullable: nháp lưu thiếu được, kiểm đủ ở bước gửi/đăng (JobPostPublishValidator). ──
            JobLevel jobLevel,
            ExperienceReq experienceReq,
            EducationReq educationReq,
            @Size(max = 10) java.util.List<@Size(max = 40) String> certificateCodes,
            WorkMode workMode,
            Boolean salaryNegotiable,
            @Size(max = 40) String provinceCode,
            @Size(max = 40) String wardCode,
            @Size(max = 5) java.util.List<@Size(max = 40) String> fieldCodes
    ) {
        /** Lương tối thiểu không được lớn hơn tối đa (chỉ kiểm khi gửi cả hai). */
        @AssertTrue(message = "salaryMin must not be greater than salaryMax")
        public boolean isSalaryRangeValid() {
            return salaryMin == null || salaryMax == null || salaryMin <= salaryMax;
        }
    }
}
