package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.KeyConfigRequests.SaveKeyConfigRequest;
import com.moovpark.moovparkbackend.dto.response.KeyConfigResponses.*;
import com.moovpark.moovparkbackend.services.KeyConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * KeyConfigController — System Admin CRUD cho key pricing config.
 *
 * WHY thin controller: Chỉ delegate, không chứa business logic.
 * Tất cả validation + versioning logic nằm trong KeyConfigServiceImpl.
 */
@RestController
@RequestMapping("/api/key-configs")
@RequiredArgsConstructor
@Tag(name = "Key Config", description = "System Admin: MoovPass Key Pricing Configuration")
public class KeyConfigController {

    private final KeyConfigService keyConfigService;

    @Operation(summary = "List all key configs (active + historical)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping
    public ResponseEntity<List<KeyConfigSummary>> listAll() {
        return ResponseEntity.ok(keyConfigService.listAllConfigs());
    }

    @Operation(summary = "Get single key config by ID")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<KeyConfigSummary> getById(@PathVariable Integer id) {
        return ResponseEntity.ok(keyConfigService.getConfig(id));
    }

    @Operation(summary = "Create or update key config (close old + create new version)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @PostMapping
    public ResponseEntity<KeyConfigSummary> save(@RequestBody SaveKeyConfigRequest request) {
        return ResponseEntity.ok(keyConfigService.saveConfig(request));
    }

    @Operation(summary = "Disable/close active key config (soft delete)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @PostMapping("/{id}/disable")
    public ResponseEntity<Map<String, String>> disable(@PathVariable Integer id) {
        keyConfigService.disableConfig(id);
        return ResponseEntity.ok(Map.of("success", "true", "message", "Config disabled successfully"));
    }

    @Operation(summary = "Get price history for a center + pass type")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping("/history")
    public ResponseEntity<List<KeyConfigHistory>> getPriceHistory(
            @RequestParam Integer centerId,
            @RequestParam int passType) {
        return ResponseEntity.ok(keyConfigService.getPriceHistory(centerId, passType));
    }

    @Operation(summary = "Get key config overview stats (KPI cards)")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @GetMapping("/overview")
    public ResponseEntity<KeyConfigOverview> getOverview() {
        return ResponseEntity.ok(keyConfigService.getOverview());
    }
}
