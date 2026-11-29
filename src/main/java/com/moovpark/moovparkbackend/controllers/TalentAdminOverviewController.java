package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.services.talent.TalentAdminOverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Tổng quan Talent toàn hệ thống. Chỉ SYSTEM_ADMIN: nằm dưới {@code /api/admin/talent/**} (Endpoints.SYSTEM_ADMIN_ROUTES). */
@RestController
@RequestMapping("/api/admin/talent/overview")
@RequiredArgsConstructor
@Tag(name = "Talent admin overview", description = "Số tài khoản Lite, gia sư, lớp phụ huynh, tin tuyển dụng và doanh thu Credits")
public class TalentAdminOverviewController {

    private final TalentAdminOverviewService service;

    @Operation(summary = "[ADMIN] Tổng quan Talent trong N ngày gần nhất (7 đến 90, mặc định 30)")
    @GetMapping
    public ResponseEntity<TalentAdminOverviewService.Overview> overview(@RequestParam(required = false) Integer days) {
        return ResponseEntity.ok(service.overview(days));
    }
}
