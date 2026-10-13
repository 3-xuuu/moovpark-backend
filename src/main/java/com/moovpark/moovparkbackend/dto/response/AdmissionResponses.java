package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.assessment.AssessmentEngine;
import com.moovpark.moovparkbackend.models.enums.PlacementTestStatus;
import com.moovpark.moovparkbackend.models.enums.TrialBookingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

/** Tuyển sinh có lịch: kiểm tra đầu vào và học thử (docs/VONG_DOI_HOC_VIEN_PLAN.md L3). */
public final class AdmissionResponses {

    private AdmissionResponses() {}

    public record PlacementTestDto(
            Integer id,
            Integer leadId,
            String parentName,
            String childName,
            Integer courseId,
            String courseTitle,
            Integer frameworkId,
            LocalDateTime scheduledAt,
            Integer examinerStaffId,
            Integer examinerTeacherId,
            PlacementTestStatus status,
            BigDecimal resultScore,
            String resultLevel,
            String resultNotes,
            List<AssessmentEngine.Entry> entries,
            AssessmentEngine.Output calc,
            Map<String, String> certificate,
            Integer recommendedCourseId,
            String recommendedCourseTitle,
            LocalDate validUntil,
            /** Đã quá hạn dùng để xếp lớp. */
            boolean expired,
            LocalDateTime completedAt
    ) {}

    /** Một buổi học thử còn nhận được. {@code seatsLeft} null = lớp không giới hạn sĩ số. */
    public record TrialSlot(
            Integer scheduleId,
            Integer classId,
            String className,
            Integer courseId,
            String courseTitle,
            Integer partnerId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            Integer seatsLeft
    ) {}

    public record TrialBookingDto(
            Integer id,
            Integer leadId,
            String parentName,
            String childName,
            Integer classId,
            String className,
            Integer scheduleId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            TrialBookingStatus status,
            String teacherFeedback,
            Integer recommendedCourseId,
            String recommendedCourseTitle,
            LocalDateTime feedbackAt
    ) {}

    public record PublicTrialBookingResult(Integer bookingId, TrialSlot slot) {}
}
