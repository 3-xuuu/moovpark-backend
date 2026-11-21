package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.talent.TalentReportService;
import com.moovpark.moovparkbackend.services.talent.TalentReportService.ReportedItem;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Hàng báo cáo Talent + khoá tổ chức Lite. Dưới /api/admin/talent/** nên đã thuộc SYSTEM_ADMIN_ROUTES. */
@RestController
@RequestMapping("/api/admin/talent")
@RequiredArgsConstructor
@Tag(name = "Admin Talent Reports", description = "Báo cáo vi phạm và khoá tổ chức Lite")
public class AdminTalentReportController {

    private final TalentReportService reports;

    @GetMapping("/reports")
    public ResponseEntity<List<ReportedItem>> open() {
        return ResponseEntity.ok(reports.openItems());
    }

    @PostMapping("/reports/{type}/{id}/dismiss")
    public ResponseEntity<Void> dismiss(@PathVariable String type, @PathVariable Integer id, @AuthenticationPrincipal User admin) {
        reports.dismiss(type, id, admin.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/partners/{id}/suspend")
    public ResponseEntity<Void> suspend(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        reports.suspendLiteOrg(id, admin.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/partners/{id}/verify")
    public ResponseEntity<Void> verify(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        reports.setLiteVerified(id, true, admin.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/partners/{id}/unverify")
    public ResponseEntity<Void> unverify(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        reports.setLiteVerified(id, false, admin.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/partners/{id}/reinstate")
    public ResponseEntity<Void> reinstate(@PathVariable Integer id, @AuthenticationPrincipal User admin) {
        reports.reinstateLiteOrg(id, admin.getId());
        return ResponseEntity.noContent().build();
    }
}
