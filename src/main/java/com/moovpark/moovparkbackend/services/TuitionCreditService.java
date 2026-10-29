package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.TuitionCreditEntry;
import com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service @RequiredArgsConstructor
public class TuitionCreditService {
    private final TuitionCreditEntryRepository entries;

    /** Called in the same transaction as the exit and its source revenue disposition. */
    @Transactional
    public void issueExit(Integer root,Integer student,Integer exit,String currency,BigDecimal amount,
                          List<RevenueLedgerService.CreditFunding> funding,Integer actor) {
        BigDecimal total=funding.stream().map(RevenueLedgerService.CreditFunding::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
        if (currency==null || total.compareTo(amount)!=0 || funding.stream().anyMatch(f -> f.amount().signum()<=0)) {
            throw new BusinessException("TUITION_CREDIT_FUNDING_MISMATCH","The tuition credit must equal its original funding.");
        }
        for (var f:funding) entries.save(TuitionCreditEntry.builder().rootTenantId(root).studentId(student)
                .exitId(exit).sourceRevenueId(f.sourceRevenueId()).custodianNodeId(f.custodianNodeId())
                .currencyCode(currency).entryType("EXIT_CREDIT").amount(f.amount()).actorUserId(actor).build());
    }

    public record Portion(TuitionCreditEntry credit,BigDecimal amount) {}

    /** FIFO by credit issuance; applications consume a specific issuance without changing it. */
    public static List<Portion> allocate(List<TuitionCreditEntry> ledger,String currency,BigDecimal amount) {
        return allocate(ledger,currency,amount,Map.of());
    }

    /**
     * Same FIFO rule, but credit already reserved by an ACTIVE online hold is not spendable.
     * Without {@code held} a pending gateway checkout could be paid again by staff at the counter.
     */
    public static List<Portion> allocate(List<TuitionCreditEntry> ledger,String currency,BigDecimal amount,
                                         Map<Integer,BigDecimal> held) {
        if (amount==null || amount.signum()<=0 || currency==null
                || EnrollmentExitPolicy.roundMoney(amount,currency).compareTo(amount)!=0) {
            throw new BusinessException("TUITION_CREDIT_AMOUNT","Use a positive tuition amount in the currency's smallest unit.");
        }
        Map<Integer,BigDecimal> spent=new HashMap<>();
        for (var e:ledger) if (e.getAmount().signum()<0) spent.merge(e.getCreditEntryId(),e.getAmount().negate(),BigDecimal::add);
        List<Portion> result=new ArrayList<>();
        BigDecimal remaining=amount;
        for (var e:ledger) {
            if (e.getAmount().signum()<=0 || !currency.equals(e.getCurrencyCode())) continue;
            BigDecimal applied=spent.getOrDefault(e.getId(),BigDecimal.ZERO);
            BigDecimal reserved=held.getOrDefault(e.getId(),BigDecimal.ZERO);
            BigDecimal available=e.getAmount().subtract(applied).subtract(reserved);
            if (available.signum()<0) throw new BusinessException("TUITION_CREDIT_INCONSISTENT","Credit history needs reconciliation.");
            BigDecimal part=remaining.min(available);
            if (part.signum()>0) result.add(new Portion(e,part));
            remaining=remaining.subtract(part);
            if (remaining.signum()==0) return List.copyOf(result);
        }
        throw new BusinessException("TUITION_CREDIT_INSUFFICIENT","There is not enough tuition credit in this currency to pay the entire charge.");
    }
}
