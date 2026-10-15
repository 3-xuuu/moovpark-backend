package com.moovpark.moovparkbackend.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.moovpark.moovparkbackend.models.enums.GuaranteeStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class GuaranteeResponses {
    private GuaranteeResponses() {}

    /**
     * Một cam kết đầu ra. {@code conditions} là ảnh chụp lúc chốt kết quả: {@code attendancePct} / {@code minAttendancePct},
     * {@code homeworkPct} / {@code minHomeworkPct}, {@code classificationLevel} / {@code requiredClassificationCodes}, và
     * {@code failed} — danh sách điều kiện hụt (ATTENDANCE | HOMEWORK | CLASSIFICATION).
     */
    public record GuaranteeDto(Integer id, Integer studentId, String studentName, Integer classId, String className,
                               GuaranteeStatus status, boolean conditionsMet, JsonNode conditions, LocalDate resultDeadline,
                               LocalDateTime resultRecordedAt, String resultNote, String resultEvidenceUrl,
                               LocalDate retakeValidUntil, Integer retakeRegistrationId) {}
}
