package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.CustomDomainResponses.ConnectDomainRequest;
import com.moovpark.moovparkbackend.dto.response.CustomDomainResponses.CustomDomainInfo;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CustomDomainService;
import com.moovpark.moovparkbackend.services.PartnerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * CustomDomainController — admin quan ly domain rieng cua tenant.
 *
 * <p>Base path {@code /api/partner/custom-domain} → nam trong nhom authenticated
 * (Endpoints.AUTHENTICATED_ROUTES "/api/partner/**"). partnerId resolve tu JWT,
 * KHONG nhan tu client → chong IDOR (user khac khong sua domain cua tenant nay).</p>
 *
 * <p>WHY POST cho verify/disconnect (khong GET/DELETE thuan):</p>
 * verify kich hoat side-effect (goi Vercel, ghi Edge Config) → khong idempotent-safe
 * kieu GET. disconnect dung DELETE dung semantic REST hon — go tai nguyen domain.
 */
@RestController
@RequestMapping("/api/partner/custom-domain")
@RequiredArgsConstructor
@Tag(name = "Custom Domain", description = "Tenant custom domain connection (Vercel-backed)")
public class CustomDomainController {

    private final CustomDomainService customDomainService;
    private final PartnerService partnerService;

    @Operation(summary = "Get current tenant's custom domain status + DNS instructions")
    @GetMapping
    public ResponseEntity<CustomDomainInfo> getInfo(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(customDomainService.getInfo(partnerId(user)));
    }

    @Operation(summary = "Connect (or change) a custom domain — returns DNS records to set")
    @PostMapping
    public ResponseEntity<CustomDomainInfo> connect(
            @AuthenticationPrincipal User user,
            @RequestBody ConnectDomainRequest body) {
        return ResponseEntity.ok(customDomainService.connect(partnerId(user), body.domain()));
    }

    @Operation(summary = "Verify ownership (TXT) then provision SSL + activate routing. Idempotent.")
    @PostMapping("/verify")
    public ResponseEntity<CustomDomainInfo> verify(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(customDomainService.verifyAndActivate(partnerId(user)));
    }

    @Operation(summary = "Disconnect the custom domain and revert to subdomain only")
    @DeleteMapping
    public ResponseEntity<CustomDomainInfo> disconnect(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(customDomainService.disconnect(partnerId(user)));
    }

    /** Resolve partnerId tu user JWT — single source, tranh lap o moi handler. */
    private Integer partnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
