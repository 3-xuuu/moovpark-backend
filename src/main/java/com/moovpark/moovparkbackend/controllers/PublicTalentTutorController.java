package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentSitemapResponses.SitemapEntry;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorDetail;
import com.moovpark.moovparkbackend.dto.response.TalentTutorResponses.TutorPage;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.talent.TalentPublicTutorService;
import com.moovpark.moovparkbackend.services.talent.TalentPublicTutorService.TutorSort;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Hồ sơ gia sư công khai trên talent.moovpark.com/tutors. Không đăng nhập, giới hạn theo IP. Chỉ gia sư tự bật công khai và đang mở
 * nhận việc; hồ sơ khác trả 404. Không có SĐT, email, CV, toạ độ (xem TalentTutorResponses).
 */
@RestController
@RequestMapping("/api/public/talent/tutors")
@RequiredArgsConstructor
@Validated
@Tag(name = "Public Talent Tutors", description = "Danh sách và hồ sơ gia sư công khai (opt-in)")
public class PublicTalentTutorController {

    private final TalentPublicTutorService service;
    private final LeadIntakeRateLimiter limiter;
    private final com.moovpark.moovparkbackend.services.security.ClientIpResolver ips;

    @Operation(summary = "Danh sách gia sư công khai: lọc môn, lớp, tỉnh, online, khung giờ; sắp xếp; phân trang")
    @GetMapping
    public ResponseEntity<TutorPage> search(HttpServletRequest http,
                                            @RequestParam(required = false) @Size(max = 60) String subject,
                                            @RequestParam(required = false) @Size(max = 30) String grade,
                                            @RequestParam(required = false) @Size(max = 120) String province,
                                            @RequestParam(required = false) Boolean online,
                                            @RequestParam(required = false) @Size(max = 21) List<@Size(max = 20) String> slot,
                                            @RequestParam(required = false) TutorSort sort,
                                            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
                                            @RequestParam(defaultValue = "12") @Min(1) @Max(24) int size) {
        throttle(http);
        return ResponseEntity.ok(service.search(subject, grade, province, online, slot, sort, page, size));
    }

    @Operation(summary = "Slug hồ sơ đang công khai cho sitemap.xml (tối đa 2000, chỉ slug + mốc cập nhật)")
    @GetMapping("/slugs")
    public ResponseEntity<List<SitemapEntry>> slugs(HttpServletRequest http) {
        throttle(http);
        return ResponseEntity.ok(service.sitemapEntries());
    }

    @Operation(summary = "Một hồ sơ gia sư công khai theo slug (404 nếu không công khai)")
    @GetMapping("/{slug}")
    public ResponseEntity<TutorDetail> detail(HttpServletRequest http, @PathVariable @Size(max = 80) String slug) {
        throttle(http);
        return ResponseEntity.ok(service.detail(slug));
    }

    private void throttle(HttpServletRequest http) {
        if (!limiter.tryAcquireTutorBrowse(ips.resolve(http))) {
            throw new RateLimitedException("Too many requests. Please try again later.");
        }
    }
}
