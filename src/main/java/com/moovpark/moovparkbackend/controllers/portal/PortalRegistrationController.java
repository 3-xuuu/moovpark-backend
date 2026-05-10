package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.PartnerRegistrationRequest;
import com.moovpark.moovparkbackend.dto.response.portal.PartnerRegistrationResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import com.moovpark.moovparkbackend.services.EmailService;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/portal")
@RequiredArgsConstructor
@Slf4j
public class PortalRegistrationController {

    private final InvestmentRepository investmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @PostMapping("/registration")
    public ResponseEntity<PartnerRegistrationResponse> register(@Valid @RequestBody PartnerRegistrationRequest request) {
        try {
            if (investmentRepository.existsByEmail(request.email())) {
                return ResponseEntity.badRequest().body(new PartnerRegistrationResponse(
                        false,
                        "Email is already registered.",
                        null
                ));
            }

            // Create a default password for the new investor (or generate a random one and send via email)
            String rawPassword = "MoovPark" + System.currentTimeMillis() % 10000;
            String encodedPassword = passwordEncoder.encode(rawPassword);

            Investment investment = Investment.builder()
                    .fullName(request.fullName())
                    .email(request.email())
                    .phone(request.phone())
                    .availableCapital(request.capitalRange())
                    .specialRequirements(request.message())
                    .password(encodedPassword)
                    .hasPassword("true")
                    .proposedLocation("TBD")
                    .status("DRAFT")
                    .currentStage(1)
                    .createdAt(LocalDateTime.now())
                    .build();

            investment = investmentRepository.save(investment);

            log.info("New partner registration submitted: {} ({})", request.fullName(), request.email());
            emailService.sendNewAccountEmail(request.email(), request.email(), rawPassword, "INVESTOR");

            return ResponseEntity.ok(new PartnerRegistrationResponse(
                    true,
                    "Registration successful. Please check your email for login credentials.",
                    investment.getId()
            ));

        } catch (Exception ex) {
            log.error("Error during registration", ex);
            return ResponseEntity.internalServerError().body(new PartnerRegistrationResponse(
                    false,
                    "An error occurred during registration. Please try again later.",
                    null
            ));
        }
    }
}
