package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.crm.CrmInquiryService;
import com.moovpark.moovparkbackend.services.crm.CrmCountries;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import com.moovpark.moovparkbackend.services.security.PublicIntakeDeduplicationService;
import com.moovpark.moovparkbackend.utils.PhoneCanonicalizer;
import com.moovpark.moovparkbackend.utils.EmailLayout;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/contact")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Contact", description = "Submit contact forms and inquiries")
public class ContactController {

    private static final String ENDPOINT = "contact";
    private static final String BOT_ACTION = "main_contact";
    private static final Duration DUPLICATE_COOLDOWN = Duration.ofHours(24);

    private static final String DEFAULT_INBOX = "contact@moovpark.com";
    /**
     * Hộp thư theo thẻ nhu cầu khách chọn ở /contact. Người nhận chỉ lấy từ bảng cố định này, không bao giờ
     * lấy từ dữ liệu khách gửi, để form không bị dùng làm nơi gửi thư tới địa chỉ tuỳ ý.
     */
    private static final Map<String, String> INBOX_BY_TRACK = Map.of(
            "investors", "long@moovpark.com",
            "licensing", "partner@moovpark.com");

    private final EmailService emailService;
    private final CrmInquiryService crmInquiryService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;
    private final PublicIntakeDeduplicationService deduplication;
    private final Validator validator;

    public record ContactRequest(
            @NotBlank(message = "fullName is required") @Size(max = 255) String fullName,
            @NotBlank(message = "email is required") @Email @Size(max = 254) String email,
            @Size(max = 40) String phone,
            @NotBlank(message = "country is required") @Size(max = 120) String country,
            @Size(max = 255) String company,
            @NotBlank(message = "inquiryType is required") @Size(max = 255) String inquiryType,
            @NotBlank(message = "message is required") @Size(max = 5000) String message,
            /** Ô tuỳ chọn "tôi muốn nhận tin và ưu đãi" (không tick sẵn). Tick chỉ kích hoạt email xác nhận, chưa phải đồng ý. */
            Boolean newsletterOptIn,
            @Size(max = 2048) String botToken,
            String website,
            /** Thẻ nhu cầu: investors, licensing, saas, partners. Thiếu hoặc lạ thì thư về contact@. */
            @Size(max = 40) String track
    ) {
        ContactRequest normalized() {
            return new ContactRequest(trim(fullName), trim(email).toLowerCase(Locale.ROOT), trimToNull(phone),
                    trim(country), trimToNull(company), trim(inquiryType), trim(message), newsletterOptIn,
                    botToken, website, trim(track));
        }

        private static String trim(String value) {
            return value == null ? "" : value.trim();
        }

        private static String trimToNull(String value) {
            String trimmed = trim(value);
            return trimmed.isEmpty() ? null : trimmed;
        }
    }

    @Operation(summary = "[WEB] Submit contact inquiry form")
    @PostMapping
    public ResponseEntity<?> submitContact(@RequestBody ContactRequest request, HttpServletRequest http) {
        if (request.website() != null && !request.website().isBlank()) {
            log.info("Contact intake honeypot tripped");
            return success();
        }

        // Ngoài try/catch: lỗi 429 phải tới được GlobalExceptionHandler, không bị đổi thành 500 bởi catch bên dưới.
        if (!rateLimiter.tryAcquireContactForm(ipResolver.resolve(http))) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }

        botVerification.verify(request.botToken(), BOT_ACTION, RequestOrigin.hostname(http), ipResolver.resolve(http));
        var violations = validator.validate(request);
        if (!violations.isEmpty()) throw new ConstraintViolationException(violations);

        ContactRequest normalized = request.normalized();
        String countryCode = CrmCountries.normalize(normalized.country());
        String canonicalPhone = PhoneCanonicalizer.toE164(normalized.phone(), countryCode).orElse("");
        var claim = deduplication.claim(ENDPOINT, DUPLICATE_COOLDOWN,
                normalized.fullName(), normalized.email(), canonicalPhone, countryCode,
                normalized.company(), normalized.inquiryType(), normalized.message(),
                String.valueOf(Boolean.TRUE.equals(normalized.newsletterOptIn())));
        if (!claim.accepted()) return success();

        try {
            // Send Email to Admin/Sales
            String adminEmail = INBOX_BY_TRACK.getOrDefault(normalized.track(), DEFAULT_INBOX);
            String subject = "New inquiry: " + normalized.inquiryType() + " from " + normalized.fullName();
            String html = EmailLayout.wrap("New contact inquiry",
                    EmailLayout.p("A new inquiry was submitted through the website contact form.")
                            + EmailLayout.table(
                                    "Name", EmailLayout.esc(normalized.fullName()),
                                    "Email", EmailLayout.esc(normalized.email()),
                                    "Phone", normalized.phone() == null ? "—" : EmailLayout.esc(normalized.phone()),
                                    "Country", EmailLayout.esc(normalized.country()),
                                    "Company", normalized.company() != null
                                            ? EmailLayout.esc(normalized.company()) : "—",
                                    "Inquiry type", EmailLayout.esc(normalized.inquiryType()))
                            + EmailLayout.h2("Message")
                            + EmailLayout.callout(EmailLayout.esc(normalized.message()).replace("\n", "<br>")));

            emailService.sendEmail(adminEmail, subject, html);
            saveToCrm(normalized);

            return success();
        } catch (Exception ex) {
            deduplication.release(claim);
            log.error("Failed to submit contact form: {}", ex.getClass().getSimpleName());
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "An error occurred while submitting your message. Please try again later."
            ));
        }
    }



    private static ResponseEntity<Map<String, Object>> success() {
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Thank you! Your message has been sent successfully."
        ));
    }

    /**
     * Lưu khách vào CRM. Lỗi ở đây KHÔNG được làm hỏng form: khách đã được báo qua email vào hộp thư phụ trách,
     * CRM chỉ là bản sao để sales theo dõi. Không ghi email vào log.
     */
    private void saveToCrm(ContactRequest request) {
        try {
            crmInquiryService.recordWebInquiry(request.fullName(), request.email(), request.country(),
                    request.company(), request.inquiryType(), request.message(), request.phone(),
                    Boolean.TRUE.equals(request.newsletterOptIn()));
        } catch (Exception ex) {
            log.warn("Contact form saved to inbox but not to CRM: {}", ex.getClass().getSimpleName());
        }
    }
}
