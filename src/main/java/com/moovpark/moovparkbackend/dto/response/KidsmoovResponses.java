/*
 * @(#) $(NAME).java    1.0     3/31/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.dto.response;

/*
 * @description
 * @author: Tran Tan Dat
 * @version: 1.0
 * @created: 31-March-2026 4:09 PM
 */

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public class KidsmoovResponses {

    public record ScheduleLessonDto(Integer lessonId, Integer classScheduleId) {}

    public record ScheduleDto(
            Integer id, Integer classId, String className,
            Integer teacherId, String teacherName, Integer partnerId, String partnerName,
            Integer courseId, String courseTitle,
            LocalDate date, LocalTime startTime, LocalTime endTime,
            String status, List<ScheduleLessonDto> scheduleLessons,
            List<LessonDto> lessons, List<StudentDto> studentList
    ) {}

    public record LessonDto(
            Integer id, Integer classScheduleId, Integer courseId,
            String title, String content, List<AttachmentDto> attachments
    ) {}

    public record AttachmentDto(
            Integer id, String fileUrl, String fileType, String description
    ) {}

    public record StudentClassBasicDto(Integer studentId, Integer classId, LocalDateTime registrationDate) {}

    public record ClassDetailDto(
            Integer id, Integer teacherId, String className,
            Integer partnerId, String note, Integer capacity,
            List<StudentClassBasicDto> studentClasses
    ) {}

    public record StudentDto(
            Integer id, Integer parentId, Integer partnerId,
            String fullName, String gender, String cccd,
            LocalDate dateOfBirth, String status, String descriptionJson,
            List<StudentClassBasicDto> studentClasses
    ) {}

    public record ParentDto(
            Integer id, String userId, Integer partnerId,
            String fullName, String phone, String email, String address
    ) {}
}
