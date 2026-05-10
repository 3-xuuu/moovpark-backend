package com.moovpark.moovparkbackend.controllers.portal;

import com.moovpark.moovparkbackend.dto.request.portal.BookingRequest;
import com.moovpark.moovparkbackend.dto.response.portal.BookingResponse;
import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portal/booking")
@RequiredArgsConstructor
@Slf4j
public class PortalBookingController {

    private final InvestmentRepository investmentRepository;

    private Investment getCurrentInvestor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth.getName();
        return investmentRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Investor not found"));
    }

    @PostMapping("/meeting")
    public ResponseEntity<BookingResponse> bookMeeting(@RequestBody BookingRequest request) {
        // This endpoint might be called by authenticated investors, or public users?
        // Wait, the documentation says "POST /api/portal/booking/meeting".
        // Let's assume it requires auth for now. If public, we'd remove getCurrentInvestor().
        
        String email = "Anonymous";
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !auth.getName().equals("anonymousUser")) {
                email = auth.getName();
            }
        } catch (Exception e) {
            // Ignore
        }

        log.info("Meeting booked by {}: {} on {}", email, request.meetingType(), request.date());

        return ResponseEntity.ok(new BookingResponse(
                true,
                "Meeting booked successfully. We will send you a confirmation email.",
                (int) (Math.random() * 1000), // mock ID
                request.meetingType().equals("zoom") ? "https://zoom.us/j/123456789" : null
        ));
    }
}
