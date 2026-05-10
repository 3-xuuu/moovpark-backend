package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.PortalLoginRequest;
import com.moovpark.moovparkbackend.dto.response.portal.InvestorProfileResponse;
import com.moovpark.moovparkbackend.dto.response.portal.PortalLoginResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/portal/auth")
@RequiredArgsConstructor
@Slf4j
public class PortalAuthController {

    private final AuthenticationManager authenticationManager;
    private final InvestmentRepository investmentRepository;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody PortalLoginRequest request) {
        try {
            // This will use our updated UserDetailsService to check InvestmentRepository
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password())
            );

            // Fetch the investor to build the response
            Investment investor = investmentRepository.findByEmail(request.email())
                    .orElseThrow(() -> new RuntimeException("Investor not found after auth"));

            // Build custom claims for the portal token
            Map<String, Object> claims = Map.of(
                    "role", "INVESTOR",
                    "userType", "INVESTOR",
                    "profileId", investor.getId(),
                    "email", investor.getEmail()
            );

            // Generate token using the overloaded method we added
            String accessToken = jwtService.generateTokenForSubject(investor.getEmail(), claims);
            String refreshToken = jwtService.generateTokenForSubject(investor.getEmail(), Map.of("type", "refresh"));

            InvestorProfileResponse profileResponse = new InvestorProfileResponse(
                    investor.getId(),
                    investor.getEmail(),
                    investor.getFullName(),
                    investor.getPhone(),
                    investor.getStatus(),
                    investor.getCurrentStage(),
                    null, // avatarUrl
                    investor.getAvailableCapital()
            );

            PortalLoginResponse response = new PortalLoginResponse(
                    true,
                    "Login successful",
                    accessToken,
                    refreshToken,
                    profileResponse
            );

            log.info("Portal login successful for investor: {}", investor.getEmail());
            return ResponseEntity.ok(response);

        } catch (BadCredentialsException ex) {
            log.warn("Failed portal login attempt for email: {}", request.email());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "message", "Invalid email or password"
            ));
        } catch (Exception ex) {
            log.error("Error during portal login", ex);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "success", false,
                    "message", "An error occurred during login"
            ));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout() {
        // Stateless JWT logout - frontend will clear the token
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Logged out successfully"
        ));
    }
}
