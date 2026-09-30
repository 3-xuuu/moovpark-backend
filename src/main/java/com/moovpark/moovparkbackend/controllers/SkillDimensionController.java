package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.SkillDimensionRequests.UpsertSkillDimensionOverrideRequest;
import com.moovpark.moovparkbackend.dto.response.SkillDimensionResponses.SkillDimensionResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AcademicScopeResolver;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.SkillDimensionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/academic/skill-dimensions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CENTER', 'COMPLEX', 'PARTNER', 'ACADEMIC')")
@Tag(name = "AI Insights Skills", description = "Canonical skill taxonomy and tenant label overrides")
public class SkillDimensionController {

    private final SkillDimensionService skillDimensionService;
    private final CallerContextService callerContextService;
    private final AcademicScopeResolver academicScopeResolver;

    @GetMapping
    @Operation(summary = "List effective skill dimensions for a tenant node")
    public ResponseEntity<List<SkillDimensionResponse>> getEffective(
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        Integer targetPartnerId = callerContextService.requireNodeInScope(context, partnerId);
        return ResponseEntity.ok(skillDimensionService.getEffectiveDimensions(targetPartnerId));
    }

    @PutMapping("/{key}")
    @Operation(summary = "Create or replace a tenant label/order override for a canonical skill")
    public ResponseEntity<SkillDimensionResponse> upsertOverride(
            @PathVariable String key,
            @RequestParam(required = false) Integer partnerId,
            @Valid @RequestBody UpsertSkillDimensionOverrideRequest request,
            @AuthenticationPrincipal User user) {
        Integer targetPartnerId = academicScopeResolver.resolveWritablePartnerId(user, partnerId);
        return ResponseEntity.ok(skillDimensionService.upsertOverride(targetPartnerId, key, request));
    }

    @DeleteMapping("/{key}")
    @ResponseStatus(NO_CONTENT)
    @Operation(summary = "Delete a tenant override and fall back to the system skill label")
    public void deleteOverride(
            @PathVariable String key,
            @RequestParam(required = false) Integer partnerId,
            @AuthenticationPrincipal User user) {
        Integer targetPartnerId = academicScopeResolver.resolveWritablePartnerId(user, partnerId);
        skillDimensionService.deleteOverride(targetPartnerId, key);
    }
}
