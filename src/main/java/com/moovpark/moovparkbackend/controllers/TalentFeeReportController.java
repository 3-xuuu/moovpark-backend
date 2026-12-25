package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.talentwallet.TalentFeeReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Báo cáo phí Talent toàn hệ thống. Chỉ SYSTEM_ADMIN: nằm dưới {@code /api/admin/talent/**} (Endpoints.SYSTEM_ADMIN_ROUTES). */
@RestController
@RequestMapping("/api/admin/talent/fees")
@RequiredArgsConstructor
@Tag(name = "Talent fee report", description = "Phí Talent theo trung tâm, theo tháng")
public class TalentFeeReportController {

    private final TalentFeeReportService service;

    @Operation(summary = "[ADMIN] Nạp, phí buổi dạy và số dư ví Talent của mọi trung tâm trong một tháng")
    @GetMapping
    public ResponseEntity<TalentFeeReportService.Report> report(@RequestParam(required = false) String month) {
        return ResponseEntity.ok(service.report(month));
    }
}
