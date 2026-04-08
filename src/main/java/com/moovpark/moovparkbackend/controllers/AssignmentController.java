package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import com.moovpark.moovparkbackend.services.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AssignmentController — Xem bài tập và bài nộp (read-only từ phía Partner).
 * WHY: .NET PartnerController chỉ có 2 endpoint read-only cho Assignment:
 * AssignmentList (danh sách) và AssignmentDetail (chi tiết + submissions).
 * Create/Edit được thực hiện từ Teacher/Parent app (KidsmoovController).
 */
@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
@Tag(name = "Assignments", description = "Assignment & Submission Management")
public class AssignmentController {

    private final AssignmentService assignmentService;

    @Operation(summary = "List assignments for a partner (via schedule → class → partner)")
    @GetMapping
    public ResponseEntity<List<AssignmentSummary>> getAssignments(@RequestParam Integer partnerId) {
        return ResponseEntity.ok(assignmentService.getAssignments(partnerId));
    }

    @Operation(summary = "Get assignment details with submissions and attachments")
    @GetMapping("/{id}")
    public ResponseEntity<AssignmentDetail> getAssignment(@PathVariable Integer id) {
        return ResponseEntity.ok(assignmentService.getAssignment(id));
    }

    @Operation(summary = "Delete an assignment and all related submissions/attachments")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAssignment(@PathVariable Integer id) {
        assignmentService.deleteAssignment(id);
    }
}
