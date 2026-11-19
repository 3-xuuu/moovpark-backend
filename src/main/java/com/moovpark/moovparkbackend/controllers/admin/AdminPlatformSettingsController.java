package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PlatformSettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** TC-H-04: persisted platform feature-flag overrides (SYSTEM_ADMIN only). */
@RestController
@RequestMapping("/api/admin/system/settings/flags")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "System settings", description = "Platform feature-flag overrides")
public class AdminPlatformSettingsController {

    private final PlatformSettingsService settings;

    @Operation(summary = "List persisted feature-flag overrides")
    @GetMapping
    public Map<String, Boolean> list() {
        return settings.overrides();
    }

    @Operation(summary = "Set one feature flag")
    @PutMapping("/{key}")
    public Map<String, Boolean> set(@PathVariable String key,
                                    @RequestParam boolean enabled,
                                    @AuthenticationPrincipal User user) {
        return settings.setFlag(key, enabled, user == null ? null : user.getId());
    }

    @Operation(summary = "Remove an override and fall back to the server default")
    @DeleteMapping("/{key}")
    public Map<String, Boolean> clear(@PathVariable String key) {
        return settings.clearFlag(key);
    }
}
