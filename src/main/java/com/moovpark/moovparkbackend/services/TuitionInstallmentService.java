package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionChargeAllocation;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class TuitionInstallmentService {
    private final TuitionChargeRepository charges;
    private final TuitionChargeAllocationRepository allocations;
    private final InvoiceRepository invoices;

    public record Result(Integer chargeId,Integer invoiceId,BigDecimal totalAmount,BigDecimal collectedAmount,
                         BigDecimal paidAmount,BigDecimal outstandingAmount,String currencyCode,
                         TuitionChargeStatus status) {}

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
            charges.save(charge);
        }
        return result(charge,invoiceId,amount,newPaid);
    }

    private Result result(TuitionCharge charge,Integer invoiceId,BigDecimal collected,BigDecimal paid) {
        return new Result(charge.getId(),invoiceId,charge.getTotalAmount(),collected,paid,charge.getTotalAmount().subtract(paid),
                charge.getCurrencyCode(),charge.getStatus());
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
