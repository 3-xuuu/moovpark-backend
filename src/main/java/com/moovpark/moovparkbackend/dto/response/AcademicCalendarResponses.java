package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.ClassMode;
import com.moovpark.moovparkbackend.models.enums.PeriodStatus;
import com.moovpark.moovparkbackend.models.enums.ReleaseMode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

public final class AcademicCalendarResponses {

    private AcademicCalendarResponses() {}

    public record YearResponse(Integer id, Map<String, String> name, LocalDate startDate, LocalDate endDate) {}

    public record PeriodTypeResponse(Integer id, String code, Map<String, String> label, int sortOrder) {}

    public record PeriodResponse(
            Integer id,
            Integer yearId,
            Integer parentId,
            Integer periodTypeId,
            String periodTypeCode,
            Map<String, String> name,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime gradingDueAt,
            LocalDateTime releaseAt,
            PeriodStatus status,
            int approvalSteps,
            ReleaseMode releaseMode,
            LocalDateTime lockedAt,
            String unlockReason,
            Integer sourceClassId,
            long classCount
    ) {}

    public record PeriodClassResponse(
            Integer classId,
            String className,
            Integer branchId,
            Integer courseId,
            String courseTitle,
            LocalDate startDate,
            LocalDate endDate,
            ClassMode classMode,
            /** Khung đánh giá đã chốt cho lớp trong kỳ (null = lớp chấm theo mẫu cũ). */
            Integer frameworkId
    ) {}
}
