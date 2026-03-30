package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.GenerateMoovPassRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.response.ReceptionResponses.*;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.services.ReceptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reception")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Reception", description = "Student, MoovPass, and Registration management")
public class ReceptionController {

    private final ReceptionService receptionService;
    private final com.moovpark.moovparkbackend.services.PartnerService partnerService;

    private Integer getPartnerIdFromAuth() {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new IllegalStateException("User not authenticated.");
        }
        var user = (com.moovpark.moovparkbackend.models.User) auth.getPrincipal();
        var partner = partnerService.findByUserId(user.getId());
        if (partner == null) {
            throw new IllegalStateException("User is not associated with a partner.");
        }
        return partner.getId();
    }

    @Operation(summary = "Search students")
    @GetMapping("/students")
    public ResponseEntity<List<StudentListItem>> students(@RequestParam(required = false) String searchTerm) {
        return ResponseEntity.ok(receptionService.searchStudents(getPartnerIdFromAuth(), searchTerm));
    }

    @Operation(summary = "Create student profile")
    @PostMapping("/students")
    public ResponseEntity<?> createStudent(@Valid @RequestBody StudentCreateRequest request) {
        var student = receptionService.createStudent(getPartnerIdFromAuth(), request);
        return ResponseEntity.ok(Map.of("success", true, "studentId", student.getId()));
    }

    @Operation(summary = "Get MoovPass generation form data")
    @GetMapping("/moovpass/generate-form")
    public ResponseEntity<GenerateFormData> getGenerateFormData() {
        return ResponseEntity.ok(receptionService.getGenerateFormData(getPartnerIdFromAuth()));
    }

    @Operation(summary = "Generate MoovPass key")
    @PostMapping("/moovpass/generate")
    public ResponseEntity<?> generateMoovPassKey(@Valid @RequestBody GenerateMoovPassRequest request) {
        String key = receptionService.generateMoovPassKey(getPartnerIdFromAuth(), request);
        return ResponseEntity.ok(Map.of("success", true, "keyCode", key));
    }

    @Operation(summary = "List registration requests")
    @GetMapping("/registrations")
    public ResponseEntity<List<RegistrationRequestDetail>> listRegistrations() {
        return ResponseEntity.ok(receptionService.listRegistrationRequests(getPartnerIdFromAuth()));
    }

    @Operation(summary = "Get registration request detail")
    @GetMapping("/registrations/{id}")
    public ResponseEntity<RegistrationRequestDetail> getRegistration(@PathVariable Integer id) {
        return ResponseEntity.ok(receptionService.getRequestDetail(id, getPartnerIdFromAuth()));
    }

    @Operation(summary = "Save/Update registration request")
    @PostMapping("/registrations/save")
    public ResponseEntity<?> saveRequest(@RequestBody RegistrationRequest request) {
        try {
            receptionService.saveRequest(getPartnerIdFromAuth(), request);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (IllegalStateException ex) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @Operation(summary = "Delete registration request")
    @DeleteMapping("/registrations/{id}")
    public ResponseEntity<?> deleteRequest(@PathVariable Integer id) {
        receptionService.deleteRequest(id, getPartnerIdFromAuth());
        return ResponseEntity.ok(Map.of("success", true));
    }
}
