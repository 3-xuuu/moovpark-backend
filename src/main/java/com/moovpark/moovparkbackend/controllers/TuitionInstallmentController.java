package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TuitionInstallmentCollectionService;
import com.moovpark.moovparkbackend.services.TuitionInstallmentService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class TuitionInstallmentController {
    private final TuitionInstallmentCollectionService collections;
    private final TuitionInstallmentService installments;

    public record CreatePlanRequest(int periods, LocalDate firstDueDate, Integer intervalDays) {}

    @PostMapping("/api/partner/tuition-charges/{chargeId}/installment-collections")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionInstallmentService.Result collect(@PathVariable Integer chargeId,
            @Valid @RequestBody TuitionInstallmentCollectionService.Request request,
            @AuthenticationPrincipal User user) {
        return collections.collect(chargeId, request, user);
    }

    @PostMapping("/api/partner/tuition-charges/{chargeId}/installment-plan")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACCOUNTANT')")
    public TuitionInstallmentService.PlanView createPlan(@PathVariable Integer chargeId,
            @RequestBody CreatePlanRequest request, @AuthenticationPrincipal User user) {
        return installments.createPlan(chargeId, request.periods(), request.firstDueDate(),
                request.intervalDays(), user.getId());
    }

    @GetMapping("/api/partner/tuition-charges/{chargeId}/installment-plan")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionInstallmentService.PlanView plan(@PathVariable Integer chargeId) {
        return installments.plan(chargeId);
    }

    @GetMapping("/api/partner/tuition-charges/{chargeId}/installment-balance")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionInstallmentService.Result balance(@PathVariable Integer chargeId,
            @AuthenticationPrincipal User user) {
        return collections.balance(chargeId, user);
    }

    @GetMapping("/api/partner/registrations/{registrationId}/installment-balance")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionInstallmentService.Result registrationBalance(@PathVariable Integer registrationId,
            @AuthenticationPrincipal User user) {
        return collections.balanceForRegistration(registrationId, user);
    }
}
