package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.request.LeadRequests.PublicLeadRequest;
import com.moovpark.moovparkbackend.services.LeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Public lead intake — form/fanpage/Zalo đẩy phụ huynh tiềm năng vào phễu.
 * Không auth (permitAll qua {@code /api/public/tenants/{slug}/leads}); tenant
 * xác định bằng slug. Anti-spam (rate-limit / webhook signature) là lớp riêng
 * — TODO trước khi go-live public.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Public Leads", description = "Lead intake công khai")
public class PublicLeadController {

    private final LeadService service;

    @Operation(summary = "[PUBLIC] Gửi thông tin phụ huynh quan tâm → vào phễu")
    @PostMapping("/api/public/tenants/{slug}/leads")
    public ResponseEntity<Map<String, Object>> submit(
            @PathVariable String slug,
            @Valid @RequestBody PublicLeadRequest request) {
        service.submitPublic(slug, request);
        return ResponseEntity.ok(Map.of("success", true));
    }
}
