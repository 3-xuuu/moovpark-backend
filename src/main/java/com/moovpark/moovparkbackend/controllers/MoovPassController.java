package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * MoovPassController — MoovPass key lifecycle management.
 */
@RestController
@RequestMapping("/api/moovpass")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "MoovPass", description = "MoovPass key management")
public class MoovPassController {

    private final MoovPassKeyRepository moovPassKeyRepository;

    @Operation(summary = "Get MoovPass keys for partner")
    @GetMapping("/keys")
    public ResponseEntity<?> getKeys(@RequestParam Integer partnerId) {
        var keys = moovPassKeyRepository.findWithScanLogsByPartnerId(partnerId);

        var dto = keys.stream().map(k -> Map.<String, Object>of(
                "keyCode", k.getKeyCode(),
                "durationDays", k.getDurationDays(),
                "generatedAt", k.getGeneratedAt(),
                "firstScanAt", k.getFirstScanAt(),
                "status", k.isUsageExpired() ? "expired" : (k.getFirstScanAt() != null ? "used" : "unused")
        )).toList();

        return ResponseEntity.ok(Map.of("keys", dto));
    }

    @Operation(summary = "Lookup a MoovPass key")
    @GetMapping("/keys/lookup")
    public ResponseEntity<?> lookupKey(@RequestParam String keyCode) {
        return moovPassKeyRepository.findByKeyCode(keyCode)
                .map(k -> ResponseEntity.ok((Object) k))
                .orElse(ResponseEntity.status(404).body(Map.of("error", "Key not found.")));
    }
}
