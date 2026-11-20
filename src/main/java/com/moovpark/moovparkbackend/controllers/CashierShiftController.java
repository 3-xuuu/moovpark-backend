package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.CashierShiftService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/** TC-E-12: cash drawer for tuition collections. */
@RestController
@RequestMapping("/api/partner/cashier-shifts")
@RequiredArgsConstructor
public class CashierShiftController {

    private static final String CASHIER = "hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','CASHIER')";

    private final CashierShiftService service;
    private final CallerContextService callers;

    public record OpenRequest(BigDecimal openingFloat) {}
    public record CloseRequest(BigDecimal countedCash, String reason) {}

    @PostMapping("/open")
    @PreAuthorize(CASHIER)
    public CashierShiftService.ShiftView open(@RequestBody OpenRequest request,
                                              @AuthenticationPrincipal User user) {
        CallerContext ctx = callers.resolve(user);
        return service.open(ctx.partnerId(), user.getId(), request.openingFloat());
    }

    @GetMapping("/current")
    @PreAuthorize(CASHIER)
    public ResponseEntity<CashierShiftService.ShiftView> current(@AuthenticationPrincipal User user) {
        CallerContext ctx = callers.resolve(user);
        return ResponseEntity.ok(service.current(ctx.partnerId(), user.getId()));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize(CASHIER)
    public CashierShiftService.ShiftView close(@PathVariable Long id,
                                               @RequestBody CloseRequest request,
                                               @AuthenticationPrincipal User user) {
        CallerContext ctx = callers.resolve(user);
        return service.close(id, ctx.partnerId(), user.getId(), request.countedCash(), request.reason());
    }

    @GetMapping
    @PreAuthorize(CASHIER)
    public List<CashierShiftService.ShiftView> history(@AuthenticationPrincipal User user) {
        return service.history(callers.resolve(user).partnerId());
    }
}
