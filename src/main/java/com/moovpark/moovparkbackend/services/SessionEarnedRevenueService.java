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

    /** Một dòng theo lớp trong báo cáo cả đơn vị; chỉ lớp có biến động trong kỳ mới được liệt kê. */
    public record ClassRow(Integer classId,String className,List<CurrencyAmount> amounts,int chargedSessionChange) {}
    public record TenantReport(LocalDate from,LocalDate to,String basis,List<CurrencyAmount> amounts,
                               int chargedSessionChange,int freeSessionChange,int unresolvedSessionsAtStart,
                               int unresolvedSessionsAtEnd,boolean complete,List<ClassRow> classes) {}

    /** Cộng dồn một nhóm học viên: số tiền theo tiền tệ + số buổi đổi trong kỳ, KHÔNG quy đổi tiền tệ. */
    private static final class Totals {
        final TreeMap<String,BigDecimal> amounts=new TreeMap<>();
        int charged,free,unresolvedStart,unresolvedEnd;

        void add(Totals other) {
            other.amounts.forEach((currency,amount) -> amounts.merge(currency,amount,BigDecimal::add));
            charged+=other.charged;free+=other.free;unresolvedStart+=other.unresolvedStart;unresolvedEnd+=other.unresolvedEnd;
        }

        List<CurrencyAmount> list() {
            return amounts.entrySet().stream().filter(entry -> entry.getValue().signum()!=0)
                    .map(entry -> new CurrencyAmount(entry.getKey(),entry.getValue())).toList();
        }
    }

    /**
     * Phần thay đổi của doanh thu "đã học" giữa đầu và cuối kỳ cho các dòng sổ buổi của MỘT lớp.
     * WHY lấy hiệu hai lần replay thay vì cộng buổi trong kỳ: sổ buổi có điều chỉnh/hoàn buổi sau này; replay FIFO toàn
     * bộ lịch sử tới mỗi mốc mới cho giá đúng của từng buổi (lô nào trả bao nhiêu), không đoán lại từ ngày học.
     */
    private static Totals earnedChange(List<SessionLedgerEntry> classRows,java.time.LocalDateTime start,java.time.LocalDateTime until) {
        var byStudent=new LinkedHashMap<Integer,List<SessionLedgerEntry>>();
        for (var row:classRows) if (row.getCreatedAt().isBefore(until))
            byStudent.computeIfAbsent(row.getStudentId(),ignored -> new ArrayList<>()).add(row);
        var totals=new Totals();
        for (var history:byStudent.values()) {
            var before=SessionLotAccounting.earned(history.stream().filter(row -> row.getCreatedAt().isBefore(start)).toList());
            var after=SessionLotAccounting.earned(history);
            before.amounts().forEach((currency,amount) -> totals.amounts.merge(currency,amount.negate(),BigDecimal::add));
            after.amounts().forEach((currency,amount) -> totals.amounts.merge(currency,amount,BigDecimal::add));
            totals.charged+=after.chargedSessions()-before.chargedSessions();
            totals.free+=after.freeSessions()-before.freeSessions();
            totals.unresolvedStart+=before.unresolvedSessions();totals.unresolvedEnd+=after.unresolvedSessions();
        }
        return totals;
    }

    private static void requireRange(LocalDate from,LocalDate to) {
        if (from==null || to==null || from.isAfter(to) || to.equals(LocalDate.MAX))
            throw new BusinessException("REVENUE_DATE_RANGE_INVALID","Use an ordered inclusive date range.");
    }

    private com.moovpark.moovparkbackend.services.CallerContext financeContext(User caller) {
        var context=callers.resolve(caller);
        if (!context.persona().isTenant() || !context.isOwner() && context.role()!=StaffRole.ACCOUNTANT)
            throw new ForbiddenException("A finance reporting account is required.");
        return context;
    }

    @Transactional(readOnly=true)
    public Report report(Integer classId,LocalDate from,LocalDate to,User caller) {
        requireRange(from,to);
        var context=financeContext(caller);
        var clazz=classes.findById(classId).orElseThrow(() -> new ResourceNotFoundException("Class not found."));
        if (clazz.getPartnerId()<=0) throw new ResourceNotFoundException("Class seller not found.");
        callers.requireNodeInScope(context,clazz.getPartnerId());
        var start=from.atStartOfDay();var until=to.plusDays(1).atStartOfDay();
        var totals=earnedChange(ledger.classHistoryBefore(classId,until),start,until);
        return new Report(classId,from,to,"POSTED_SESSION_VALUE",totals.list(),totals.charged,totals.free,
                totals.unresolvedStart,totals.unresolvedEnd,totals.unresolvedStart==0 && totals.unresolvedEnd==0);
    }

    /**
     * Doanh thu ĐÃ HỌC (UAT 6.4.5) của mọi lớp trong phạm vi người gọi: root thấy cả cây, chi nhánh chỉ thấy chính nó.
     * Cùng nguồn và cùng cách tính với {@link #report}, nên số cả đơn vị luôn bằng tổng các lớp.
     */
    @Transactional(readOnly=true)
    public TenantReport tenantReport(LocalDate from,LocalDate to,User caller) {
        requireRange(from,to);
        var context=financeContext(caller);
        var nodeIds=new ArrayList<Integer>();
        nodeIds.add(context.partnerId());
        nodeIds.addAll(context.visibleBranchIds());
        var scoped=classes.findByPartnerIdIn(nodeIds).stream().filter(c -> c.getPartnerId()>0).toList();
        var start=from.atStartOfDay();var until=to.plusDays(1).atStartOfDay();
        var rowsByClass=new HashMap<Integer,List<SessionLedgerEntry>>();
        if (!scoped.isEmpty())
            for (var row:ledger.classesHistoryBefore(scoped.stream().map(c -> c.getId()).toList(),until))
                rowsByClass.computeIfAbsent(row.getClassId(),ignored -> new ArrayList<>()).add(row);
        var all=new Totals();
        var rows=new ArrayList<ClassRow>();
        for (var clazz:scoped) {
            var totals=earnedChange(rowsByClass.getOrDefault(clazz.getId(),List.of()),start,until);
            all.add(totals);
            if (!totals.list().isEmpty() || totals.charged!=0)
                rows.add(new ClassRow(clazz.getId(),clazz.getClassName(),totals.list(),totals.charged));
        }
        rows.sort(Comparator.comparing(ClassRow::className,Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return new TenantReport(from,to,"POSTED_SESSION_VALUE",all.list(),all.charged,all.free,all.unresolvedStart,
                all.unresolvedEnd,all.unresolvedStart==0 && all.unresolvedEnd==0,rows);
    }
}
