package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.SafetyPillar;
import com.moovpark.moovparkbackend.services.SafetyPillarService;
import com.moovpark.moovparkbackend.utils.LocalizationHelper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "SafetyPillar", description = "Quan ly cac tru cot cam ket an toan tren landing page")
public class SafetyPillarController {

    private final SafetyPillarService safetyPillarService;

    @Operation(summary = "[PUBLIC] Lay danh sach safety pillars cua Partner (localized)")
    @GetMapping("/public/safety-pillars/{partnerId}")
    public ResponseEntity<?> getPublicPillars(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) String lang,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        String resolved = (lang != null && !lang.isBlank())
                ? lang : LocalizationHelper.resolveLang(acceptLanguage);
        return ResponseEntity.ok(safetyPillarService.getPublicPillars(partnerId, resolved));
    }

    @Operation(summary = "[ADMIN] Lay tat ca safety pillars cua Partner")
    @GetMapping("/safety-pillars/by-partner/{partnerId}")
    public ResponseEntity<?> getAdminPillars(@PathVariable Integer partnerId) {
        return ResponseEntity.ok(safetyPillarService.getAdminPillars(partnerId));
    }

    @Operation(summary = "[ADMIN] Tao safety pillar moi")
    @PostMapping("/safety-pillars")
    public ResponseEntity<?> createPillar(@RequestBody SafetyPillar pillar) {
        return ResponseEntity.ok(safetyPillarService.createPillar(pillar));
    }

    @Operation(summary = "[ADMIN] Cap nhat safety pillar")
    @PutMapping("/safety-pillars/{id}")
    public ResponseEntity<?> updatePillar(@PathVariable Integer id, @RequestBody SafetyPillar pillar) {
        return ResponseEntity.ok(safetyPillarService.updatePillar(id, pillar));
    }

    @Operation(summary = "[ADMIN] Xoa safety pillar")
    @DeleteMapping("/safety-pillars/{id}")
    public ResponseEntity<?> deletePillar(@PathVariable Integer id) {
        safetyPillarService.deletePillar(id);
        return ResponseEntity.ok().build();
    }
}
