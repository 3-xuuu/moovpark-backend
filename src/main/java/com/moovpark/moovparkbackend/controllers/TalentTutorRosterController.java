package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TalentRosterResponses.MyRosterItem;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.TalentProfile;
import com.moovpark.moovparkbackend.repositories.TalentProfileRepository;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.talent.TalentRosterConsentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Mục "Trung tâm đại diện" trong /me của gia sư đăng nhập (TALENT, OTP). Xem lời mời và danh sách đang đăng hộ, đồng ý / từ chối
 * / rút bất cứ lúc nào (rút có hiệu lực ngay). Token nhà tuyển dụng không dùng được ở đây.
 */
@RestController
@RequestMapping("/api/talent/me/roster")
@RequiredArgsConstructor
@Tag(name = "Talent Tutor Roster", description = "Trung tâm đăng hộ hồ sơ gia sư: xem, đồng ý, từ chối, rút")
public class TalentTutorRosterController {

    private final TalentRosterConsentService consent;
    private final TalentProfileRepository profiles;
    private final ClientIpResolver ips;

    @Operation(summary = "Lời mời và các trung tâm đang đăng hộ của gia sư")
    @GetMapping
    public ResponseEntity<List<MyRosterItem>> mine(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(consent.mine(profile(principal).getId()));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<Void> accept(HttpServletRequest http, @PathVariable Integer id, @AuthenticationPrincipal UserDetails principal) {
        consent.acceptMine(profile(principal).getId(), id, ips.resolve(http));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(@PathVariable Integer id, @AuthenticationPrincipal UserDetails principal) {
        consent.declineMine(profile(principal).getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Rút khỏi danh sách của trung tâm: hồ sơ ẩn ngay")
    @PostMapping("/{id}/withdraw")
    public ResponseEntity<Void> withdraw(@PathVariable Integer id, @AuthenticationPrincipal UserDetails principal) {
        consent.withdrawMine(profile(principal).getId(), id);
        return ResponseEntity.noContent().build();
    }

    private TalentProfile profile(UserDetails principal) {
        if (principal == null) throw new ResourceNotFoundException("Could not identify the signed-in candidate.");
        return profiles.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate profile not found."));
    }
}
