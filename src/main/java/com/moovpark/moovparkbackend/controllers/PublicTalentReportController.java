package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.talent.TalentReportService;
import com.moovpark.moovparkbackend.services.talent.TalentReportService.Reason;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Nút "Báo cáo" trên tin, hồ sơ gia sư và lớp phụ huynh. Ẩn danh: chỉ cần cổng chống bot và hạn mức theo IP. */
@RestController
@RequestMapping("/api/public/talent/reports")
@RequiredArgsConstructor
@Tag(name = "Talent reports (public)", description = "Báo cáo nội dung vi phạm")
public class PublicTalentReportController {

    private final TalentReportService reports;
    private final LeadIntakeRateLimiter limiter;
    private final BotVerificationService bots;
    private final ClientIpResolver ips;

    public record ReportRequest(
            @NotBlank @Pattern(regexp = "JOB_POST|TUTOR|CLASS") String targetType,
            @NotBlank @Size(max = 160) String ref,
            @NotNull Reason reason,
            @Size(max = 500) String note,
            @Size(max = 4000) String botToken) {}

    @Operation(summary = "Báo cáo một tin, hồ sơ gia sư hoặc lớp (ref = slug). Luôn trả 204 để không lộ ai đã báo")
    @PostMapping
    public ResponseEntity<Void> report(HttpServletRequest http, @Valid @RequestBody ReportRequest body) {
        String ip = ips.resolve(http);
        if (!limiter.tryAcquirePublicIntake(ip, "talent-report")) throw new RateLimitedException("Too many reports.");
        bots.verify(body.botToken(), "talent_report", RequestOrigin.hostname(http), ip);
        reports.report(body.targetType(), body.ref(), body.reason(), body.note(), ip);
        return ResponseEntity.noContent().build();
    }
}
