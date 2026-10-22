package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;

/** Full-charge settlement. No reservations or mixed cash/credit payments in this version. */
@Service @RequiredArgsConstructor
public class TuitionCreditPaymentService {
    private final CallerContextService callers;
    private final GuardianAccessService guardians;
    private final FinanceSettingsService finance;
    private final TuitionChargeRepository charges;
    private final TuitionCreditAccountRepository accounts;
    private final TuitionCreditEntryRepository credits;
    private final RegistrationService registrations;

    public record Result(Integer chargeId,Integer invoiceId,String status) {}

    @Transactional
    public Result pay(Integer chargeId,User actor) {
        // Match existing cash/online lock order: charge -> registration. Credit account serializes
        // spends on DIFFERENT charges; re-read the ledger after obtaining the account lock.
        var charge=charges.findByIdForUpdate(chargeId).orElseThrow(() -> new ResourceNotFoundException("Tuition charge not found."));
        var ctx=callers.resolve(actor);
        var student=callers.requireStudent(ctx,charge.getStudentId());
        if (ctx.isParent()) {
            if (!guardians.has(ctx.parentId(),student,GuardianAccessService.Right.PAY))
                throw new ForbiddenException("The guardian does not have payment permission.");
        } else {
            callers.requireNodeInScope(ctx,charge.getPartnerId());
            finance.assertCanConfirmPayments(actor);
        }
        if (charge.getStatus()==TuitionChargeStatus.PAID) return new Result(chargeId,charge.getInvoiceId(),"PAID");
        if (charge.getStatus()!=TuitionChargeStatus.DUE) throw new BusinessException("TUITION_CHARGE_NOT_DUE","Only a due tuition charge can use credit.");
        Integer root=student.getRootTenantId();
        if (root==null) throw new BusinessException("Student tuition tenant is missing.");
        accounts.ensureAccount(student.getId(),root);
        var account=accounts.lockAccount(student.getId()).orElseThrow();
        if (!Objects.equals(account.getRootTenantId(),root)) throw new BusinessException("Tuition credit tenant mismatch.");
        var portions=TuitionCreditService.allocate(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(root,student.getId()),
                charge.getCurrencyCode(),charge.getTotalAmount());
        for (var p:portions) credits.save(TuitionCreditEntry.builder().rootTenantId(root).studentId(student.getId())
                .chargeId(chargeId).creditEntryId(p.credit().getId()).sourceRevenueId(p.credit().getSourceRevenueId())
                .custodianNodeId(p.credit().getCustodianNodeId()).currencyCode(charge.getCurrencyCode())
                .entryType("CHARGE_APPLICATION").amount(p.amount().negate()).actorUserId(actor.getId()).build());
        credits.flush();
        var invoice=registrations.confirmChargePaymentCredit(charge,actor.getId())
                .orElseThrow(() -> new BusinessException("TUITION_REGISTRATION_NOT_PAYABLE","The registration is no longer awaiting payment."));
        charge.setStatus(TuitionChargeStatus.PAID);
        charge.setInvoiceId(invoice.getId());
        charge.setPaidAt(LocalDateTime.now());
        charges.save(charge);
        return new Result(chargeId,invoice.getId(),"PAID");
    }
}
