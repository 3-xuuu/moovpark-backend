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
import com.moovpark.moovparkbackend.services.storage.SignedFileUrl;

public class KidsmoovResponses {

    public record ScheduleLessonDto(Integer lessonId, Integer classScheduleId) {}

    public record ScheduleDto(
            Integer id, Integer classId, String className,
            Integer teacherId, String teacherName, Integer partnerId, String partnerName,
            /**
             * Địa chỉ đơn vị dạy buổi này (P4.5, §11.7) — app phụ huynh / giáo viên hiện cạnh tên
             * chi nhánh, vì một trường nhiều chi nhánh thì "lớp Toán 3" chưa nói được phải tới đâu.
             * Ưu tiên địa chỉ trên bản đồ, rồi địa chỉ hồ sơ; null khi chưa khai.
             */
            String partnerAddress,
            Integer courseId, String courseTitle,
            LocalDate date, LocalTime startTime, LocalTime endTime,
            String status, List<ScheduleLessonDto> scheduleLessons,
            List<LessonDto> lessons, List<StudentDto> studentList
    ) {}

    /**
     * <b>Public-safe Schedule DTO</b> — dùng cho các endpoint
     * {@code /api/public/schedules/...} không yêu cầu auth.
     *
     * <p><b>WHY tách record riêng:</b> {@link ScheduleDto} chứa
     * {@code studentList} với PII (cccd, dateOfBirth, parentId).
     * Trả ra public là vi phạm privacy. Tách type riêng giúp compiler
     * <i>enforce</i> — không thể accidentally đưa {@code StudentDto} vào
     * response public.</p>
     *
     * <p><b>Khác biệt so với {@link ScheduleDto}:</b>
     * <ul>
     *   <li>Bỏ {@code studentList} — không leak danh sách học sinh</li>
     *   <li>Giữ {@code teacherId/partnerId/courseId} — public IDs, FE cần để
     *       link/filter (đã expose trong tenant DTOs)</li>
     *   <li>Giữ {@code lessons} — public marketing content (lesson title,
     *       description, attachments để show preview)</li>
     * </ul>
     */
    public record PublicScheduleDto(
            Integer id, Integer classId, String className,
            Integer teacherId, String teacherName, Integer partnerId, String partnerName,
            Integer courseId, String courseTitle,
            LocalDate date, LocalTime startTime, LocalTime endTime,
            String status, List<ScheduleLessonDto> scheduleLessons,
            List<LessonDto> lessons
    ) {}

    public record LessonDto(
            Integer id, Integer classScheduleId, Integer courseId,
            String title, String content, List<AttachmentDto> attachments
    ) {}

    public record AttachmentDto(
            Integer id, @SignedFileUrl String fileUrl, String fileType, String description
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
