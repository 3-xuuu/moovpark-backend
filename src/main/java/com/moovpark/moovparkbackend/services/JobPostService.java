package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.UpdateJobPostRequest;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.JobPostSummary;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobPostService {

    /** Talent Lite: số tin đang chạy (PUBLISHED + PENDING_REVIEW) miễn phí cùng lúc (TALENT_PLAN "Giá Lite"). */
    int LITE_FREE_ACTIVE_POSTS = 3;

    /** Mã lỗi khi Lite gửi tin thứ 4 trong lúc đã đủ suất miễn phí. */
    String LITE_FREE_QUOTA_REACHED = "TALENT_LITE_FREE_QUOTA_REACHED";

    // ──── Partner admin (center/complex quản tin của mình) ────

    JobPostSummary createJobPost(CreateJobPostRequest request, Integer partnerId);

    JobPostDetail updateJobPost(Integer id, UpdateJobPostRequest request, Integer partnerId);

    void publishJobPost(Integer id, Integer partnerId);

    /**
     * Talent Lite gửi tin (từ DRAFT, REJECTED hoặc CLOSED): chạy bộ lọc rủi ro, áp hạn mức tin đang chạy, rồi vào
     * PENDING_REVIEW — hoặc PUBLISHED ngay nếu tổ chức đã xác minh và tin không bị gắn cờ.
     */
    JobPostDetail submitJobPost(Integer id, Integer partnerId);

    void closeJobPost(Integer id, Integer partnerId);

    Page<JobPostSummary> listJobPosts(Integer partnerId, Pageable pageable);

    JobPostDetail getJobPost(Integer id, Integer partnerId);

    // ──── Public (talent.moovpark.com) ────

    Page<PublicJobSummary> searchPublicJobs(
            String country, String province, String groupCode, String categorySlug,
            EmploymentType employmentType, String keyword, Integer salaryMin, String salaryCurrency,
            com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter tutoring,
            Pageable pageable);

    PublicJobDetail getPublicJobBySlug(String slug);

    /**
     * Các tin PUBLISHED khác của CÙNG trung tâm với tin {@code slug} (không gồm
     * chính nó) — khối "Việc làm cùng trung tâm" ở trang chi tiết.
     *
     * <p>WHY endpoint riêng thay vì thêm filter partnerId vào searchPublicJobs:
     * PublicJobSummary cố ý không lộ partnerId ra ngoài, nên client không có ID
     * để mà lọc. Nhận slug rồi tự tra ngược giữ được điều đó.</p>
     */
    List<PublicJobSummary> getJobsAtSameCenter(String slug, int limit);

    /** "Nhà tuyển dụng nổi bật" trên trang chủ — trung tâm đang có nhiều tin PUBLISHED nhất. */
    List<com.moovpark.moovparkbackend.dto.response.JobPostResponses.FeaturedEmployer> getFeaturedEmployers(int limit);
}
