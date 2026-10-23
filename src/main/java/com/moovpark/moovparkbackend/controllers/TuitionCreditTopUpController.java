package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TuitionCreditTopUpService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
public class TuitionCreditTopUpController {
    private final TuitionCreditTopUpService payments;

    @PostMapping("/api/app/moovpass/top-up-requests/{requestId}/pay-with-credit")
    @PreAuthorize("hasRole('PARENT')")
    public TuitionCreditTopUpService.Result parent(@PathVariable Integer requestId,@AuthenticationPrincipal User user) {
        return payments.pay(requestId,user);
    }

    @PostMapping("/api/partner/moovpass-topup-requests/{requestId}/pay-with-credit")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionCreditTopUpService.Result staff(@PathVariable Integer requestId,@AuthenticationPrincipal User user) {
        return payments.pay(requestId,user);
    }
}
