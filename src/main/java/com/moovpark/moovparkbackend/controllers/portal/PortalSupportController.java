package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.PortalSupportRequest;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.PortalSupportRequestRepository;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/portal/support")
@RequiredArgsConstructor
public class PortalSupportController {
    private final PortalSupportRequestRepository repository;
    private final InvestmentRepository investmentRepository;

    private Investment currentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? null : investmentRepository.findByEmail(auth.getName()).orElse(null);
    }

    @PostMapping("/requests")
    public ResponseEntity<PortalSupportRequest> create(@RequestBody CreateSupportRequest request) {
        Investment investor = currentInvestor();
        PortalSupportRequest row = PortalSupportRequest.builder()
                .investmentId(investor != null ? investor.getId() : null)
                .email(investor != null ? investor.getEmail() : null)
                .fullName(investor != null ? investor.getFullName() : null)
                .subject(request.subject().trim())
                .category(request.category())
                .message(request.message().trim())
                .status("OPEN")
                .createdAt(LocalDateTime.now())
                .build();
        return ResponseEntity.ok(repository.save(row));
    }

    @GetMapping("/requests")
    public List<PortalSupportRequest> mine() {
        Investment investor = currentInvestor();
        return investor == null || investor.getEmail() == null
                ? List.of()
                : repository.findByEmailOrderByCreatedAtDesc(investor.getEmail());
    }

    public record CreateSupportRequest(
            @NotBlank String subject,
            String category,
            @NotBlank String message) {}
}
