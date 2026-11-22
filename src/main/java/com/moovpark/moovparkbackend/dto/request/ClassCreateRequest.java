package com.moovpark.moovparkbackend.dto.request;

import com.moovpark.moovparkbackend.models.enums.ClassMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/** Request để tạo/sửa lớp học. */
public record ClassCreateRequest(
        @NotBlank String className,
        String note,
        /** Sĩ số. Optional; nếu có phải > 0 (TC-B-02: sĩ số 0 từng được chấp nhận). */
        @Positive Integer capacity,
        /** Số buổi của lớp — dùng cấp MoovPass. Optional; nếu có phải > 0. */
        @Positive Integer numberOfSessions,
        Integer teacherId,
        /** Khoá lớp dạy. Optional; nếu có phải thuộc cùng cây tenant với lớp. */
        Integer courseId,
        /** Khai giảng. Optional. */
        LocalDate startDate,
        /** Bế giảng dự kiến. Optional; nếu có cùng startDate thì không được trước startDate. */
        LocalDate endDate,
        /** COHORT (mặc định) hoặc ROLLING. Null → giữ giá trị hiện tại khi sửa, COHORT khi tạo. */
        ClassMode classMode,
        /** Phòng học mặc định (tối đa 80 ký tự). Null = giữ nguyên khi sửa; chuỗi rỗng = bỏ phòng. */
        @jakarta.validation.constraints.Size(max = 80) String room,
        /** TC-B-02, create only: also generate the class sessions from {@code weeklySlots} (needs startDate and endDate or numberOfSessions). */
        Boolean generateSessions,
        /** Weekly time slots used when {@code generateSessions} is true. */
        java.util.List<@jakarta.validation.Valid WeeklySlot> weeklySlots
) {
    public record WeeklySlot(
            @jakarta.validation.constraints.NotNull java.time.DayOfWeek dayOfWeek,
            @jakarta.validation.constraints.NotNull java.time.LocalTime startTime,
            @jakarta.validation.constraints.NotNull java.time.LocalTime endTime) {}

    /** Callers that do not generate sessions. */
    public ClassCreateRequest(String className, String note, Integer capacity, Integer numberOfSessions,
                              Integer teacherId, Integer courseId, LocalDate startDate, LocalDate endDate,
                              ClassMode classMode, String room) {
        this(className, note, capacity, numberOfSessions, teacherId, courseId, startDate, endDate, classMode, room,
                null, null);
    }
}
