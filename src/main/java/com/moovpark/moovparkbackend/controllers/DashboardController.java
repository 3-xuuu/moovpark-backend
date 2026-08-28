package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.dto.response.AdminResponses.PartnerDashboardData;
import com.moovpark.moovparkbackend.services.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.services.CallerContextService;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/partners/{partnerId}/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Partner MoovPass scan dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final CallerContextService callerContextService;

    @Operation(summary = "Get partner dashboard statistics (scan logs, usage rate, daily data)")
    @GetMapping
    public ResponseEntity<PartnerDashboardData> getDashboard(
            @PathVariable Integer partnerId,
            @RequestParam(required = false) LocalDateTime fromDate,
            @RequestParam(required = false) LocalDateTime toDate,
            @RequestParam(required = false) Integer staffId,
            @AuthenticationPrincipal User user) {
        var context = callerContextService.resolve(user);
        if (!callerContextService.ownsNode(context, partnerId)
                || !callerContextService.staffInScope(context, staffId)) {
            throw new ForbiddenException("Dashboard filters are outside your tenant scope.");
        }
        return ResponseEntity.ok(dashboardService.getDashboardData(partnerId, fromDate, toDate, staffId));
    }
}
