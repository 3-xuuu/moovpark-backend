package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.talent.TalentCenterService;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.security.*;
import com.moovpark.moovparkbackend.dto.request.TalentParentRequests.Submit;
import com.moovpark.moovparkbackend.dto.request.JobPostRequests.CreateJobPostRequest;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequiredArgsConstructor @Validated
public class TalentCenterController {
    private final TalentCenterService service;
    private final PartnerService partners;
    private final LeadIntakeRateLimiter limiter;
    private final BotVerificationService bots;
    private final ClientIpResolver ips;

    @GetMapping("/api/public/talent/centers")
    public Object centers(@RequestParam(defaultValue="") @Size(max=120) String q,
            @RequestParam(defaultValue="0") @Min(0) @Max(10000) int page) { return service.centers(q,page); }
    @GetMapping("/api/public/talent/centers/{slug}")
    public Object center(@PathVariable String slug) { return service.center(slug); }
    @PostMapping("/api/public/talent/centers/{slug}/requests")
    public Map<String,Boolean> submit(HttpServletRequest http, @PathVariable String slug, @Valid @RequestBody Submit body) {
        if (body.website() != null && !body.website().isBlank()) return Map.of("success",true);
        service.center(slug);
        if (!limiter.tryAcquireForm(ips.resolve(http), "talent-parent:" + slug)) throw new RateLimitedException("Too many submissions.");
        bots.verify(body.botToken(), "talent_parent_request", RequestOrigin.hostname(http), ips.resolve(http));
        if (!limiter.tryAcquireTenantTotal("talent-parent:" + slug)) throw new RateLimitedException("Too many submissions.");
        service.submit(slug,body); return Map.of("success",true);
    }
    private Integer partner(User user) { return partners.findByUserId(user.getId()).id(); }
    @GetMapping("/api/partner/job-posts/parent-requests")
    public Object list(@AuthenticationPrincipal User user, @RequestParam(defaultValue="0") @Min(0) int page) {
        return service.list(partner(user),page);
    }
    @PostMapping("/api/partner/job-posts/parent-requests/{id}/accept")
    public Object accept(@AuthenticationPrincipal User user, @PathVariable Integer id, @Valid @RequestBody CreateJobPostRequest body) {
        return service.accept(id,partner(user),body);
    }
    @PostMapping("/api/partner/job-posts/parent-requests/{id}/reject")
    public Map<String,Boolean> reject(@AuthenticationPrincipal User user, @PathVariable Integer id) {
        service.reject(id,partner(user)); return Map.of("success",true);
    }
}
