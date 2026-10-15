package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CompletionResult;
import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;
import com.moovpark.moovparkbackend.models.enums.RenewalOutcomeType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class RenewalPlanResponses {
    private RenewalPlanResponses() {}

    /**
     * reason: NEXT_COURSE (khoá tiếp theo của lộ trình) | RETAKE (học lại cùng khoá khi chưa hoàn thành) | RETAKE_NOT_PROMOTED
     * (đã hoàn thành nhưng xếp loại chưa đủ điều kiện lên level). freeSeats null = không giới hạn.
     */
    public record ClassCandidate(Integer classId, String className, String courseTitle, LocalDate startDate,
                                 Long freeSeats, String reason) {}

    /**
     * {@code promote}: đề xuất lên level theo xếp loại phiếu kỳ cuối đã duyệt (true = lên khoá tiếp, false = học lại cùng khoá,
     * null = khung không dùng cờ lên level nên chỉ xét hoàn thành / chưa hoàn thành).
     */
    public record StudentSuggestion(Integer studentId, String studentName, CompletionResult completionResult,
                                    Boolean promote, List<ClassCandidate> candidates) {}

    public record OfferSummary(Integer id, RenewalOfferStatus status, Integer toClassId, String toClassName,
                               LocalDateTime priorityHoldUntil) {}

    public record SurveySummary(String status, String continueIntent) {}

    /**
     * Một dòng của bảng theo dõi tái tục. {@code state}: CONTINUING (đã nhận đề nghị hoặc nhân viên ghi), OFFERED (đang giữ chỗ chờ
     * phụ huynh), CONSIDERING, NOT_CONTINUING hoặc NONE (chưa có gì). {@code needsCallback}: phụ huynh trả lời khảo sát YES / MAYBE
     * mà chưa có đề nghị đang chờ và chưa ai chốt kết quả — việc gọi lại còn mở.
     */
    public record BoardRow(Integer studentId, String studentName, CompletionResult completionResult, OfferSummary offer,
                           SurveySummary survey, RenewalOutcomeType outcome, String outcomeReason, Integer assigneeUserId,
                           String state, boolean needsCallback) {}
}
