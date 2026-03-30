package com.moovpark.moovparkbackend.dto.response;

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
}
