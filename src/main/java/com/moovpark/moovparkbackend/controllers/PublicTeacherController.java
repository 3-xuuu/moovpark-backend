package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.PublicTeacherApplyRequest;
import com.moovpark.moovparkbackend.exceptions.RateLimitedException;
import com.moovpark.moovparkbackend.services.LeadIntakeRateLimiter;
import com.moovpark.moovparkbackend.services.TeacherManagementService;
import com.moovpark.moovparkbackend.services.security.BotVerificationService;
import com.moovpark.moovparkbackend.services.security.ClientIpResolver;
import com.moovpark.moovparkbackend.services.security.RequestOrigin;
import jakarta.servlet.http.HttpServletRequest;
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

    private static final String ENDPOINT = "teacher_apply";

    private final TeacherManagementService teacherService;
    private final LeadIntakeRateLimiter rateLimiter;
    private final BotVerificationService botVerification;
    private final ClientIpResolver ipResolver;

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
            HttpServletRequest http,
            @Valid @RequestPart("application") PublicTeacherApplyRequest request,
            @RequestPart(value = "cvFile", required = false) MultipartFile cvFile,
            @RequestParam(value = "botToken", required = false) String botToken) {
        // Xác minh TRƯỚC khi đụng tới file CV hay tạo tài khoản. botToken là text part riêng, không nằm trong JSON.
        String clientIp = ipResolver.resolve(http);
        if (!rateLimiter.tryAcquirePublicIntake(clientIp, ENDPOINT)) {
            throw new RateLimitedException("Too many submissions. Please try again later.");
        }
        botVerification.verify(botToken, ENDPOINT, RequestOrigin.hostname(http), clientIp);
        teacherService.applyAsTeacher(request, cvFile);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

}
