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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Quyền được xuất dữ liệu của con (A13-03): phụ huynh tải toàn bộ dữ liệu trung tâm đang giữ về con mình. */
@RestController
@RequiredArgsConstructor
@Tag(name = "App - Data export", description = "[APP] Right to access: export everything the center holds about the child")
public class AppDataExportController {

    private final AppIdentityGuard identityGuard;
    private final com.moovpark.moovparkbackend.services.DataExportRequestService requestService;

    /** TC-C-17: kết quả một yêu cầu xuất. {@code downloadPath} chỉ dùng được đến {@code expiresAt}. */
    public record ExportRequestView(Integer id, Integer studentId, String status, LocalDateTime createdAt,
                                    LocalDateTime expiresAt, LocalDateTime downloadedAt, String downloadPath) {
        static ExportRequestView of(com.moovpark.moovparkbackend.models.DataExportRequest r) {
            return new ExportRequestView(r.getId(), r.getStudentId(), r.getStatus().name(), r.getCreatedAt(),
                    r.getExpiresAt(), r.getDownloadedAt(), "/api/app/data-export-requests/" + r.getId() + "/download");
        }
    }

    @Operation(summary = "[APP] Parent requests a personal-data export of their child (record + expiring download)")
    @PostMapping("/api/app/students/{studentId}/data-export-requests")
    @PreAuthorize("hasRole('PARENT')")
    public ExportRequestView request(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        var student = identityGuard.requireChild(parent, studentId);
        return ExportRequestView.of(requestService.create(student, parent.getId(), LocalDateTime.now()));
    }

    @Operation(summary = "[APP] Export requests of a child made by this parent")
    @GetMapping("/api/app/students/{studentId}/data-export-requests")
    @PreAuthorize("hasRole('PARENT')")
    public List<ExportRequestView> requests(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        identityGuard.requireChild(parent, studentId);
        return requestService.list(studentId, parent.getId()).stream().map(ExportRequestView::of).toList();
    }

    @Operation(summary = "[APP] Download an export before its link expires (410 afterwards)")
    @GetMapping("/api/app/data-export-requests/{requestId}/download")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Map<String, Object>> download(@PathVariable Integer requestId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=data-export-" + requestId + ".json")
                .body(requestService.download(requestId, parent.getId(), LocalDateTime.now()));
    }

    @Operation(summary = "[APP] Parent exports the data held about their child as JSON")
    @GetMapping("/api/app/students/{studentId}/data-export")
    @PreAuthorize("hasRole('PARENT')")
    public ResponseEntity<Map<String, Object>> export(@PathVariable Integer studentId, @AuthenticationPrincipal User user) {
        var parent = identityGuard.requireParent(user, null);
        var student = identityGuard.requireChild(parent, studentId);
        // Bản tải trực tiếp cũ vẫn dùng được nhưng nay cũng để lại bản ghi yêu cầu (TC-C-17); quyền "người giám hộ chính"
        // được kiểm trong create().
        LocalDateTime now = LocalDateTime.now();
        var record = requestService.create(student, parent.getId(), now);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=student-" + studentId + "-data.json")
                .body(requestService.download(record.getId(), parent.getId(), now));
    }
}
