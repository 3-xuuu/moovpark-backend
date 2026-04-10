package com.moovpark.moovparkbackend.controllers.web;

import com.moovpark.moovparkbackend.dto.response.AssignmentResponses.*;
import com.moovpark.moovparkbackend.services.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
@Tag(name = "Assignments", description = "Assignment & Submission Management")
public class AssignmentController {

    private final AssignmentService assignmentService;

    @Operation(summary = "List assignments for a partner")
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

