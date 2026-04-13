package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.request.BulkAssignRequest;
import com.moovpark.moovparkbackend.dto.request.StudentCreateRequest;
import com.moovpark.moovparkbackend.dto.request.StudentUpdateRequest;
import com.moovpark.moovparkbackend.dto.request.WithdrawRequest;
import com.moovpark.moovparkbackend.dto.response.StudentResponse;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.PartnerService;
import com.moovpark.moovparkbackend.services.StudentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/partner/students")
@RequiredArgsConstructor
@Tag(name = "Partner - Students", description = "Student management for Partner")
public class StudentController {

    private final StudentService studentService;
    private final PartnerService partnerService;

    @Operation(summary = "List all parents for current partner")
    @GetMapping("/parents")
    public ResponseEntity<List<StudentResponse.ParentSummary>> listParents(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.listParents(getPartnerId(user)));
    }

    @Operation(summary = "List all students for current partner")
    @GetMapping
    public ResponseEntity<List<StudentResponse.StudentSummary>> listStudents(
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.listStudents(getPartnerId(user)));
    }

    @Operation(summary = "Get student detail")
    @GetMapping("/{id}")
    public ResponseEntity<StudentResponse.StudentDetail> getStudent(
            @PathVariable Integer id,
            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(studentService.getStudent(id, getPartnerId(user)));
    }

    @Operation(summary = "Create student (dual-mode: existing or new parent)")
    @PostMapping
    public ResponseEntity<Void> createStudent(
            @Valid @RequestBody StudentCreateRequest request,
            @AuthenticationPrincipal User user) {
        studentService.createStudent(request, getPartnerId(user));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(summary = "Update student + parent info")
    @PutMapping("/{id}")
    public ResponseEntity<Void> updateStudent(
            @Valid @RequestBody StudentUpdateRequest request,
            @AuthenticationPrincipal User user) {
        studentService.updateStudent(request, getPartnerId(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Toggle student status")
    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> toggleStatus(
            @PathVariable Integer id,
            @RequestParam String status,
            @AuthenticationPrincipal User user) {
        studentService.toggleStatus(id, status, getPartnerId(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Assign multiple students to a class (with capacity check)")
    @PostMapping("/bulk-assign")
    public ResponseEntity<Void> bulkAssign(
            @Valid @RequestBody BulkAssignRequest request,
            @AuthenticationPrincipal User user) {
        studentService.bulkAssign(request, getPartnerId(user));
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Withdraw student from classes")
    @PostMapping("/withdraw")
    public ResponseEntity<Void> withdrawClasses(
            @Valid @RequestBody WithdrawRequest request,
            @AuthenticationPrincipal User user) {
        studentService.withdrawClasses(request, getPartnerId(user));
        return ResponseEntity.ok().build();
    }

    private Integer getPartnerId(User user) {
        return partnerService.findByUserId(user.getId()).id();
    }
}
