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

    /** Lite gửi tin thứ 4 trở đi khi ví đang bật: cần {@code confirmCharge:true} để trả Credits. */
    String LITE_EXTRA_POST_CONFIRM = "TALENT_LITE_EXTRA_POST_CONFIRM";

    /** Chỉ tin PUBLISHED mới đẩy được. */
    String BOOST_NOT_PUBLISHED = "TALENT_BOOST_NOT_PUBLISHED";

    /** Tin còn dưới {@link #BOOST_MIN_REMAINING_HOURS} giờ là hết hạn: đẩy lúc này là mất tiền oan. */
    String BOOST_EXPIRING = "TALENT_BOOST_EXPIRING";
    int BOOST_MIN_REMAINING_HOURS = 24;

    /** "Làm mới tin" tối đa 1 lần mỗi tin trong 24 giờ (tính từ lần làm mới / đăng gần nhất). */
    String BUMP_ALREADY_TODAY = "TALENT_BUMP_ALREADY_TODAY";

    /** Tin đang được đẩy hoặc có suất trang chủ đã xếp trên tin tự nhiên: làm mới không đổi thứ hạng nên không bán. */
    String BUMP_NOT_NEEDED = "TALENT_BUMP_NOT_NEEDED";

    /** Tin đang có suất trang chủ (đã gồm Đẩy top): không bán Đẩy top riêng. */
    String BOOST_HAS_HOME_SLOT = "TALENT_BOOST_HAS_HOME_SLOT";

    /** Lite đã có {@link #LITE_FREE_URGENT_POSTS} tin Gấp đang chạy: muốn nổi thêm thì mua Đẩy top. */
    String LITE_URGENT_LIMIT = "TALENT_LITE_URGENT_LIMIT";
    int LITE_FREE_URGENT_POSTS = 1;

    /** Hạn tin vượt {@code JobPost.MAX_LIFETIME_DAYS} ngày kể từ hôm nay. */
    String EXPIRY_TOO_FAR = "TALENT_EXPIRY_TOO_FAR";

    /** Số ngày một lần đẩy tin kéo dài. */
    int BOOST_DAYS = 7;

    // ──── Partner admin (center/complex quản tin của mình) ────

    JobPostSummary createJobPost(CreateJobPostRequest request, Integer partnerId);

    JobPostDetail updateJobPost(Integer id, UpdateJobPostRequest request, Integer partnerId);

    void publishJobPost(Integer id, Integer partnerId);

    /**
     * Talent Lite gửi tin (từ DRAFT, REJECTED hoặc CLOSED): chạy bộ lọc rủi ro, áp hạn mức tin đang chạy, rồi vào
     * PENDING_REVIEW — hoặc PUBLISHED ngay nếu tổ chức đã xác minh và tin không bị gắn cờ.
     */
    JobPostDetail submitJobPost(Integer id, Integer partnerId);

    /**
     * Như trên; {@code confirmCharge} = nhà tuyển dụng đã đồng ý trả {@code 50 Credits} cho tin thứ 4 trở đi. Không xác nhận thì
     * {@code TALENT_LITE_EXTRA_POST_CONFIRM}; ví tắt (cờ pháp lý) thì vẫn {@code TALENT_LITE_FREE_QUOTA_REACHED}.
     */
    JobPostDetail submitJobPost(Integer id, Integer partnerId, boolean confirmCharge);

    /**
     * Talent Lite đẩy tin 7 ngày (100 Credits): tin PUBLISHED được xếp lên đầu danh sách công khai tới {@code featuredUntil}; đang
     * đẩy dở thì cộng nối. Trả Credits một lần cho mỗi ngày (gọi lại cùng ngày không trừ thêm).
     */
    JobPostDetail boostJobPost(Integer id, Integer partnerId);

    /** "Làm mới tin" (trả Credits): đặt mốc xếp thứ tự = bây giờ để tin tự nhiên lên đầu. Tối đa 1 lần mỗi tin mỗi ngày. */
    JobPostDetail bumpJobPost(Integer id, Integer partnerId);

    void closeJobPost(Integer id, Integer partnerId);

    Page<JobPostSummary> listJobPosts(Integer partnerId, Pageable pageable);

    JobPostDetail getJobPost(Integer id, Integer partnerId);

    // ──── Public (talent.moovpark.com) ────

    /** Hai khối trang chủ (P1): nổi bật xoay vòng + mới nhất không trả phí. Chỉ tin còn hạn. */
    com.moovpark.moovparkbackend.dto.response.JobPostResponses.HomeJobs getHomeJobs(int featuredSlots, int latestSlots);

    Page<PublicJobSummary> searchPublicJobs(
            String country, String province, String groupCode, String categorySlug,
            EmploymentType employmentType, String keyword, Integer salaryMin, String salaryCurrency,
            com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter tutoring,
            boolean activeOnly, Pageable pageable);

    /**
     * Tin mới khớp một tìm kiếm đã lưu, cho thư cảnh báo hằng ngày. Dùng đúng bộ lọc của {@link #searchPublicJobs}, thêm điều kiện
     * đăng sau {@code since} và chưa hết hạn. Chỉ lấy {@code maxTitles} tên mới nhất, kèm tổng số tin khớp.
     */
    com.moovpark.moovparkbackend.dto.response.JobPostResponses.NewJobMatches findNewPublicJobs(
            String country, String province, String groupCode, EmploymentType employmentType, String keyword,
            com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter tutoring,
            java.time.LocalDateTime since, int maxTitles);

    PublicJobDetail getPublicJobBySlug(String slug);

    /** Chi tiết công khai theo id (URL /jobs/{slug}-{id}); cùng luật hiển thị và đếm lượt xem như theo slug. */
    PublicJobDetail getPublicJobById(Integer id);

    /** Tóm tắt công khai theo thứ tự {@code ids}; bỏ qua id không còn PUBLISHED / không còn được phép hiển thị. */
    List<PublicJobSummary> getPublicSummariesByIds(List<Integer> ids);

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
