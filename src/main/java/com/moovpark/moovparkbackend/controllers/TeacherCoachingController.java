package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Readiness;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.Snapshot;
import com.moovpark.moovparkbackend.dto.response.TeacherCoachingResponses.MissingDataSummary;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.TeacherCoachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import com.moovpark.moovparkbackend.dto.request.VoiceNoteRequests;
import com.moovpark.moovparkbackend.dto.response.VoiceNoteResponses;
import com.moovpark.moovparkbackend.services.VoiceNoteService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/teacher-coaching")
@RequiredArgsConstructor
@Tag(name = "Teacher Coaching", description = "Private readiness and evidence for teacher coaching")
public class TeacherCoachingController {

    private final TeacherCoachingService teacherCoachingService;
    private final CallerContextService callerContextService;
    private final VoiceNoteService voiceNoteService;

    @GetMapping("/readiness")
    @PreAuthorize("hasAnyRole('ACADEMIC','TEACHER')")
    @Operation(summary = "[WEB] Count deterministic evidence before teacher coaching")
    public ResponseEntity<Readiness> readiness(
            @RequestParam(required = false) Integer teacherId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        Integer effectiveTeacherId = callerContextService.requireTeacher(caller, teacherId);
        return ResponseEntity.ok(teacherCoachingService.readiness(caller.rootId(), effectiveTeacherId, month));
    }

    @PostMapping("/generate")
    @PreAuthorize("hasAnyRole('ACADEMIC','TEACHER')")
    @Operation(summary = "[WEB] Generate private monthly teacher coaching")
    public ResponseEntity<Snapshot> generate(
            @RequestParam(required = false) Integer teacherId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        Integer effectiveTeacherId = callerContextService.requireTeacher(caller, teacherId);
        return ResponseEntity.ok(teacherCoachingService.generate(caller.rootId(), effectiveTeacherId, month));
    }

    @GetMapping("/missing-data")
    @PreAuthorize("hasAnyRole('ACADEMIC','TEACHER')")
    @Operation(summary = "[WEB] List classes with students missing monthly session notes")
    public ResponseEntity<MissingDataSummary> missingData(
            @RequestParam(required = false) Integer teacherId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate month,
            @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        Integer effectiveTeacherId = callerContextService.requireTeacher(caller, teacherId);
        return ResponseEntity.ok(teacherCoachingService.missingData(caller.rootId(), effectiveTeacherId, month));
    }

    @PostMapping("/voice-notes")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<VoiceNoteResponses.Draft> voiceNotes(@Valid @RequestBody VoiceNoteRequests.Draft request,
                                                               @AuthenticationPrincipal User user) {
        CallerContext caller = callerContextService.resolve(user);
        Integer teacherId = callerContextService.requireTeacher(caller, null);
        return ResponseEntity.ok(voiceNoteService.draft(caller.rootId(), teacherId, request.scheduleId(), request.transcript()));
    }
}
