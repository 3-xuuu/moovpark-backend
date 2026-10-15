package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.RenewalOfferStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class RenewalOfferResponses {
    private RenewalOfferResponses() {}

    public record OfferDto(Integer id, Integer studentId, String studentName, Integer fromClassId, String fromClassName,
                           Integer toClassId, String toClassName, String courseTitle, RenewalOfferStatus status,
                           LocalDateTime offeredAt, LocalDateTime priorityHoldUntil, LocalDateTime respondedAt,
                           Integer registrationRequestId, String note,
                           Integer earlyBirdPercent, LocalDate earlyBirdUntil) {}

    public record OfferFailure(Integer studentId, Integer toClassId, String message) {}

    public record CreateResult(List<OfferDto> created, List<OfferFailure> failures) {}
}
