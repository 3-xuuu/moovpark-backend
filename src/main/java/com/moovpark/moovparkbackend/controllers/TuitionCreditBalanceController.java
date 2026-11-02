package com.moovpark.moovparkbackend.controllers;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.TreeMap;

/** Read tuition-only balances without exposing revenue or bank custody details to families. */
@RestController @RequiredArgsConstructor
public class TuitionCreditBalanceController {
    private final CallerContextService callers;
    private final TuitionCreditEntryRepository credits;
    private final com.moovpark.moovparkbackend.services.TuitionCreditHoldService holds;
    private final com.moovpark.moovparkbackend.services.GuardianAccessService guardians;
    public record Balance(String currencyCode,BigDecimal amount) {}

    @GetMapping("/api/app/students/{studentId}/tuition-credits")
    @PreAuthorize("hasRole('PARENT')")
    @Transactional(readOnly=true)
    public List<Balance> parent(@PathVariable Integer studentId,@AuthenticationPrincipal User user) {
        var ctx=callers.resolve(user);
        var child=callers.requireStudent(ctx,studentId);
        if (!guardians.has(ctx.parentId(),child,com.moovpark.moovparkbackend.services.GuardianAccessService.Right.PAY)) {
            throw new com.moovpark.moovparkbackend.exceptions.ForbiddenException("Tuition credit requires the guardian's payment permission.");
        }
        return balances(studentId,user);
    }

    @GetMapping("/api/partner/enrollments/students/{studentId}/tuition-credits")
    @PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','ACADEMIC')")
    @Transactional(readOnly=true)
    public List<Balance> staff(@PathVariable Integer studentId,@AuthenticationPrincipal User user) {
        return balances(studentId,user);
    }

    private List<Balance> balances(Integer studentId,User user) {
        var student=callers.requireStudent(callers.resolve(user),studentId);
        var totals=new TreeMap<String,BigDecimal>();
        for (var entry:credits.findByRootTenantIdAndStudentIdOrderByIdAsc(student.getRootTenantId(),studentId)) {
            totals.merge(entry.getCurrencyCode(),entry.getAmount(),BigDecimal::add);
        }
        // Credit reserved by a pending online checkout is not spendable, so it must not show as available.
        for (var currency:List.copyOf(totals.keySet()))
            for (var reserved:holds.activeHeldByCreditEntry(student.getRootTenantId(),studentId,currency).values())
                totals.merge(currency,reserved.negate(),BigDecimal::add);
        return totals.entrySet().stream().map(e -> new Balance(e.getKey(),e.getValue())).toList();
    }
}
