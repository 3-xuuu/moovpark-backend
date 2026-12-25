package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.BulkStageResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface JobApplicationService {

    /** Kéo thẻ / chuyển hàng loạt sang HIRED: chỉ {@link #hire} được đặt HIRED. */
    String USE_HIRE_ENDPOINT = "USE_HIRE_ENDPOINT";

    /**
     * HIRED chỉ đi qua {@link #hire}: ở đó mới có chặn ví, kiểm chủ trung tâm, tạo tài khoản, placement và phí Talent. Đổi stage
     * thẳng sang HIRED sẽ bỏ qua toàn bộ các bước đó (TALENT_PLAN B1).
     */
    static void assertManualStageAllowed(ApplicationStage stage) {
        if (stage == ApplicationStage.HIRED) {
            throw new com.moovpark.moovparkbackend.exceptions.BusinessException(USE_HIRE_ENDPOINT,
                    "Use the Hire action to hire a candidate; the stage cannot be set to HIRED directly.");
        }
    }

    /**
     * Ứng viên ĐANG ĐĂNG NHẬP nộp hồ sơ vào 1 JobPost (theo slug, phải đang PUBLISHED).
     *
     * <p>Danh tính lấy từ JWT chứ không từ body: trước 2026-08-04 endpoint này là
     * public và tự tạo TalentProfile theo email gõ tay, nên bất kỳ ai cũng nộp
     * được dưới email người khác và trung tâm không có cách nào biết.</p>
     *
     * @param talentEmail email trong JWT ứng viên (TalentProfile#email).
     * @param cvFile      CV mới, tuỳ chọn — bỏ trống thì dùng lại CV trong hồ sơ.
     */
    void apply(String jobPostSlug, String talentEmail, MultipartFile cvFile);

    /** Partner admin — kanban. */
    Page<JobApplicationSummary> listApplications(Integer jobPostId, Integer partnerId, Pageable pageable);

    /**
     * Thẻ hồ sơ cho các đơn đã được kiểm quyền ở nơi gọi (màn "Tất cả ứng viên"). {@code jobsById}
     * phải chứa tin của mọi đơn; {@code hiringPartnerId} của từng tin dùng để nhận diện người sẵn có.
     */
    java.util.List<JobApplicationSummary> summarize(java.util.List<com.moovpark.moovparkbackend.models.JobApplication> applications,
                                                    java.util.Map<Integer, com.moovpark.moovparkbackend.models.JobPost> jobsById);

    /** Excel nhiều tin (có cột tin tuyển và mức khớp). Đơn đã được kiểm quyền ở nơi gọi. */
    byte[] exportApplicationsAcrossJobs(java.util.List<com.moovpark.moovparkbackend.models.JobApplication> applications,
                                        java.util.Map<Integer, com.moovpark.moovparkbackend.models.JobPost> jobsById,
                                        String lang, String exportedByName);

    void moveStage(Integer jobPostId, Integer applicationId, Integer partnerId, ApplicationStage stage, String note);

    /**
     * Chuyển stage hàng loạt (bulk action kanban). Hồ sơ đã ở stage terminal
     * (HIRED/REJECTED) bị BỎ QUA thay vì làm hỏng cả batch — {@code skipped}
     * báo lại số đó để FE toast rõ ràng ("Đã chuyển 8, bỏ qua 2 hồ sơ đã chốt").
     */
    BulkStageResult bulkMoveStage(Integer jobPostId, Integer partnerId, List<Integer> applicationIds, ApplicationStage stage);

    /** Đánh dấu 1 hồ sơ "đã xem" — kanban gọi khi admin mở/click vào card lần đầu. */
    void markViewed(Integer jobPostId, Integer applicationId, Integer partnerId);

    /**
     * Talent Lite: chỉ đánh dấu HIRED — không tạo tài khoản, không xếp lớp, không phí buổi dạy, không kiểm ví
     * (docs/TALENT_PLAN.md Phase 1). Tổ chức MoovOS dùng {@link #hire}.
     */
    void markHiredLite(Integer applicationId, Integer partnerId);

    /** Tin tuyển của một hồ sơ — cho các route theo id hồ sơ (khu nhà tuyển dụng Lite). 404 nếu không có. */
    Integer jobPostIdOf(Integer applicationId);

    /**
     * Xuất Excel danh sách hồ sơ ứng tuyển của 1 tin.
     *
     * @param applicationIds null/rỗng = xuất TOÀN BỘ hồ sơ của tin; có giá trị = chỉ
     *                       những hồ sơ được chọn (bulk checkbox ở kanban). Id không
     *                       thuộc tin này bị lọc bỏ âm thầm (không phải lỗi).
     * @param exportedByName tên người xuất — ghi vào dòng cuối sheet để truy vết.
     */
    byte[] exportApplicationsExcel(Integer jobPostId, Integer partnerId, List<Integer> applicationIds,
                                    String lang, String exportedByName);

    /**
     * Trúng tuyển — sinh User+Teacher (category.track=TEACHER) hoặc User+Staff (còn lại).
     *
     * @param staffRoleOverride vai trò hệ thống muốn cấp — BẮT BUỘC khi category
     *                          không có defaultStaffRole (Bảo mẫu/IT Support/Thủ
     *                          kho/Tạp vụ/Bảo trì), bỏ qua với category còn lại.
     * @param callerIsOwner     true nếu người gọi là chủ trường (CENTER/COMPLEX/PARTNER).
     *                          HR (false) không được cấp vai trò ACCOUNTANT — tự phong
     *                          quyền xem hoá đơn/tiền cho người khác là việc chỉ chủ mới quyết.
     * @param classId           (tuỳ chọn, chỉ với tin giáo viên) lớp giao cho gia sư ngay khi hire; có lớp thì mở placement
     *                          để tính phí Talent vào ví.
     * @param teacherPayPerSession (tuỳ chọn, chỉ tin giáo viên; chủ trung tâm và HR đều nhập được) lương gia sư mỗi buổi: mở hợp đồng lương theo buổi
     *                          để kế toán không phải ký tay; giáo viên đã có hợp đồng mở thì giữ nguyên.
     *                          Bắt buộc khi Hired gia sư Talent lúc ví phí Talent đang bật: phí Talent là 5% của mức lương này,
     *                          tính cho mọi buổi gia sư dạy ở trung tâm trong thời hạn tính phí.
     */
    HireResult hire(Integer jobPostId, Integer applicationId, Integer partnerId,
                    com.moovpark.moovparkbackend.models.enums.StaffRole staffRoleOverride,
                    boolean callerIsOwner, Integer classId,
                    java.math.BigDecimal teacherPayPerSession);
}
