package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.SessionEarnedRevenueService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/partner/revenue/classes")
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACCOUNTANT')")
public class SessionEarnedRevenueController {
    private final SessionEarnedRevenueService service;

    @GetMapping("/{classId}/earned")
    public SessionEarnedRevenueService.Report earned(@PathVariable Integer classId,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
            @AuthenticationPrincipal User caller) {
        return service.report(classId,from,to,caller);
    }
}
