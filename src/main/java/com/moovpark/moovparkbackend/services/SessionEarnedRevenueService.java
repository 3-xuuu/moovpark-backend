package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Posted changes in priced charged entitlement, rather than money collected or scheduled-date restatements. */
@Service @RequiredArgsConstructor
public class SessionEarnedRevenueService {
    private final ClassRepository classes;
    private final SessionLedgerRepository ledger;
    private final CallerContextService callers;

    public record CurrencyAmount(String currencyCode,BigDecimal amount) {}
    public record Report(Integer classId,LocalDate from,LocalDate to,String basis,List<CurrencyAmount> amounts,
                         int chargedSessionChange,int freeSessionChange,int unresolvedSessionsAtStart,
                         int unresolvedSessionsAtEnd,boolean complete) {}

    @Transactional(readOnly=true)
    public Report report(Integer classId,LocalDate from,LocalDate to,User caller) {
        if (from==null || to==null || from.isAfter(to) || to.equals(LocalDate.MAX))
            throw new BusinessException("REVENUE_DATE_RANGE_INVALID","Use an ordered inclusive date range.");
        var context=callers.resolve(caller);
        if (!context.persona().isTenant() || !context.isOwner() && context.role()!=StaffRole.ACCOUNTANT)
            throw new ForbiddenException("A finance reporting account is required.");
        var clazz=classes.findById(classId).orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (clazz.getPartnerId()<=0) throw new ResourceNotFoundException("Class seller not found.");
        callers.requireNodeInScope(context,clazz.getPartnerId());
        var start=from.atStartOfDay();var until=to.plusDays(1).atStartOfDay();
        var rows=ledger.classHistoryBefore(classId,until);
        var byStudent=new LinkedHashMap<Integer,List<SessionLedgerEntry>>();
        for (var row:rows) if (row.getCreatedAt().isBefore(until))
            byStudent.computeIfAbsent(row.getStudentId(),ignored -> new ArrayList<>()).add(row);
        var amounts=new TreeMap<String,BigDecimal>();
        int charged=0,free=0,unresolvedStart=0,unresolvedEnd=0;
        for (var history:byStudent.values()) {
            var before=SessionLotAccounting.earned(history.stream().filter(row -> row.getCreatedAt().isBefore(start)).toList());
            var after=SessionLotAccounting.earned(history);
            before.amounts().forEach((currency,amount) -> amounts.merge(currency,amount.negate(),BigDecimal::add));
            after.amounts().forEach((currency,amount) -> amounts.merge(currency,amount,BigDecimal::add));
            charged+=after.chargedSessions()-before.chargedSessions();free+=after.freeSessions()-before.freeSessions();
            unresolvedStart+=before.unresolvedSessions();unresolvedEnd+=after.unresolvedSessions();
        }
        return new Report(classId,from,to,"POSTED_SESSION_VALUE",amounts.entrySet().stream()
                .filter(entry -> entry.getValue().signum()!=0)
                .map(entry -> new CurrencyAmount(entry.getKey(),entry.getValue())).toList(),charged,free,
                unresolvedStart,unresolvedEnd,unresolvedStart==0 && unresolvedEnd==0);
    }
}
