package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Reception Response DTOs.
 */
public class ReceptionResponses {

    public record StudentListItem(
            Integer id,
            String fullName,
            LocalDate dateOfBirth,
            String classes,
            List<Integer> classIds,
            String status,
            String parentFullName,
            String parentPhone,
            String parentEmail
    ) {}

    public record GenerateFormData(
            List<UserSelection> users,
            List<ClassSelection> classes
    ) {}

    public record UserSelection(String id, String name) {}
    public record ClassSelection(Integer id, String className) {}

    public record RegistrationRequestDetail(
            Integer id,
            Integer studentId,
            String studentName,
            Integer classId,
            String className,
            Integer parentId,
            String parentName,
            LocalDateTime requestedAt,
            String status,
            String note
    ) {}
}
