package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.EmployerInquiry;
import com.moovpark.moovparkbackend.models.enums.EmployerInquiryStatus;
import com.moovpark.moovparkbackend.repositories.EmployerInquiryRepository;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lead "trung tâm muốn đăng tin tuyển dụng" — talent.moovpark.com/employer.
 * Chưa có admin UI riêng — SYSTEM_ADMIN xem qua GET list (xem Endpoints.SYSTEM_ADMIN_ROUTES),
 * xây dashboard là việc sau (chỉ 1 endpoint đơn giản, chưa cần service layer riêng).
 */
@RestController
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Employer Inquiries", description = "Lead trung tâm muốn đăng tin tuyển dụng (talent.moovpark.com)")
public class EmployerInquiryController {

    private static final String ENDPOINT = "talent_employer";
    private static final String BOT_ACTION = "talent_employer";
    private static final Duration DUPLICATE_COOLDOWN = Duration.ofHours(24);

    private final EmployerInquiryRepository repository;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final PublicIntakeDeduplicationService deduplication;
    private final Validator validator;

    @Operation(summary = "[PUBLIC] Gửi form 'muốn đăng tin tuyển dụng'")
    @PostMapping("/api/public/talent/employer-inquiries")
    public ResponseEntity<Map<String, Boolean>> submit(@RequestBody CreateRequest request, HttpServletRequest http) {
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquirePublicIntake(clientIp, ENDPOINT)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), clientIp);
        var violations = validator.validate(request);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);

        CreateRequest normalized = request.normalized();
        String canonicalPhone = normalized.phone() == null
                ? "" : normalized.phone().replaceAll("[^0-9]", "");
        var claim = deduplication.claim(ENDPOINT, DUPLICATE_COOLDOWN,
                normalized.email(), canonicalPhone, normalized.name(), normalized.centerName());
        if (!claim.accepted()) return created();

        try {
            repository.save(EmployerInquiry.builder()
                    .name(normalized.name())
                    .email(normalized.email())
                    .centerName(normalized.centerName())
                    .phone(normalized.phone())
                    .build());
            log.info("Employer inquiry submitted");
            return created();
        } catch (RuntimeException saveFailure) {
            deduplication.release(claim);
            throw saveFailure;
        }
    }

    @Operation(summary = "[ADMIN] Danh sách lead trung tâm muốn đăng tin")
    @GetMapping("/api/admin/talent/employer-inquiries")
    public ResponseEntity<List<InquiryView>> list() {
        return ResponseEntity.ok(repository.findAllByOrderByCreatedAtDesc().stream().map(InquiryView::of).toList());
    }

    /** Một lead cho màn admin (DTO, không trả entity ra API). */
    public record InquiryView(Integer id, String name, String email, String centerName, String phone,
                              EmployerInquiryStatus status, java.time.LocalDateTime createdAt) {
        static InquiryView of(EmployerInquiry e) {
            return new InquiryView(e.getId(), e.getName(), e.getEmail(), e.getCenterName(), e.getPhone(), e.getStatus(),
                    e.getCreatedAt());
        }
    }

    @Operation(summary = "[ADMIN] Đổi trạng thái lead")
    @PatchMapping("/api/admin/talent/employer-inquiries/{id}/status")
    public ResponseEntity<Void> updateStatus(@PathVariable Integer id, @RequestBody Map<String, String> body) {
        EmployerInquiry inquiry = repository.findById(id)
                .orElseThrow(() -> new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException(
                        "Employer inquiry not found."));
        inquiry.setStatus(EmployerInquiryStatus.valueOf(body.get("status")));
        repository.save(inquiry);
        return ResponseEntity.ok().build();
    }

    public record CreateRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 200) String centerName,
            @Size(max = 40) String phone,
            @Size(max = 2048) String botToken) {

        CreateRequest normalized() {
            return new CreateRequest(name.trim(), email.trim().toLowerCase(Locale.ROOT), centerName.trim(),
                    phone == null || phone.isBlank() ? null : phone.trim(), botToken);
        }
    }

    private static ResponseEntity<Map<String, Boolean>> created() {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("success", true));
    }


}
