package com.moovpark.moovparkbackend.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateWeeklyScheduleRequest {
    private Long teacherId;
    private Integer partnerId;
    private LocalDate fromDate;
    private LocalDate toDate;
    private List<WeeklyScheduleItem> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WeeklyScheduleItem {
        private String dayOfWeek; // Monday, Tuesday, etc.
        private Long classId;
        private List<Long> lessonIds;
        private LocalTime startTime;
        private LocalTime endTime;
    }
}
