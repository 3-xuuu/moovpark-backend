package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.AppIdentityGuard;
import com.moovpark.moovparkbackend.services.StudentDataExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Quyền được xuất dữ liệu của con (A13-03): phụ huynh tải toàn bộ dữ liệu trung tâm đang giữ về con mình. */
@RestController
@RequiredArgsConstructor
@Tag(name = "App - Data export", description = "[APP] Right to access: export everything the center holds about the child")
public class AppDataExportController {

    private final StudentDataExportService exportService;
    private final AppIdentityGuard identityGuard;

    @Operation(summary = "[APP] Parent exports the data held about their child as JSON")
    @GetMapping("/api/app/students/{studentId}/data-export")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Map<String, Object>> export(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        var student = identityGuard.requireChild(parent, studentId);
        // Xuất toàn bộ dữ liệu của con là quyền của người giám hộ chính, không phải người giám hộ phụ.
        if (!parent.getId().equals(student.getParentId())) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException("Only the primary guardian can export the child's data.");
        }
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=student-" + studentId + "-data.json")
                .body(exportService.export(studentId));
    }
}
