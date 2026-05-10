package com.moovpark.moovparkbackend.dto.request.portal;

public record BookingRequest(
        String date,
        String time,
        Integer duration,
        String meetingType,
        String note,
        String type
) {}
