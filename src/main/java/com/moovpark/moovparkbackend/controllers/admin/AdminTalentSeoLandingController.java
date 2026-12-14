package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentSeoLanding;
import com.moovpark.moovparkbackend.repositories.TalentSeoLandingRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Admin ghi đè nội dung landing SEO (/viec-lam-...): title, H1, meta, đoạn intro theo ngôn ngữ. Landing không có dòng ở đây
 * dùng template mặc định phía web. Đường dẫn là khóa, ví dụ {@code /viec-lam-giao-vien-tieng-anh}.
 */
@RestController
@RequestMapping("/api/admin/talent/seo-landings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "Admin · Talent SEO landings", description = "Override SEO copy of job landing pages (SYSTEM_ADMIN only)")
public class AdminTalentSeoLandingController {

    private final TalentSeoLandingRepository repository;

    public record LandingView(String path, Map<String, String> titleI18n, Map<String, String> h1I18n,
                              Map<String, String> metaI18n, Map<String, String> introI18n, boolean noindex,
                              LocalDateTime updatedAt) {
        static LandingView of(TalentSeoLanding l) {
            return new LandingView(l.getPath(), l.getTitleI18n(), l.getH1I18n(), l.getMetaI18n(), l.getIntroI18n(),
                    l.isNoindex(), l.getUpdatedAt());
        }
    }

    public record UpsertLandingRequest(Map<String, String> titleI18n, Map<String, String> h1I18n, Map<String, String> metaI18n,
                                       Map<String, String> introI18n, Boolean noindex) {}

    @GetMapping
    public List<LandingView> list() {
        return repository.findAll().stream().map(LandingView::of).toList();
    }

    /** Path nằm trong query để khỏi phải mã hoá dấu "/" trong path variable. */
    @GetMapping("/item")
    public LandingView get(@RequestParam @NotBlank String path) {
        return LandingView.of(repository.findById(path).orElseThrow(() -> new ResourceNotFoundException("Landing override not found.")));
    }

    @PutMapping("/item")
    @Transactional
    public LandingView upsert(@RequestParam @Valid @NotBlank @Pattern(regexp = "/viec-lam[a-z0-9/-]{0,180}") String path,
                              @RequestBody UpsertLandingRequest r) {
        var l = repository.findById(path).orElseGet(() -> TalentSeoLanding.builder().path(path).build());
        if (r.titleI18n() != null) l.setTitleI18n(r.titleI18n());
        if (r.h1I18n() != null) l.setH1I18n(r.h1I18n());
        if (r.metaI18n() != null) l.setMetaI18n(r.metaI18n());
        if (r.introI18n() != null) l.setIntroI18n(r.introI18n());
        if (r.noindex() != null) l.setNoindex(r.noindex());
        l.setUpdatedAt(LocalDateTime.now());
        return LandingView.of(repository.save(l));
    }

    @DeleteMapping("/item")
    @Transactional
    public void delete(@RequestParam @NotBlank String path) {
        repository.deleteById(path);
    }
}
