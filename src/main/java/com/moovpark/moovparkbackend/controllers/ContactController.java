package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.crm.CrmInquiryService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/contact")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Contact", description = "Submit contact forms and inquiries")
public class ContactController {

    private final EmailService emailService;
    private final CrmInquiryService crmInquiryService;
    private final LeadIntakeRateLimiter rateLimiter;

    public record ContactRequest(
            @NotBlank(message = "fullName is required") String fullName,
            @NotBlank(message = "email is required") String email,
            @NotBlank(message = "country is required") String country,
            String company,
            @NotBlank(message = "inquiryType is required") String inquiryType,
            @NotBlank(message = "message is required") String message,
            /** Ô tuỳ chọn "tôi muốn nhận tin và ưu đãi" (không tick sẵn). Tick chỉ kích hoạt email xác nhận, chưa phải đồng ý. */
            Boolean newsletterOptIn
    ) {}

    @Operation(summary = "[WEB] Submit contact inquiry form")
    @PostMapping
    public ResponseEntity<?> submitContact(@Valid @RequestBody ContactRequest request, HttpServletRequest http) {
        // Ngoài try/catch: lỗi 429 phải tới được GlobalExceptionHandler, không bị đổi thành 500 bởi catch bên dưới.
        if (!rateLimiter.tryAcquireContactForm(clientIp(http))) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        try {
            // Send Email to Admin/Sales
            String adminEmail = "contact@moovpark.com";
            String subject = "New inquiry: " + request.inquiryType() + " from " + request.fullName();
            String html = EmailLayout.wrap("New contact inquiry",
                    EmailLayout.p("A new inquiry was submitted through the website contact form.")
                            + EmailLayout.table(
                                    "Name", EmailLayout.esc(request.fullName()),
                                    "Email", EmailLayout.esc(request.email()),
                                    "Country", EmailLayout.esc(request.country()),
                                    "Company", request.company() != null && !request.company().trim().isEmpty()
                                            ? EmailLayout.esc(request.company()) : "—",
                                    "Inquiry type", EmailLayout.esc(request.inquiryType()))
                            + EmailLayout.h2("Message")
                            + EmailLayout.callout(EmailLayout.esc(request.message()).replace("\n", "<br>")));

            emailService.sendEmail(adminEmail, subject, html);
            saveToCrm(request);

            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Thank you! Your message has been sent successfully."
            ));
        } catch (Exception ex) {
            log.error("Failed to submit contact form: {}", ex.getMessage());
            return ResponseEntity.status(500).body(Map.of(
                    "success", false,
                    "message", "An error occurred while submitting your message. Please try again later."
            ));
        }
    }

    /** Sau reverse proxy, {@code getRemoteAddr()} là IP của proxy: lấy hop đầu của XFF (cùng cách với form lead). */
    private static String clientIp(HttpServletRequest http) {
        String xff = http.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return http.getRemoteAddr();
    }

    /**
     * Lưu khách vào CRM. Lỗi ở đây KHÔNG được làm hỏng form: khách đã được báo qua email vào contact@,
     * CRM chỉ là bản sao để sales theo dõi. Không ghi email vào log.
     */
    private void saveToCrm(ContactRequest request) {
        try {
            crmInquiryService.recordWebInquiry(request.fullName(), request.email(), request.country(),
                    request.company(), request.inquiryType(), request.message(), Boolean.TRUE.equals(request.newsletterOptIn()));
        } catch (Exception ex) {
            log.warn("Contact form saved to inbox but not to CRM: {}", ex.getClass().getSimpleName());
        }
    }
}
