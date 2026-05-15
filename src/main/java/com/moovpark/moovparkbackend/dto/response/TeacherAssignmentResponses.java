package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.AssignmentStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTOs cho luong "Teacher Assignment" — zone admin gan/bo gan teacher pool
 * tu root tenant (Complex/Center) vao zone cua minh.
 */
public final class TeacherAssignmentResponses {

    private TeacherAssignmentResponses() {}

    /**
     * Row hien thi tren UI /admin/teacher-assignments cua zone:
     * teacher tu pool root + co toggle "assigned to current zone?".
     *
     * WHY include {@code assignmentId}?
     *   -> UI can de goi DELETE /assignments/{id} khi bo gan. Null = chua tung
     *      gan -> goi POST tao moi.
     */
    public record AssignableTeacherRow(
            Integer teacherId,
            String fullName,
            String email,
            String avatar,
            String areaOfExpertise,
            boolean assigned,                    // co dang ACTIVE o zone hien tai khong
            Integer assignmentId,                // null neu chua tung gan
            AssignmentStatus assignmentStatus,   // null neu chua tung gan
            LocalDateTime assignedAt             // null neu chua tung gan
    ) {}

    public record AssignmentDetail(
            Integer id,
            Integer teacherId,
            Integer zoneId,
            String teacherName,
            String zoneName,
            AssignmentStatus status,
            LocalDateTime assignedAt
    ) {}

    /** Paginated list cho /admin/teacher-assignments. */
    public record AssignableTeacherPage(
            List<AssignableTeacherRow> items,
            long totalAssigned,
            long totalPool
    ) {}
}
