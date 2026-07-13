package com.moovpark.moovparkbackend.dto.response;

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
