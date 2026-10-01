package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.GrowthProfileResponses.GrowthProfileContext;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.GrowthProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/growth-profiles")
@RequiredArgsConstructor
@Tag(name = "Growth Profiles", description = "Deterministic student growth evidence and readiness")
public class GrowthProfileController {

    private final GrowthProfileService growthProfileService;
    private final CallerContextService callerContextService;

    @PreAuthorize("hasAnyRole('TEACHER','CENTER','COMPLEX','PARTNER','ACADEMIC')")
    @Operation(summary = "[WEB] Growth profile readiness and skill series; no AI or credit cost")
    @GetMapping("/students/{studentId}/context")
    public ResponseEntity<GrowthProfileContext> getContext(
            @PathVariable Integer studentId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        callerContextService.requireStudent(caller, studentId);
        return ResponseEntity.ok(growthProfileService.getContext(
                studentId,
                caller.rootId(),
                caller.branchId()));
    }
}
