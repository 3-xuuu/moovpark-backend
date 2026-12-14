package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.JobPostResponses.PublicJobDetail;
import com.moovpark.moovparkbackend.repositories.TalentSeoLandingRepository;
import com.moovpark.moovparkbackend.services.JobPostService;
import com.moovpark.moovparkbackend.services.talent.TalentCatalogService;
import com.moovpark.moovparkbackend.services.talent.TalentJobSearchService;
import com.moovpark.moovparkbackend.services.talent.TalentJobSearchService.Query;
import com.moovpark.moovparkbackend.services.talent.TalentJobSearchService.Result;
import com.moovpark.moovparkbackend.services.talent.TalentSitemapService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Tìm việc kiểu JobsGo cho talent.moovpark.com: search + facet, chi tiết theo id, catalog bộ lọc, feed sitemap.
 * API cũ {@code /api/public/job-posts} giữ nguyên cho tới khi web chuyển hết.
 */
@RestController
@RequestMapping("/api/public/talent")
@RequiredArgsConstructor
@Tag(name = "Public Talent Jobs", description = "Job search with facets, catalog and sitemap feed (talent.moovpark.com)")
public class PublicTalentJobController {

    private final TalentJobSearchService searchService;
    private final TalentCatalogService catalogService;
    private final JobPostService jobPostService;
    private final TalentSitemapService sitemapService;
    private final TalentSeoLandingRepository seoLandingRepository;

    @GetMapping("/jobs/search")
    public Result search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) List<String> province,
            @RequestParam(required = false) List<String> ward,
            @RequestParam(required = false) List<String> field,
            @RequestParam(required = false) List<String> type,
            @RequestParam(required = false) List<String> level,
            @RequestParam(required = false) List<String> exp,
            @RequestParam(required = false) List<String> edu,
            @RequestParam(required = false) List<String> cert,
            @RequestParam(required = false) List<String> mode,
            @RequestParam(required = false) List<String> salary,
            @RequestParam(defaultValue = "moi-nhat") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean facets,
            @RequestParam(required = false) Integer center) {
        return searchService.search(new Query(q, country, province, ward, field, type, level, exp, edu, cert, mode, salary,
                sort, page, size, facets, center));
    }

    @GetMapping("/jobs/slugs")
    public List<JobSitemapEntry> jobSlugs() {
        return sitemapService.jobEntries();
    }

    @GetMapping("/jobs/{id}")
    public PublicJobDetail job(@PathVariable Integer id) {
        return jobPostService.getPublicJobById(id);
    }

    /**
     * Nội dung SEO admin ghi đè cho một landing (path dạng "/viec-lam-tai-ha-noi"). 204 khi không có dòng ghi đè
     * (web dùng template mặc định). Trả đủ map ngôn ngữ để web chọn theo locale và tự lùi về en/vi.
     */
    @GetMapping("/seo-landing")
    public ResponseEntity<Map<String, Object>> seoLanding(@RequestParam String path) {
        return seoLandingRepository.findById(path)
                .map(l -> {
                    Map<String, Object> out = new java.util.LinkedHashMap<>();
                    out.put("titleI18n", l.getTitleI18n());
                    out.put("h1I18n", l.getH1I18n());
                    out.put("metaI18n", l.getMetaI18n());
                    out.put("introI18n", l.getIntroI18n());
                    out.put("noindex", l.isNoindex());
                    return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic()).body(out);
                })
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Các landing admin đặt noindex: web bỏ chúng khỏi sitemap. */
    @GetMapping("/seo-landing/noindex")
    public List<String> noindexLandings() {
        return seoLandingRepository.findAll().stream()
                .filter(com.moovpark.moovparkbackend.models.TalentSeoLanding::isNoindex)
                .map(com.moovpark.moovparkbackend.models.TalentSeoLanding::getPath).toList();
    }

    @GetMapping("/catalog")
    public ResponseEntity<TalentCatalogService.Catalog> catalog(
            @RequestParam(defaultValue = "en") String lang,
            @RequestParam(required = false) String province) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
                .body(catalogService.catalog(lang, province));
    }

    /** id + slug + mốc cập nhật của tin đang tuyển, cho sitemap /viec-lam/{slug}-{id}. */
    public record JobSitemapEntry(Integer id, String slug, java.time.LocalDateTime lastModified) {}
}
