package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * MoovPassResponse DTOs.
 */
public class MoovPassResponses {

    public record CheckInResult(
            boolean success,
            String message,
            String studentName,
            String className,
            Integer remainingSessions,
            String passCategory, // MoovPass | ClassPass
            String passType      // Daily | Monthly (if Daily then show sessions)
    ) {}

    public record ClassDto(
            Integer id,
            String className,
            Integer partnerId
    ) {}

    public record ScanLogDetailDto(
            Integer moovPassKeyId,
            LocalDateTime scannedAt,
            Integer partnerMoovPassId,
            Integer staffId,
            String partnerName,
            String keyCode,
            Integer passType
    ) {}

    public record TodayHistoryResponse(
            long todayCount,
            long totalCount,
            List<ScanLogDetailDto> logs
    ) {}
}
