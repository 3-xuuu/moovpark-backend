package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PublicTeacherApplyRequest;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/public/teachers")
@RequiredArgsConstructor
@Tag(name = "Public Teacher", description = "Public teacher application / registration")
public class PublicTeacherController {

    private final TeacherManagementService teacherService;

    /**
     * Public application for new teachers/coaches ("Moov Network" talent hub).
     *
     * WHY Multipart: nhan ca JSON metadata (part "application") lan file CV/Portfolio PDF
     * (part "cvFile") trong cung 1 request.
     * WHY TeacherManagementService: Reuses logic for User/Teacher creation and account notification.
     */
    @Operation(summary = "Apply as a teacher/coach (Public)")
    @PostMapping(value = "/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> apply(
            @Valid @RequestPart("application") PublicTeacherApplyRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile) {
        teacherService.applyAsTeacher(request, cvFile);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }
}
