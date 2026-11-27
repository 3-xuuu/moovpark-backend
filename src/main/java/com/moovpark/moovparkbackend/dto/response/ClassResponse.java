package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.ClassMode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Class module. Entity NEVER leaks ra controller. */
public class ClassResponse {

    /** Danh sách lớp — kèm student count + teacher (id + name). */
    public record ClassSummary(
            Integer id,
            String className,
            String note,
            Integer capacity,
            Integer numberOfSessions,
            int studentCount,
            // WHY thêm teacherId: GV chủ nhiệm là single source of truth cho buổi học.
            // Form tạo lịch derive GV từ class → cần teacherId ngay trong list (tránh
            // gọi getClass detail từng lớp chỉ để lấy id).
            Integer teacherId,
            String teacherName,
            // WHY thêm partner: cross-zone read (root/complex) trả lớp của nhiều chi
            // nhánh trộn lẫn. Không có nhãn chi nhánh, sales/owner không biết lớp ở
            // địa điểm nào để tư vấn (2 cơ sở xa nhau). List phải tự mang branch.
            Integer partnerId,
            String partnerName,
            LocalDateTime closedAt,
            LocalDateTime createdAt,
            // Khoá + ngày + kiểu lớp (V44). courseTitle null khi lớp chưa gắn khoá.
            Integer courseId,
            String courseTitle,
            LocalDate startDate,
            LocalDate endDate,
            ClassMode classMode,
            /** Lớp nhận học thử (V58). */
            boolean allowTrial,
            LocalDateTime cancellationStartedAt,
            /** Phòng học mặc định của lớp (V160); null nếu chưa chỉ định. */
            String room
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
            LocalDateTime createdAt,
            Integer courseId,
            String courseTitle,
            LocalDate startDate,
            LocalDate endDate,
            ClassMode classMode,
            boolean allowTrial,
            LocalDateTime cancellationStartedAt,
            /** TC-B-02: detail must expose the room like the list/summary does. */
            String room
    ) {}

    public record StudentInClass(
            int studentId,
            String fullName,
            boolean withdrawn,
            LocalDateTime registrationDate,
            /** Kết quả hoàn thành khoá đã chốt ở lớp này (COMPLETED / NOT_COMPLETED); null = chưa có kết luận. */
            String completionResult
    ) {}
}
