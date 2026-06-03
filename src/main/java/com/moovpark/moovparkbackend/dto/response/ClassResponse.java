package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Class module. Entity NEVER leaks ra controller. */
public class ClassResponse {

    /** Danh sách lớp — kèm student count + teacher name. */
    public record ClassSummary(
            Integer id,
            String className,
            String note,
            Integer capacity,
            Integer numberOfSessions,
            int studentCount,
            String teacherName,
            LocalDateTime closedAt,
            LocalDateTime createdAt
    ) {}

    /** Chi tiết lớp — kèm danh sách students. */
    public record ClassDetail(
            Integer id,
            String className,
            String note,
            Integer capacity,
            Integer numberOfSessions,
            Integer teacherId,
            String teacherName,
            int partnerId,
            List<StudentInClass> students,
            LocalDateTime closedAt,
            LocalDateTime createdAt
    ) {}

    public record StudentInClass(
            int studentId,
            String fullName,
            boolean withdrawn,
            LocalDateTime registrationDate
    ) {}
}
