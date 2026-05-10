package com.moovpark.moovparkbackend.dto.response.portal;

public record BookingResponse(
        boolean success,
        String message,
        Integer meetingId,
        String meetingLink
) {}
