package com.moovpark.moovparkbackend.controllers.app;

import com.moovpark.moovparkbackend.dto.request.KidsmoovRequests.*;
import com.moovpark.moovparkbackend.services.RegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * AppRegistrationController — Mobile app endpoint for parent class registration.
 * WHY tách: Parent đăng ký lớp học cho con từ app — khác workflow PartnerRegistrationController (web).
 */
@RestController
@RequestMapping("/api/app/registrations")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "App - Registrations", description = "Parent registers student for class (mobile app)")
public class AppRegistrationController {

    private final RegistrationService registrationService;

    @Operation(summary = "Parent registers student for a class")
    @PostMapping
    public ResponseEntity<?> registerClass(@Valid @RequestBody ClassRegistrationRequest request) {
        try {
            var registration = registrationService.registerClass(
                    request.studentId(), request.classId(), request.parentId());
            return ResponseEntity.ok(Map.of("success", true, "data", registration));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(409).body(Map.of("success", false, "message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }
}
