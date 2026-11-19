package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.ApplicationStage;

import java.time.LocalDateTime;

public class JobApplicationResponses {

    /** Admin kanban card — FE tự group theo `stage`. */
    public record JobApplicationSummary(
            Integer id,
            Integer talentProfileId,
            ApplicationStage stage,
            String fullName,
            String email,
            String phone,
            String headline,
            Integer yearsExp,
            String cvUrl,
            String videoUrl,
            String note,
            Integer rating,
            LocalDateTime appliedAt,
            LocalDateTime respondedAt,
            /** NULL = chưa từng mở card này — kanban tô nổi hồ sơ chưa xem. */
            LocalDateTime viewedAt,
            /** Đã là giáo viên / nhân viên của trung tâm trước khi ứng tuyển: Hired không tính phí Talent, không giao lớp qua Talent. */
            boolean existingMember,
            /** Hồ sơ gia sư (V104_1): mã môn, khối, khung giờ rảnh; chứng chỉ mỗi dòng một mục. */
            java.util.List<String> subjects,
            java.util.List<String> gradeLevels,
            java.util.List<com.moovpark.moovparkbackend.dto.response.TalentCertificateResponses.CertificateView> certificates,
            /** Admin MoovPark đã xác minh danh tính. */
            boolean identityVerified,
            boolean teachOnline,
            java.util.List<String> availability,
            /** Điểm khớp với tin; null khi tin không khai dữ liệu lớp gia sư. */
            com.moovpark.moovparkbackend.services.talent.TalentMatchScorer.MatchScore match,
            /** SĐT/email đang bị che (stage NEW/SCREENING/INTERVIEW/REJECTED): FE hiện "hiện khi tới vòng Đề nghị" thay vì ô trống. */
            boolean contactHidden
    ) {}

    /**
     * Kết quả Hire — createdNewAccount=false nghĩa là ứng viên đã có tài khoản
     * từ lần hire trước (TalentProfile.convertedUserId), không tạo trùng.
     */
    public record HireResult(
            Integer applicationId,
            Integer userId,
            String role,
            boolean createdNewAccount,
            /** Placement Talent vừa mở khi hire kèm lớp; null nếu không giao lớp. */
            Integer placementId,
            /** Người sẵn có của trung tâm: không tính phí Talent. */
            boolean existingMember
    ) {}

    /** Kết quả chuyển stage hàng loạt — skipped đếm hồ sơ đã ở stage terminal (HIRED/REJECTED) bị bỏ qua. */
    public record BulkStageResult(int moved, int skipped) {}
}
