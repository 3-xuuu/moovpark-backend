package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.JobPostRequests.TutoringJobFilter;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobSummary;
import com.moovpark.moovparkbackend.models.enums.EmploymentType;
import com.moovpark.moovparkbackend.services.JobPostService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Public (talent.moovpark.com) — browse job posts + apply. Không auth, xem
 * SecurityConfig/Endpoints.PUBLIC_GET_ENDPOINTS + PUBLIC_POST_ENDPOINTS.
 */
@RestController
@RequestMapping("/api/public/job-posts")
@RequiredArgsConstructor
@Tag(name = "Public Job Post", description = "Public job listing + apply (talent.moovpark.com)")
public class PublicJobController {

    private final JobPostService jobPostService;
    private final com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService metrics;
    private final com.moovpark.moovparkbackend.services.security.ClientIpResolver ips;

    @GetMapping
    public ResponseEntity<Page<PublicJobSummary>> search(
            @RequestParam(required = false) String country,
            @RequestParam(required = false) String province,
            /** job_categories.group_code — lọc theo khối (chip trên /jobs), xem V20260804_01. */
            @RequestParam(required = false) String groupCode,
            /** job_categories.slug — lọc chính xác 1 chức danh (trang facet SEO /jobs/category/{slug}). */
            @RequestParam(required = false) String categorySlug,
            @RequestParam(required = false) EmploymentType employmentType,
            @RequestParam(required = false) String keyword,
            /** "Từ X" — job đạt ngưỡng nếu salaryMax (hoặc salaryMin khi không có max) >= giá trị này. */
            @RequestParam(required = false) Integer salaryMin,
            /**
             * Bắt buộc đi kèm salaryMin để lọc đúng thị trường (VN preset là VNĐ,
             * SG là SGD...) — không có currency thì so số thô sẽ lẫn lộn tin ngoại
             * tệ (vd 4000 SGD lọt lưới "Từ 5.000.000"). Xem WHY ở publishedJobSpec.
             */
            @RequestParam(required = false) String salaryCurrency,
            /** Mã TutorSubject / GradeLevel. */
            @RequestParam(required = false) String subject,
            @RequestParam(required = false) String gradeLevel,
            /** Điểm người tìm việc chọn trên bản đồ — lọc trong radiusKm, xếp gần trước. */
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Integer radiusKm,
            /** true = chỉ lớp online. */
            @RequestParam(required = false) Boolean online,
            /** true = bỏ tin đã hết hạn (trang chủ). Mặc định giữ, để /jobs còn hiện tin hết hạn mờ đi. */
            @RequestParam(defaultValue = "false") boolean activeOnly,
            Pageable pageable) {
        var tutoring = new TutoringJobFilter(subject, gradeLevel, latitude, longitude, radiusKm, online);
        return ResponseEntity.ok(jobPostService.searchPublicJobs(
                country, province, groupCode, categorySlug, employmentType, keyword, salaryMin, salaryCurrency,
                tutoring, activeOnly, pageable));
    }

    /** type là chuỗi để client cũ gửi loại lạ không làm hỏng cả batch: sự kiện không hiểu thì bị bỏ. */
    public record MetricEvent(String slug, String type) {}

    public record MetricsRequest(java.util.List<MetricEvent> events) {}

    /** Beacon ẩn danh đếm lượt hiển thị / bấm (P1-6). Luôn 204: không lộ tin có tồn tại hay không, không bắt client thử lại. */
    @PostMapping("/metrics")
    public ResponseEntity<Void> metrics(jakarta.servlet.http.HttpServletRequest http, @RequestBody MetricsRequest body) {
        var events = body == null || body.events() == null ? java.util.List.<com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService.Event>of()
                : body.events().stream().filter(java.util.Objects::nonNull).map(com.moovpark.moovparkbackend.services.talent.TalentJobMetricsService.Event::parse)
                        .filter(java.util.Objects::nonNull).toList();
        if (!events.isEmpty() && metrics.allow(ips.resolve(http), events.size())) metrics.record(events);
        return ResponseEntity.noContent().build();
    }

    /** Trang chủ talent.moovpark.com: hai khối nổi bật (xoay 10 phút) và mới nhất. */
    @GetMapping("/home-jobs")
    public ResponseEntity<com.moovpark.moovparkbackend.dto.response.JobPostResponses.HomeJobs> home(
            @RequestParam(defaultValue = "8") int featured, @RequestParam(defaultValue = "8") int latest) {
        return ResponseEntity.ok(jobPostService.getHomeJobs(Math.max(0, Math.min(featured, 24)), Math.max(0, Math.min(latest, 24))));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<PublicJobDetail> getBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(jobPostService.getPublicJobBySlug(slug));
    }

    @GetMapping("/{slug}/same-center")
    public ResponseEntity<java.util.List<PublicJobSummary>> sameCenter(
            @PathVariable String slug,
            @RequestParam(defaultValue = "4") int limit) {
        return ResponseEntity.ok(jobPostService.getJobsAtSameCenter(slug, Math.min(limit, 12)));
    }

    /** "Nhà tuyển dụng nổi bật" — trang chủ talent.moovpark.com. */
    @GetMapping("/featured-employers")
    public ResponseEntity<java.util.List<com.moovpark.moovparkbackend.dto.response.JobPostResponses.FeaturedEmployer>> featuredEmployers(
            @RequestParam(defaultValue = "8") int limit) {
        return ResponseEntity.ok(jobPostService.getFeaturedEmployers(Math.min(limit, 20)));
    }

    // Nộp hồ sơ đã chuyển sang POST /api/talent/jobs/{slug}/apply (TalentSelfController):
    // chỉ chain /api/talent/** mới validate được JWT ứng viên (talentUserDetailsService),
    // nên để ở đây thì không thể biết ai đang nộp.
}
