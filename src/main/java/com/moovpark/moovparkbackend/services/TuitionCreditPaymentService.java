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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import jakarta.validation.constraints.*;

/** Full-charge settlement; mixed manual payments collect the entire remainder atomically. */
@Service @RequiredArgsConstructor
public class TuitionCreditPaymentService {
    private final CallerContextService callers;
    private final GuardianAccessService guardians;
    private final FinanceSettingsService finance;
    private final TuitionChargeRepository charges;
    private final TuitionCreditAccountRepository accounts;
    private final TuitionCreditEntryRepository credits;
    private final RegistrationService registrations;
    private final BankAccountService banks;
    private final InvoiceRepository invoices;
    private final TuitionCreditHoldService holds;
    private final RegistrationPaymentCleanup paymentCleanup;

    public record Result(Integer chargeId,Integer invoiceId,String status) {}
    /** What staff may pay with credit for one registration: the DUE charge and the student's balance in its currency. */
    public record Quote(Integer chargeId,Integer studentId,BigDecimal amount,String currencyCode,BigDecimal availableCredit) {}
    public record MixedResult(Integer chargeId,Integer invoiceId,String status,BigDecimal creditAmount,
                              BigDecimal collectedAmount,String currencyCode) {}
    public record MixedRequest(@NotNull @DecimalMin(value="0",inclusive=false) @Digits(integer=16,fraction=2) BigDecimal creditAmount,
                               @NotNull @DecimalMin(value="0",inclusive=false) @Digits(integer=16,fraction=2) BigDecimal collectedAmount,
                               @NotNull InvoicePaymentMethod paymentMethod,@Min(0) Integer bankAccountIndex,
                               @Size(max=200) String paymentReference) {}

    @Transactional
    public MixedResult payMixed(Integer chargeId,MixedRequest request,User actor) {
        var charge=charges.findByIdForUpdate(chargeId).orElseThrow(() -> new ResourceNotFoundException("Tuition charge not found."));
        var ctx=callers.resolve(actor);
        if (!ctx.persona().isTenant()) throw new ForbiddenException("Only tenant staff can confirm a mixed payment.");
        var student=callers.requireStudent(ctx,charge.getStudentId());
        callers.requireNodeInScope(ctx,charge.getPartnerId());
        finance.assertCanConfirmPayments(actor);
        validateMixed(charge,request);
        String hash=mixedHash(chargeId,ctx.partnerId(),request);
        if (charge.getStatus()==TuitionChargeStatus.PAID) {
            var invoice=invoices.findById(charge.getInvoiceId()).orElseThrow(() -> new BusinessException("Paid tuition receipt is missing."));
            if (!hash.equals(invoice.getTuitionCreditPaymentHash()))
                throw new BusinessException("TUITION_MIXED_PAYMENT_MISMATCH","This charge was settled with different payment evidence.");
            return new MixedResult(chargeId,invoice.getId(),"PAID",invoice.getTuitionCreditAmount(),
                    invoice.getAmount().subtract(invoice.getTuitionCreditAmount()),charge.getCurrencyCode());
        }
        if (charge.getStatus()!=TuitionChargeStatus.DUE) throw new BusinessException("TUITION_CHARGE_NOT_DUE","Only a due tuition charge can use credit.");
        // A pending online link for THIS charge must not block the counter. Cancel it before checking
        // availability so its hold is released in the same transaction (P1-6).
        paymentCleanup.cancelPendingIntentsForCharge(chargeId);
        BankAccount snapshot=null;
        String reference=reference(request);
        if (request.paymentMethod()==InvoicePaymentMethod.BANK_TRANSFER) {
            var bank=banks.listActiveForPayment(ctx.partnerId()).stream().filter(b -> b.index()==request.bankAccountIndex())
                    .findFirst().orElseThrow(() -> new BusinessException("TUITION_BANK_INVALID","The receiving bank account is not active."));
            snapshot=new BankAccount(bank.bankAccountNumber(),bank.bankName(),bank.accountHolder(),bank.qrCodeUrl(),true,bank.bankBin(),bank.id());
        }
        Integer custodian=banks.resolveManualCustodianId(ctx.partnerId(),request.paymentMethod());
        if (custodian==null) throw new BusinessException("TUITION_COLLECTOR_MISSING","The collecting node is missing.");
        if (request.paymentMethod()==InvoicePaymentMethod.BANK_TRANSFER
                && invoices.existsByCustodianNodeIdAndPaymentMethodAndPaymentReferenceAndTuitionCreditPaymentHashIsNotNull(custodian,request.paymentMethod(),reference))
            throw new BusinessException("TUITION_PAYMENT_REFERENCE_USED","This bank reference has already settled a mixed tuition payment.");
        applyCredit(charge,student,request.creditAmount(),actor);
        var invoice=registrations.confirmChargePaymentMixed(charge,actor.getId(),new RegistrationService.MixedCreditEvidence(
                request.creditAmount(),hash,request.paymentMethod(),custodian,snapshot,reference,null))
                .orElseThrow(() -> new BusinessException("TUITION_REGISTRATION_NOT_PAYABLE","The registration is no longer awaiting payment."));
        markPaid(charge,invoice);
        return new MixedResult(chargeId,invoice.getId(),"PAID",request.creditAmount(),request.collectedAmount(),charge.getCurrencyCode());
    }

    private static void validateMixed(TuitionCharge charge,MixedRequest request) {
        if (request==null || !validMoney(request.creditAmount(),charge.getCurrencyCode())
                || !validMoney(request.collectedAmount(),charge.getCurrencyCode())
                || charge.getTotalAmount()==null || request.creditAmount().add(request.collectedAmount()).compareTo(charge.getTotalAmount())!=0)
            throw new BusinessException("TUITION_MIXED_AMOUNT","Credit plus collected money must exactly equal the charge in its currency.");
        if (request.paymentMethod()==null || !request.paymentMethod().isManual())
            throw new BusinessException("TUITION_MANUAL_PAYMENT_REQUIRED","Confirm cash or bank transfer for the remainder.");
        if (reference(request)!=null && reference(request).length()>200 || request.bankAccountIndex()!=null && request.bankAccountIndex()<0)
            throw new BusinessException("TUITION_PAYMENT_EVIDENCE_INVALID","Use a valid bank index and a reference of at most 200 characters.");
        if (request.paymentMethod()==InvoicePaymentMethod.BANK_TRANSFER && (request.bankAccountIndex()==null || reference(request)==null))
            throw new BusinessException("TUITION_BANK_EVIDENCE_REQUIRED","Choose the receiving bank account and enter its transfer reference.");
        if (request.paymentMethod()==InvoicePaymentMethod.CASH && request.bankAccountIndex()!=null)
            throw new BusinessException("TUITION_PAYMENT_EVIDENCE_INVALID","Cash receipts do not use a receiving bank account.");
    }

    static boolean validMoney(BigDecimal amount,String currency) {
        return amount!=null && currency!=null && amount.signum()>0 && amount.precision()-amount.scale()<=16
                && EnrollmentExitPolicy.roundMoney(amount,currency).compareTo(amount)==0;
    }

    private static String reference(MixedRequest request) {
        return request.paymentReference()==null || request.paymentReference().isBlank()?null:request.paymentReference().trim();
    }

    private static String mixedHash(Integer charge,Integer collector,MixedRequest request) {
        String reference=reference(request);
        String text=charge+"|"+collector+"|"+request.creditAmount().stripTrailingZeros().toPlainString()+"|"
                +request.collectedAmount().stripTrailingZeros().toPlainString()+"|"+request.paymentMethod()+"|"
                +request.bankAccountIndex()+"|"+(reference==null?"-1:":reference.length()+":"+reference);
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
        catch (java.security.NoSuchAlgorithmException impossible) {throw new IllegalStateException(impossible);}
    }

    /** Read-only; same scope and financial permission as {@link #pay}. No credit is reserved or spent. */
    @Transactional(readOnly=true)
    public Quote quote(Integer registrationRequestId,User actor) {
        var charge=charges.findByRegistrationRequestIdAndStatus(registrationRequestId,TuitionChargeStatus.DUE)
                .orElseThrow(() -> new BusinessException("TUITION_CHARGE_NOT_DUE","Only a due tuition charge can use credit."));
        var ctx=callers.resolve(actor);
        var student=callers.requireStudent(ctx,charge.getStudentId());
        callers.requireNodeInScope(ctx,charge.getPartnerId());
        finance.assertCanConfirmPayments(actor);
        BigDecimal available=BigDecimal.ZERO;
        for (var entry:credits.findByRootTenantIdAndStudentIdOrderByIdAsc(student.getRootTenantId(),student.getId())) {
            if (Objects.equals(entry.getCurrencyCode(),charge.getCurrencyCode())) available=available.add(entry.getAmount());
        }
        // A pending online checkout reserves credit, but a counter payment cancels that checkout first,
        // so its hold on this charge must not reduce the quote (P1-6).
        for (var reserved:holds.activeHeldByCreditEntryExcludingCharge(student.getRootTenantId(),student.getId(),
                charge.getCurrencyCode(),charge.getId()).values())
            available=available.subtract(reserved);
        return new Quote(charge.getId(),student.getId(),charge.getTotalAmount(),charge.getCurrencyCode(),available);
    }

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
        paymentCleanup.cancelPendingIntentsForCharge(chargeId);
        applyCredit(charge,student,charge.getTotalAmount(),actor);
        var invoice=registrations.confirmChargePaymentCredit(charge,actor.getId())
                .orElseThrow(() -> new BusinessException("TUITION_REGISTRATION_NOT_PAYABLE","The registration is no longer awaiting payment."));
        return markPaid(charge,invoice);
    }

    private void applyCredit(TuitionCharge charge,Student student,BigDecimal amount,User actor) {
        Integer root=student.getRootTenantId();
        if (root==null) throw new BusinessException("Student tuition tenant is missing.");
        accounts.ensureAccount(student.getId(),root);
        var account=accounts.lockAccount(student.getId()).orElseThrow();
        if (!Objects.equals(account.getRootTenantId(),root)) throw new BusinessException("Tuition credit tenant mismatch.");
        var portions=TuitionCreditService.allocate(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(root,student.getId()),
                charge.getCurrencyCode(),amount,holds.activeHeldByCreditEntry(root,student.getId(),charge.getCurrencyCode()));
        for (var p:portions) credits.save(TuitionCreditEntry.builder().rootTenantId(root).studentId(student.getId())
                .chargeId(charge.getId()).creditEntryId(p.credit().getId()).sourceRevenueId(p.credit().getSourceRevenueId())
                .custodianNodeId(p.credit().getCustodianNodeId()).currencyCode(charge.getCurrencyCode())
                .entryType("CHARGE_APPLICATION").amount(p.amount().negate()).actorUserId(actor.getId()).build());
        credits.flush();
    }

    private Result markPaid(TuitionCharge charge,Invoice invoice) {
        charge.setStatus(TuitionChargeStatus.PAID);
        charge.setInvoiceId(invoice.getId());
        charge.setPaidAt(LocalDateTime.now());
        charges.save(charge);
        return new Result(charge.getId(),invoice.getId(),"PAID");
    }
}
