package com.moovpark.moovparkbackend.controllers.admin;

import com.moovpark.moovparkbackend.security.CrmAccess;
import com.moovpark.moovparkbackend.services.crm.CrmLinkedInLeadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Trạng thái nhận lead LinkedIn (admin). */
@RestController
@RequestMapping("/api/admin/crm")
@RequiredArgsConstructor
@Tag(name = "CRM email", description = "LinkedIn Lead Gen")
public class AdminCrmLinkedInController {

    private final CrmLinkedInLeadService service;

    @Operation(summary = "[ADMIN] Trạng thái LinkedIn Lead Gen (không trả token/secret)")
    @PreAuthorize(CrmAccess.ADMIN)
    @GetMapping("/linkedin/status")
    public CrmLinkedInLeadService.Status status() {
        return service.status();
    }
}
