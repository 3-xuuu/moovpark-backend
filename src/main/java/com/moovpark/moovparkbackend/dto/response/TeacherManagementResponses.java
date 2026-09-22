package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Partner-side Teacher management. */
public class TeacherManagementResponses {

    /**
     * Lightweight DTO cho dropdown (Class form, Schedule, etc.).
     * WHY tach record: payload minimal (~50 bytes/row), cache duoc client-side.
     */
    public record TeacherDropdown(
            Integer id,
            String fullName
    ) {}

    /**
     * Kết quả khoá/mở khoá GV (ROLE-AUDIT P1-11, sửa 22/09/2026). Khoá (active=false)
     * LUÔN thành công ngay (khớp P1-4 — cắt quyền truy cập không phụ thuộc dữ liệu
     * vận hành) — {@code futureSchedules} chỉ mang tính THÔNG BÁO cho quản lý biết
     * cần xếp người thay, không chặn hành động khoá. Mở khoá (active=true):
     * {@code futureSchedules} luôn rỗng (không có ý nghĩa).
     */
    public record ToggleTeacherStatusResult(
            boolean active,
            List<FutureScheduleSummary> futureSchedules
    ) {}

    /** 1 buổi học tương lai còn gán cho GV vừa bị khoá — đủ để FE render bảng "cần xếp lại". */
    public record FutureScheduleSummary(
            Integer scheduleId,
            Integer classId,
            String className,
            LocalDate date
    ) {}

    /** Danh sách giáo viên — kèm partner name (center-aware). */
    public record TeacherSummary(
            Integer id,
            String fullName,
            String email,
            String phoneNumber,
            String degree,
            String avatar,
            boolean isActive,
            boolean showOnWeb,
            String partnerName,
            int certificateCount,
            /** Chức danh (job_categories) — null = chưa gán. FE join /api/public/job-categories để lấy tên/khối. */
            Integer jobCategoryId
    ) {}

    /** Chi tiết giáo viên — kèm certificates. */
    public record TeacherDetail(
            Integer id,
            String fullName,
            String email,
            String phoneNumber,
            String degree,
            boolean isActive,
            boolean showOnWeb,
            LocalDate dateOfBirth,
            String gender,
            String address,
            String avatar,
            String areaOfExpertise,
            String yearsOfExperience,
            String portfolioUrl,
            String tellUs,
            Integer jobCategoryId,
            List<CertificateInfo> certificates
    ) {}

    public record CertificateInfo(
            Integer id,
            String title,
            String fileUrl,
            LocalDateTime expiryDate
    ) {}

    /** Giáo viên chưa thuộc partner nào — cho InviteTeacher. */
    public record InvitableTeacher(
            Integer id,
            String fullName,
            String email,
            String areaOfExpertise
    ) {}

    /** Đơn ứng tuyển / lời mời — cho TeacherApplications / Invitations. */
    public record RequestSummary(
            Integer id,
            int teacherId,
            String teacherName,
            String teacherEmail,
            String requestType,
            String status,
            String message,
            LocalDateTime sentAt,
            LocalDateTime respondedAt
    ) {}
}
