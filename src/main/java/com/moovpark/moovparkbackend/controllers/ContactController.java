package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.EmailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    public record ContactRequest(
            @NotBlank(message = "fullName is required") String fullName,
            @NotBlank(message = "email is required") String email,
            @NotBlank(message = "country is required") String country,
            String company,
            @NotBlank(message = "inquiryType is required") String inquiryType,
            @NotBlank(message = "message is required") String message
    ) {}

    @Operation(summary = "[WEB] Submit contact inquiry form")
    @PostMapping
    public ResponseEntity<?> submitContact(@Valid @RequestBody ContactRequest request) {
        try {
            // Send Email to Admin/Sales
            String adminEmail = "contact@moovpark.com";
            String subject = "New Inquiry: " + request.inquiryType() + " from " + request.fullName();
            String html = "<h3>New Contact Inquiry Received</h3>"
                    + "<p><b>Name:</b> " + request.fullName() + "</p>"
                    + "<p><b>Email:</b> " + request.email() + "</p>"
                    + "<p><b>Country:</b> " + request.country() + "</p>"
                    + "<p><b>Company:</b> " + (request.company() != null && !request.company().trim().isEmpty() ? request.company() : "N/A") + "</p>"
                    + "<p><b>Type:</b> " + request.inquiryType() + "</p>"
                    + "<p><b>Message:</b></p>"
                    + "<p>" + request.message().replace("\n", "<br>") + "</p>";

            emailService.sendEmail(adminEmail, subject, html);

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
}
