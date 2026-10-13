package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.MakeupRightSource;
import com.moovpark.moovparkbackend.models.enums.MakeupRightStatus;

import java.time.LocalDate;
import java.time.LocalTime;

public final class MakeupResponses {

    private MakeupResponses() {}

    /** Một quyền học bù. Các trường {@code booked*} chỉ có khi đã đặt buổi. */
    public record MakeupRightDto(Integer id, Integer studentId, Integer homeClassId, String homeClassName,
                                 MakeupRightSource source, Integer sourceScheduleId, LocalDate sourceDate,
                                 LocalDate expiresOn, MakeupRightStatus status,
                                 Integer bookedScheduleId, LocalDate bookedDate, LocalTime bookedStartTime,
                                 String bookedClassName) {}

    /** Một buổi có thể đặt học bù. {@code seatsLeft} null = lớp không giới hạn sĩ số. */
    public record MakeupOption(Integer scheduleId, Integer classId, String className, LocalDate date,
                               LocalTime startTime, LocalTime endTime, Integer seatsLeft) {}
}
