package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionChargeAllocation;
import com.moovpark.moovparkbackend.models.TuitionInstallmentPlan;
import com.moovpark.moovparkbackend.models.TuitionInstallmentPeriod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository;
import com.moovpark.moovparkbackend.repositories.TuitionInstallmentPlanRepository;
import com.moovpark.moovparkbackend.repositories.TuitionInstallmentPeriodRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TuitionInstallmentService {
    private final TuitionChargeRepository charges;
    private final TuitionChargeAllocationRepository allocations;
    private final InvoiceRepository invoices;
    private final TuitionInstallmentPlanRepository plans;
    private final TuitionInstallmentPeriodRepository periods;
    private final com.moovpark.moovparkbackend.services.RegistrationService registrations;

    @org.springframework.beans.factory.annotation.Value("${app.tuition-installments.enabled:false}")
    private boolean enabled;

    public record Result(Integer chargeId,Integer invoiceId,BigDecimal totalAmount,BigDecimal collectedAmount,
                         BigDecimal paidAmount,BigDecimal outstandingAmount,String currencyCode,
                         TuitionChargeStatus status, boolean overdue, long overdueDays, LocalDate nextDueDate) {}

    public record PlanPeriod(Integer seq, LocalDate dueDate, BigDecimal amount, BigDecimal paidAmount,
                             boolean overdue, long overdueDays, String status) {}

    public record PlanView(Long planId, Integer chargeId, Integer periodsCount, BigDecimal totalAmount,
                           String currencyCode, BigDecimal paidAmount, BigDecimal outstandingAmount,
                           List<PlanPeriod> periods) {}

    @Transactional
    public Result allocate(Integer chargeId,Integer invoiceId,BigDecimal amount,String idempotencyKey,
                           String requestHash,Integer actorUserId) {
        return allocateInternal(chargeId,invoiceId,amount,idempotencyKey,requestHash,actorUserId,true);
    }

    /** The collection service already checked replay before creating a new receipt; do not query it twice (P2-10). */
    @Transactional
    public Result allocateNew(Integer chargeId,Integer invoiceId,BigDecimal amount,String idempotencyKey,
                              String requestHash,Integer actorUserId) {
        return allocateInternal(chargeId,invoiceId,amount,idempotencyKey,requestHash,actorUserId,false);
    }

    private Result allocateInternal(Integer chargeId,Integer invoiceId,BigDecimal amount,String idempotencyKey,
                                    String requestHash,Integer actorUserId,boolean checkReplay) {
        TuitionCharge charge=charges.findByIdForUpdate(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND","Tuition charge does not exist."));
        var replay=checkReplay?allocations.findByChargeIdAndIdempotencyKey(chargeId,idempotencyKey):java.util.Optional.<TuitionChargeAllocation>empty();
        if(replay.isPresent()) {
            var old=replay.get();
            if(!old.getInvoiceId().equals(invoiceId) || amount==null || old.getAmount().compareTo(amount)!=0
                    || !old.getRequestHash().equals(requestHash))
                throw new BusinessException("TUITION_INSTALLMENT_REQUEST_CHANGED","The installment request changed.");
            return result(charge,old.getInvoiceId(),old.getAmount(),allocations.allocatedAmount(chargeId));
        }
        if(charge.getStatus()!=TuitionChargeStatus.DUE)
            throw new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_DUE","Tuition charge is not due.");
        BigDecimal paid=allocations.allocatedAmount(chargeId);
        BigDecimal outstanding=charge.getTotalAmount().subtract(paid);
        if(!validAmount(amount,charge.getCurrencyCode()) || amount.compareTo(outstanding)>0)
            throw new BusinessException("TUITION_INSTALLMENT_AMOUNT_INVALID","Use a positive amount not above the outstanding debt.");
        Invoice invoice=invoices.findById(invoiceId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_RECEIPT_INVALID","Confirmed receipt does not exist."));
        if(!validReceipt(invoice,charge,amount))
            throw new BusinessException("TUITION_INSTALLMENT_RECEIPT_INVALID","Receipt does not match the tuition charge.");
        allocations.save(TuitionChargeAllocation.builder().chargeId(chargeId).invoiceId(invoiceId).amount(amount)
                .currencyCode(charge.getCurrencyCode()).idempotencyKey(idempotencyKey).requestHash(requestHash)
                .createdBy(actorUserId).build());
        BigDecimal newPaid=paid.add(amount);
        if(newPaid.compareTo(charge.getTotalAmount())==0) {
            charge.setStatus(TuitionChargeStatus.PAID);
            charge.setPaidAt(LocalDateTime.now());
            charge.setInvoiceId(invoiceId);
            charges.save(charge);
            registrations.finalizeInstallmentPayoff(chargeId, invoiceId);
        }
        return result(charge,invoiceId,amount,newPaid);
    }

    @Transactional
    public PlanView createPlan(Integer chargeId, int periodsCount, LocalDate firstDueDate,
                               Integer intervalDays, Integer actorUserId) {
        assertEnabled();
        TuitionCharge charge = charges.findByIdForUpdate(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND","Tuition charge does not exist."));
        if (charge.getStatus() != TuitionChargeStatus.DUE) {
            throw new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_DUE","Only a DUE charge can be split into installments.");
        }
        if (periodsCount < 2 || periodsCount > 36) {
            throw new BusinessException("TUITION_INSTALLMENT_PERIODS_INVALID","Use between 2 and 36 periods.");
        }
        if (firstDueDate == null) firstDueDate = charge.getDueDate() == null ? LocalDate.now() : charge.getDueDate();
        int step = intervalDays == null || intervalDays < 1 ? 30 : intervalDays;
        if (plans.findByChargeId(chargeId).isPresent()) {
            throw new BusinessException("TUITION_INSTALLMENT_PLAN_EXISTS","This charge already has an installment plan.");
        }
        TuitionInstallmentPlan plan = new TuitionInstallmentPlan();
        plan.setChargeId(chargeId);
        plan.setPeriodsCount(periodsCount);
        plan.setTotalAmount(charge.getTotalAmount());
        plan.setCurrencyCode(charge.getCurrencyCode());
        plan.setCreatedBy(actorUserId);
        plan = plans.save(plan);
        // Split evenly at the currency precision; the final period takes the remainder.
        java.math.RoundingMode rounding = "VND".equalsIgnoreCase(charge.getCurrencyCode())
                ? java.math.RoundingMode.DOWN : java.math.RoundingMode.HALF_UP;
        int scale = "VND".equalsIgnoreCase(charge.getCurrencyCode()) ? 0 : 2;
        BigDecimal base = charge.getTotalAmount().divide(BigDecimal.valueOf(periodsCount), scale, rounding);
        BigDecimal allocated = base.multiply(BigDecimal.valueOf(periodsCount - 1L));
        for (int i = 1; i <= periodsCount; i++) {
            TuitionInstallmentPeriod period = new TuitionInstallmentPeriod();
            period.setPlanId(plan.getId());
            period.setSeq(i);
            period.setDueDate(firstDueDate.plusDays((long) step * (i - 1)));
            period.setAmount(i == periodsCount ? charge.getTotalAmount().subtract(allocated) : base);
            periods.save(period);
        }
        return planView(plan, charge);
    }

    @Transactional(readOnly = true, noRollbackFor = BusinessException.class)
    public PlanView plan(Integer chargeId) {
        assertEnabled();
        TuitionInstallmentPlan plan = plans.findByChargeId(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_PLAN_NOT_FOUND","No installment plan for this charge."));
        TuitionCharge charge = charges.findById(chargeId)
                .orElseThrow(() -> new BusinessException("TUITION_INSTALLMENT_CHARGE_NOT_FOUND","Tuition charge does not exist."));
        return planView(plan, charge);
    }

    private PlanView planView(TuitionInstallmentPlan plan, TuitionCharge charge) {
        BigDecimal paid = allocations.allocatedAmount(charge.getId());
        BigDecimal remaining = paid;
        LocalDate today = LocalDate.now();
        List<PlanPeriod> rows = new ArrayList<>();
        for (TuitionInstallmentPeriod p : periods.findByPlanIdOrderBySeqAsc(plan.getId())) {
            BigDecimal applied = remaining.min(p.getAmount());
            remaining = remaining.subtract(applied);
            boolean overdue = p.getDueDate().isBefore(today) && applied.compareTo(p.getAmount()) < 0;
            rows.add(new PlanPeriod(p.getSeq(), p.getDueDate(), p.getAmount(), applied, overdue,
                    overdue ? ChronoUnit.DAYS.between(p.getDueDate(), today) : 0,
                    applied.compareTo(p.getAmount()) >= 0 ? "PAID" : overdue ? "OVERDUE" : "DUE"));
        }
        return new PlanView(plan.getId(), charge.getId(), plan.getPeriodsCount(), plan.getTotalAmount(),
                plan.getCurrencyCode(), paid, plan.getTotalAmount().subtract(paid), rows);
    }

    private Result result(TuitionCharge charge,Integer invoiceId,BigDecimal collected,BigDecimal paid) {
        LocalDate today = LocalDate.now();
        boolean overdue = charge.getStatus() == TuitionChargeStatus.DUE
                && charge.getDueDate() != null && charge.getDueDate().isBefore(today);
        long overdueDays = overdue ? ChronoUnit.DAYS.between(charge.getDueDate(), today) : 0;
        return new Result(charge.getId(),invoiceId,charge.getTotalAmount(),collected,paid,
                charge.getTotalAmount().subtract(paid),charge.getCurrencyCode(),charge.getStatus(),
                overdue, overdueDays, nextDueDate(charge.getId(), today));
    }

    private void assertEnabled() {
        if (!enabled) throw new BusinessException("TUITION_INSTALLMENTS_DISABLED",
                "Installment collection is not enabled for this environment.");
    }

    private LocalDate nextDueDate(Integer chargeId, LocalDate today) {
        return java.util.Optional.ofNullable(plans.findByChargeId(chargeId)).orElse(java.util.Optional.empty())
                .map(plan -> periods.findByPlanIdOrderBySeqAsc(plan.getId()).stream()
                        .map(TuitionInstallmentPeriod::getDueDate)
                        .filter(d -> !d.isBefore(today))
                        .findFirst().orElse(null))
                .orElse(null);
    }

    private boolean validReceipt(Invoice invoice,TuitionCharge charge,BigDecimal amount) {
        return invoice.getStatus()==InvoiceStatus.CONFIRMED
                && charge.getRegistrationRequestId().equals(invoice.getRegistrationRequestId())
                && charge.getPartnerId().equals(invoice.getPartnerId())
                && charge.getCurrencyCode().equals(invoice.getCurrencyCode())
                && amount.compareTo(invoice.getAmount())==0;
    }

    private boolean validAmount(BigDecimal amount,String currency) {
        // One money-precision rule for credit, mixed and installment payments (P2-9).
        return TuitionCreditPaymentService.validMoney(amount,currency);
    }
}
