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

    public record CourseSuggestion(Integer courseId, String courseTitle, String level, Integer levelOrder) {}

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
            List<CourseSuggestion> suggestedCourses,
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
            String parentPhone,
            /** Học viên đã chuyển chính thức từ lead này; null nếu chưa. */
            Integer studentId,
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
            String entryPassCode,
            String entryPassQr,
            LocalDateTime feedbackAt
    ) {}

    public record PublicTrialBookingResult(Integer bookingId, TrialSlot slot, String entryPassCode, String entryPassQr) {}
}
