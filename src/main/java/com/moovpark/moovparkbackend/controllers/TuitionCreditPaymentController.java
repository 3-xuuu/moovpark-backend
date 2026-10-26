package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.services.TuitionCreditPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
public class TuitionCreditPaymentController {
    private final TuitionCreditPaymentService payments;

    @PostMapping("/api/app/tuition-charges/{chargeId}/pay-with-credit")
    @PreAuthorize("hasRole('PARENT')")
    public TuitionCreditPaymentService.Result parent(@PathVariable Integer chargeId,@AuthenticationPrincipal User user) {
        return payments.pay(chargeId,user);
    }

    @GetMapping("/api/partner/registrations/{registrationId}/tuition-credit-quote")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionCreditPaymentService.Quote quote(@PathVariable Integer registrationId,@AuthenticationPrincipal User user) {
        return payments.quote(registrationId,user);
    }

    @PostMapping("/api/partner/tuition-charges/{chargeId}/pay-with-credit")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionCreditPaymentService.Result staff(@PathVariable Integer chargeId,@AuthenticationPrincipal User user) {
        return payments.pay(chargeId,user);
    }

    @PostMapping("/api/partner/tuition-charges/{chargeId}/pay-with-credit-and-cash")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES','ACCOUNTANT')")
    public TuitionCreditPaymentService.MixedResult mixed(@PathVariable Integer chargeId,
            @Valid @RequestBody TuitionCreditPaymentService.MixedRequest request,@AuthenticationPrincipal User user) {
        return payments.payMixed(chargeId,request,user);
    }
}
