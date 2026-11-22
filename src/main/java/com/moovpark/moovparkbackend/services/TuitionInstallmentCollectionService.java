package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class TuitionInstallmentCollectionService {
    private final CallerContextService callers;
    private final FinanceSettingsService finance;
    private final TuitionChargeRepository charges;
    private final TuitionChargeAllocationRepository allocations;
    private final InvoiceRepository invoices;
    private final BankAccountService banks;
    private final TuitionInstallmentService installments;

    /**
     * D2: installments are not wired into the other payment paths yet. Keep the whole feature dark until
     * that integration and its UI ship, so no parent can make a partial payment the app cannot settle.
     * Env {@code APP_TUITION_INSTALLMENTS_ENABLED=true} opts in.
     */
    @Value("${app.tuition-installments.enabled:false}")
    private boolean enabled;

    public record Request(
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 16, fraction = 2) BigDecimal amount,
            @NotNull InvoicePaymentMethod paymentMethod,
            @Min(0) Integer bankAccountIndex,
            @Size(max = 200) String paymentReference,
            @NotBlank @Size(max = 100) String idempotencyKey) {}

    @Transactional
    public TuitionInstallmentService.Result collect(Integer chargeId, Request request, User actor) {
        assertEnabled();
        // Check tenant scope from a projection BEFORE locking: locking another tenant's row first
        // leaks existence and holds a foreign lock until rollback (P2-7).
        Object[] scope = charges.findScopeById(chargeId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));
        var ctx = callers.resolve(actor);
        if (!ctx.persona().isTenant()) throw new ForbiddenException("Only tenant staff can record tuition collections.");
        callers.requireStudent(ctx, (Integer) scope[1]);
        callers.requireNodeInScope(ctx, (Integer) scope[0]);
        finance.assertCanConfirmPayments(actor);
        var charge = charges.findByIdForUpdate(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));

        String reference = clean(request.paymentReference());
        validate(request, reference);
        String hash = requestHash(chargeId, ctx.partnerId(), request, reference);
        var replay = allocations.findByChargeIdAndIdempotencyKey(chargeId, request.idempotencyKey());
        if (replay.isPresent()) {
            var old = replay.get();
            if (!old.getRequestHash().equals(hash))
                throw new BusinessException("TUITION_INSTALLMENT_REQUEST_CHANGED", "The installment request changed.");
            return installments.allocate(chargeId, old.getInvoiceId(), old.getAmount(), request.idempotencyKey(), hash, actor.getId());
        }

        BankAccount bankSnapshot = null;
        if (request.paymentMethod() == InvoicePaymentMethod.BANK_TRANSFER) {
            var bank = banks.listActiveForPayment(ctx.partnerId()).stream()
                    .filter(item -> item.index() == request.bankAccountIndex()).findFirst()
                    .orElseThrow(() -> new BusinessException("TUITION_BANK_INVALID", "The receiving bank account is not active."));
            bankSnapshot = new BankAccount(bank.bankAccountNumber(), bank.bankName(), bank.accountHolder(),
                    bank.qrCodeUrl(), true, bank.bankBin(), bank.id());
        }
        Integer custodian = banks.resolveManualCustodianId(ctx.partnerId(), request.paymentMethod());
        if (custodian == null) throw new BusinessException("TUITION_COLLECTOR_MISSING", "The collecting node is missing.");
        if (reference != null && invoices.existsByCustodianNodeIdAndPaymentMethodAndPaymentReference(
                custodian, request.paymentMethod(), reference))
            throw new BusinessException("TUITION_PAYMENT_REFERENCE_USED", "This payment reference has already been used.");

        LocalDateTime now = LocalDateTime.now();
        Invoice invoice = invoices.save(Invoice.builder()
                .registrationRequestId(charge.getRegistrationRequestId())
                .partnerId(charge.getPartnerId()).custodianNodeId(custodian)
                .installmentChargeId(chargeId)
                .amount(request.amount()).currencyCode(charge.getCurrencyCode())
                .status(InvoiceStatus.CONFIRMED).paymentMethod(request.paymentMethod())
                .paymentReference(reference).bankInfoSnapshot(bankSnapshot)
                .createdAt(now).confirmedAt(now).confirmedBy(actor.getId())
                .note("Tuition installment collection for charge #" + chargeId).build());
        return installments.allocateNew(chargeId, invoice.getId(), request.amount(), request.idempotencyKey(), hash, actor.getId());
    }

    @Transactional(readOnly = true)
    public TuitionInstallmentService.Result balance(Integer chargeId, User actor) {
        assertEnabled();
        Object[] scope = charges.findScopeById(chargeId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));
        var ctx = callers.resolve(actor);
        if (!ctx.persona().isTenant()) throw new ForbiddenException("Only tenant staff can view tuition debt.");
        callers.requireStudent(ctx, (Integer) scope[1]);
        callers.requireNodeInScope(ctx, (Integer) scope[0]);
        finance.assertCanConfirmPayments(actor);
        var charge = charges.findById(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));
        BigDecimal paid = allocations.allocatedAmount(chargeId);
        var today = java.time.LocalDate.now();
        boolean overdue = charge.getStatus() == com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus.DUE
                && charge.getDueDate() != null && charge.getDueDate().isBefore(today);
        long overdueDays = overdue ? java.time.temporal.ChronoUnit.DAYS.between(charge.getDueDate(), today) : 0;
        java.time.LocalDate nextDue = charge.getStatus() == com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus.DUE
                ? charge.getDueDate() : null;
        try {
            var plan = installments.plan(chargeId);
            var overduePeriod = plan.periods().stream().filter(TuitionInstallmentService.PlanPeriod::overdue).findFirst();
            var nextPeriod = plan.periods().stream().filter(p -> !"PAID".equals(p.status())).findFirst();
            if (overduePeriod.isPresent()) {
                overdue = true;
                overdueDays = Math.max(overdueDays, overduePeriod.get().overdueDays());
            }
            if (nextPeriod.isPresent()) nextDue = nextPeriod.get().dueDate();
        } catch (BusinessException ignored) {
            // no plan configured yet — the charge-level due date remains the source.
        }
        return new TuitionInstallmentService.Result(chargeId, null, charge.getTotalAmount(), BigDecimal.ZERO, paid,
                charge.getTotalAmount().subtract(paid), charge.getCurrencyCode(), charge.getStatus(),
                overdue, overdueDays, nextDue);
    }

    @Transactional(readOnly = true)
    public TuitionInstallmentService.Result balanceForRegistration(Integer registrationId, User actor) {
        var charge = charges.findFirstByRegistrationRequestIdOrderByCreatedAtDesc(registrationId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));
        return balance(charge.getId(), actor);
    }

    /** TC-E-09: plan creation and reading go through the same tenant scope check as collecting. */
    @Transactional
    public TuitionInstallmentService.PlanView createPlan(Integer chargeId, int periods, java.time.LocalDate firstDueDate,
                                                         Integer intervalDays, User actor) {
        assertEnabled();
        requireChargeInScope(chargeId, actor, "Only tenant staff can create installment plans.");
        return installments.createPlan(chargeId, periods, firstDueDate, intervalDays, actor.getId());
    }

    @Transactional(readOnly = true, noRollbackFor = BusinessException.class)
    public TuitionInstallmentService.PlanView plan(Integer chargeId, User actor) {
        assertEnabled();
        requireChargeInScope(chargeId, actor, "Only tenant staff can view installment plans.");
        return installments.plan(chargeId);
    }

    private void requireChargeInScope(Integer chargeId, User actor, String notTenantMessage) {
        Object[] scope = charges.findScopeById(chargeId).stream().findFirst()
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND", "Tuition charge does not exist."));
        var ctx = callers.resolve(actor);
        if (!ctx.persona().isTenant()) throw new ForbiddenException(notTenantMessage);
        callers.requireStudent(ctx, (Integer) scope[1]);
        callers.requireNodeInScope(ctx, (Integer) scope[0]);
    }

    private void assertEnabled() {
        if (!enabled) throw new BusinessException("TUITION_INSTALLMENTS_DISABLED",
                "Installment collection is not enabled for this environment.");
    }

    private static void validate(Request request, String reference) {
        if (request == null || request.paymentMethod() == null || !request.paymentMethod().isManual())
            throw new BusinessException("TUITION_MANUAL_PAYMENT_REQUIRED", "Use cash or bank transfer.");
        if (request.paymentMethod() == InvoicePaymentMethod.BANK_TRANSFER
                && (request.bankAccountIndex() == null || reference == null))
            throw new BusinessException("TUITION_BANK_EVIDENCE_REQUIRED", "Choose the receiving bank account and enter its transfer reference.");
        if (request.paymentMethod() == InvoicePaymentMethod.CASH && request.bankAccountIndex() != null)
            throw new BusinessException("TUITION_PAYMENT_EVIDENCE_INVALID", "Cash receipts do not use a receiving bank account.");
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String requestHash(Integer chargeId, Integer collector, Request request, String reference) {
        String text = chargeId + "|" + collector + "|" + request.amount().stripTrailingZeros().toPlainString() + "|"
                + request.paymentMethod() + "|" + request.bankAccountIndex() + "|"
                + (reference == null ? "-1:" : reference.length() + ":" + reference);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
