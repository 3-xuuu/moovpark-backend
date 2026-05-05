package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Response DTOs cho Partner-side Teacher management. */
public class TeacherManagementResponses {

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
            int certificateCount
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
