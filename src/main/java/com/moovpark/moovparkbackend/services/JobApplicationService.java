package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.JobApplicationRequests.ApplyToJobRequest;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.HireResult;
import com.moovpark.moovparkbackend.dto.response.JobApplicationResponses.JobApplicationSummary;
import com.moovpark.moovparkbackend.models.enums.ApplicationStage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface JobApplicationService {

    /** Public — ứng viên nộp hồ sơ vào 1 JobPost (theo slug, phải đang PUBLISHED). */
    void apply(String jobPostSlug, ApplyToJobRequest request, MultipartFile cvFile);

    /** Partner admin — kanban. */
    Page<JobApplicationSummary> listApplications(Integer jobPostId, Integer partnerId, Pageable pageable);

    void moveStage(Integer jobPostId, Integer applicationId, Integer partnerId, ApplicationStage stage, String note);

    /**
     * Trúng tuyển — sinh User+Teacher (roleKind=TEACHER) hoặc User+Staff (còn lại).
     *
     * @param roleOverride  vai trò hệ thống muốn cấp — BẮT BUỘC khi tin có
     *                      roleKind = OTHER, bỏ qua với các tin còn lại.
     * @param callerIsOwner true nếu người gọi là chủ trường (CENTER/COMPLEX/PARTNER).
     *                      HR (false) không được cấp vai trò ACCOUNTANT — tự phong
     *                      quyền xem hoá đơn/tiền cho người khác là việc chỉ chủ mới quyết.
     */
    HireResult hire(Integer jobPostId, Integer applicationId, Integer partnerId,
                    com.moovpark.moovparkbackend.models.enums.JobRoleKind roleOverride,
                    boolean callerIsOwner);
}
