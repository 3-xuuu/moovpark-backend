package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ConsultationResult;
import com.moovpark.moovparkbackend.dto.response.ParentGrowthProfileResponses.ParentGrowthProfile;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.ParentGrowthProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/app/growth-profiles/students/{studentId}")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PARENT')")
@Tag(name = "Parent Growth Profiles", description = "Approved-only child growth profiles")
public class AppGrowthProfileController {

    private final ParentGrowthProfileService profileService;
    private final CallerContextService callerContextService;

    @GetMapping
    @Operation(summary = "[APP/FAMILY WEB] List approved growth profiles for one own child")
    public ResponseEntity<List<ParentGrowthProfile>> list(
            @PathVariable Integer studentId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = parentWithChild(user, studentId);
        return ResponseEntity.ok(profileService.listApproved(studentId, caller.parentId()));
    }

    @GetMapping("/profiles/{profileId}")
    @Operation(summary = "[APP/FAMILY WEB] Get one approved growth profile for one own child")
    public ResponseEntity<ParentGrowthProfile> get(
            @PathVariable Integer studentId,
            @PathVariable Integer profileId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = parentWithChild(user, studentId);
        return ResponseEntity.ok(profileService.getApproved(studentId, profileId, caller.parentId()));
    }

    @GetMapping(value = "/profiles/{profileId}/profile.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "[APP/FAMILY WEB] Render one approved growth profile as PDF")
    public ResponseEntity<byte[]> pdf(
            @PathVariable Integer studentId,
            @PathVariable Integer profileId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = parentWithChild(user, studentId);
        byte[] bytes = profileService.renderApprovedPdf(studentId, profileId, caller.parentId());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"growth-profile-" + studentId + "-" + profileId + ".pdf\"")
                .body(bytes);
    }

    @PostMapping("/profiles/{profileId}/courses/{courseId}/consultations")
    @Operation(summary = "[APP/FAMILY WEB] Idempotently request consultation for an approved recommended course")
    public ResponseEntity<ConsultationResult> requestConsultation(
            @PathVariable Integer studentId,
            @PathVariable Integer profileId,
            @PathVariable Integer courseId,
            @AuthenticationPrincipal User user) {
        CallerContext caller = parentWithChild(user, studentId);
        ConsultationResult result = profileService.requestConsultation(
                studentId, profileId, courseId, caller.parentId());
        return ResponseEntity.status(result.alreadyRequested() ? HttpStatus.OK : HttpStatus.CREATED).body(result);
    }

    private CallerContext parentWithChild(User user, Integer studentId) {
        CallerContext caller = callerContextService.resolve(user);
        callerContextService.requireChild(caller, studentId);
        return caller;
    }
}
