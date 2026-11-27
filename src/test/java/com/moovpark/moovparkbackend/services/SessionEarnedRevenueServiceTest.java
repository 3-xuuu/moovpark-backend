package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SessionEarnedRevenueServiceTest {
    final ClassRepository classes=mock(ClassRepository.class);
    final SessionLedgerRepository ledger=mock(SessionLedgerRepository.class);
    final CallerContextService callers=mock(CallerContextService.class);
    final SessionEarnedRevenueService service=new SessionEarnedRevenueService(classes,ledger,callers);
    final User actor=User.builder().id(9).build();
    final CallerContext owner=new CallerContext(1,1,true,null,null,true,"Center","Center");
    final List<SessionLedgerEntry> rows=new ArrayList<>();
    final LocalDate from=LocalDate.of(2026,9,1),to=LocalDate.of(2026,9,30);
    final ClassEntity clazz=new ClassEntity();
    SessionEarnedRevenueServiceTest() {
        clazz.setId(10);clazz.setPartnerId(1);when(classes.findById(10)).thenReturn(Optional.of(clazz));
        when(callers.resolve(actor)).thenReturn(owner);
        when(ledger.classHistoryBefore(eq(10),any())).thenAnswer(i -> List.copyOf(rows));
    }
    private SessionLedgerEntry lot(int student,Integer key,int count,String amount,String currency,int month,int day) {
        var row=SessionLedgerEntry.builder().id(rows.size()+1).studentId(student).classId(10).moovPassKeyId(key)
                .entryType(LedgerEntryType.PURCHASE).quantity(count).lotAmount(amount==null?null:new BigDecimal(amount))
                .lotCurrency(currency).createdAt(LocalDateTime.of(2026,month,day,12,0)).build();rows.add(row);return row;
    }
    private SessionLedgerEntry movement(int student,Integer key,int count,LedgerEntryType kind,int schedule,int month,int day) {
        var row=SessionLedgerEntry.builder().id(rows.size()+1).studentId(student).classId(10).moovPassKeyId(key)
                .entryType(kind).quantity(count).classScheduleId(schedule).createdAt(LocalDateTime.of(2026,month,day,12,0)).build();
        rows.add(row);return row;
    }
    private SessionEarnedRevenueService.Report report() {return service.report(10,from,to,actor);}
    private BigDecimal amount(SessionEarnedRevenueService.Report report,String currency) {
        return report.amounts().stream().filter(a -> currency.equals(a.currencyCode())).map(SessionEarnedRevenueService.CurrencyAmount::amount)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    @Test void recognizesExactFifoInsteadOfAveragingAndReturnsEveryContractField() {
        lot(5,1,10,"1000000","VND",8,1);lot(5,1,10,"3000000","VND",8,2);
        movement(5,1,-6,LedgerEntryType.CONSUME,11,9,5);var result=report();
        assertThat(result.classId()).isEqualTo(10);assertThat(result.from()).isEqualTo(from);assertThat(result.to()).isEqualTo(to);
        assertThat(result.basis()).isEqualTo("POSTED_SESSION_VALUE");
        assertThat(result.amounts()).singleElement().satisfies(a -> {assertThat(a.currencyCode()).isEqualTo("VND");assertThat(a.amount()).isEqualByComparingTo("600000");});
        assertThat(result.chargedSessionChange()).isEqualTo(6);assertThat(result.freeSessionChange()).isZero();
        assertThat(result.unresolvedSessionsAtStart()).isZero();assertThat(result.unresolvedSessionsAtEnd()).isZero();assertThat(result.complete()).isTrue();
        verify(ledger).classHistoryBefore(10,LocalDateTime.of(2026,10,1,0,0));verify(callers).requireNodeInScope(owner,1);
        assertThat(rows.get(0).getLotAmount()).isEqualByComparingTo("1000000");assertThat(rows.get(2).getQuantity()).isEqualTo(-6);
    }
    @Test void correctionSubtractsOriginalPriceInItsPostingPeriod() {
        lot(5,1,1,"100000","VND",8,1);movement(5,1,-1,LedgerEntryType.CONSUME,11,8,2);
        lot(5,1,1,"300000","VND",9,1);movement(5,1,1,LedgerEntryType.CONSUME_REVERSAL,11,9,2);
        var result=report();assertThat(amount(result,"VND")).isEqualByComparingTo("-100000");
        assertThat(result.chargedSessionChange()).isEqualTo(-1);assertThat(result.complete()).isTrue();
    }
    @Test void giftsAndChargedAbsenceUseActualLotOrder() {
        lot(5,1,2,"0",null,8,1);lot(5,1,2,"100","USD",8,2);
        movement(5,1,-3,LedgerEntryType.ABSENCE_CHARGED,11,9,1);
        var result=report();assertThat(result.chargedSessionChange()).isEqualTo(3);assertThat(result.freeSessionChange()).isEqualTo(2);
        assertThat(amount(result,"USD")).isEqualByComparingTo("50");assertThat(result.complete()).isTrue();
    }
    @Test void cumulativeRoundingAndCurrenciesRemainExactAcrossPostings() {
        lot(5,1,3,"100.00","USD",8,1);lot(6,2,1,"100000","VND",8,2);
        movement(5,1,-1,LedgerEntryType.CONSUME,11,9,1);movement(6,2,-1,LedgerEntryType.CONSUME,11,9,1);
        movement(5,1,-1,LedgerEntryType.CONSUME,12,9,2);movement(5,1,-1,LedgerEntryType.CONSUME,13,9,3);
        var amounts=new ArrayList<BigDecimal>();
        for (int day=1;day<=3;day++) amounts.add(amount(service.report(10,from.withDayOfMonth(day),from.withDayOfMonth(day),actor),"USD"));
        assertThat(amounts).usingElementComparator(BigDecimal::compareTo).containsExactly(new BigDecimal("33.33"),new BigDecimal("33.34"),new BigDecimal("33.33"));
        assertThat(amounts.stream().reduce(BigDecimal.ZERO,BigDecimal::add)).isEqualByComparingTo("100.00");
        assertThat(report().amounts()).extracting(SessionEarnedRevenueService.CurrencyAmount::currencyCode).containsExactly("USD","VND");
        assertThat(amount(report(),"VND")).isEqualByComparingTo("100000");
    }
    @Test void transfersAndForfeitsDoNotRecognizeValueUntilConsumption() {
        lot(5,1,2,"200","USD",8,1);movement(5,1,-2,LedgerEntryType.TRANSFER_OUT,0,9,1);
        var received=lot(5,1,2,"600","USD",9,2);received.setEntryType(LedgerEntryType.TRANSFER_IN);
        movement(5,1,-1,LedgerEntryType.FORFEIT,0,9,3);
        assertThat(report().amounts()).isEmpty();assertThat(report().chargedSessionChange()).isZero();
        movement(5,1,-1,LedgerEntryType.CONSUME,11,9,4);
        assertThat(amount(report(),"USD")).isEqualByComparingTo("300");assertThat(report().chargedSessionChange()).isEqualTo(1);
    }
    @Test void missingPriceAndMissingCardNeverBecomeZeroValuedCompleteRevenue() {
        lot(5,1,2,null,"VND",8,1);movement(5,1,-1,LedgerEntryType.CONSUME,11,9,1);
        lot(6,null,1,"100","USD",8,1);movement(6,null,-1,LedgerEntryType.CONSUME,11,9,1);
        var result=report();assertThat(result.amounts()).isEmpty();assertThat(result.unresolvedSessionsAtEnd()).isEqualTo(2);
        assertThat(result.chargedSessionChange()).isEqualTo(2);assertThat(result.complete()).isFalse();
    }
    @Test void debtRecognizesPriceWhenFundingIsPostedWithoutInventingAnotherChargedSession() {
        movement(5,1,-1,LedgerEntryType.CONSUME,11,8,1);lot(5,1,2,"600000","VND",9,1);
        var result=report();assertThat(amount(result,"VND")).isEqualByComparingTo("300000");
        assertThat(result.chargedSessionChange()).isZero();assertThat(result.unresolvedSessionsAtStart()).isEqualTo(1);
        assertThat(result.unresolvedSessionsAtEnd()).isZero();assertThat(result.complete()).isFalse();
    }
    @Test void orphanReversalAndOtherStudentsNullCardsDoNotCancelAnUnrelatedCharge() {
        movement(5,null,-1,LedgerEntryType.CONSUME,11,9,1);movement(6,null,1,LedgerEntryType.CONSUME_REVERSAL,11,9,2);
        var result=report();assertThat(result.chargedSessionChange()).isEqualTo(1);
        assertThat(result.unresolvedSessionsAtEnd()).isEqualTo(2);assertThat(result.complete()).isFalse();assertThat(result.amounts()).isEmpty();
    }
    @Test void inclusivePeriodUsesFullPastHistoryAndExcludesFuturePostings() {
        lot(5,1,2,"100","USD",8,1);
        movement(5,1,-1,LedgerEntryType.CONSUME,11,9,1).setCreatedAt(from.atStartOfDay());
        movement(5,1,-1,LedgerEntryType.CONSUME,12,9,30).setCreatedAt(to.atTime(23,59,59,999999000));
        movement(5,1,1,LedgerEntryType.CONSUME_REVERSAL,11,10,1).setCreatedAt(to.plusDays(1).atStartOfDay());
        clazz.close();var result=report();assertThat(amount(result,"USD")).isEqualByComparingTo("100");
        assertThat(result.chargedSessionChange()).isEqualTo(2);assertThat(result.complete()).isTrue();
    }
    @Test void emptyAndUnchangedPriorActivityHaveNoInventedAmounts() {
        var empty=report();assertThat(empty.amounts()).isEmpty();assertThat(empty.chargedSessionChange()).isZero();
        assertThat(empty.freeSessionChange()).isZero();assertThat(empty.unresolvedSessionsAtStart()).isZero();
        assertThat(empty.unresolvedSessionsAtEnd()).isZero();assertThat(empty.complete()).isTrue();
        lot(5,1,1,"100","USD",8,1);movement(5,1,-1,LedgerEntryType.CONSUME,11,8,2);
        assertThat(report().amounts()).isEmpty();assertThat(report().chargedSessionChange()).isZero();
    }
    @Test void financeScopeAndRolesRejectBeforeReadingLedger() {
        when(callers.requireNodeInScope(owner,1)).thenThrow(new ForbiddenException("Outside scope"));
        assertThatThrownBy(this::report).isInstanceOf(ForbiddenException.class);verify(ledger,never()).classHistoryBefore(any(),any());
        reset(callers);when(callers.resolve(actor)).thenReturn(new CallerContext(1,1,true,8,StaffRole.RECEPTION,false,"Center","Center"));
        assertThatThrownBy(this::report).isInstanceOf(ForbiddenException.class);verify(ledger,never()).classHistoryBefore(any(),any());
        var parent=mock(CallerContext.class);when(parent.persona()).thenReturn(CallerContext.Persona.PARENT);when(callers.resolve(actor)).thenReturn(parent);
        assertThatThrownBy(this::report).isInstanceOf(ForbiddenException.class);
    }
    @Test void accountantCanReadAndInvalidDatesOrMissingSellerFailClosed() {
        when(callers.resolve(actor)).thenReturn(new CallerContext(1,1,true,8,StaffRole.ACCOUNTANT,false,"Center","Center"));
        assertThat(report().complete()).isTrue();
        assertThatThrownBy(() -> service.report(10,to,from,actor)).isInstanceOf(BusinessException.class).extracting("errorCode").isEqualTo("REVENUE_DATE_RANGE_INVALID");
        assertThatThrownBy(() -> service.report(10,null,to,actor)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.report(10,from,LocalDate.MAX,actor)).isInstanceOf(BusinessException.class);
        clazz.setPartnerId(0);assertThatThrownBy(this::report).isInstanceOf(ResourceNotFoundException.class);
    }

    // ── Báo cáo cả đơn vị (UAT 6.4.5) ──────────────────────────────────────────────
    private ClassEntity otherClass(int id,String name) {
        var c=new ClassEntity();c.setId(id);c.setPartnerId(1);c.setClassName(name);return c;
    }
    private SessionLedgerEntry entry(int cls,int student,Integer key,LedgerEntryType kind,int quantity,String amount,String currency,int month,int day) {
        return SessionLedgerEntry.builder().id(100+cls*10+student).studentId(student).classId(cls).moovPassKeyId(key).entryType(kind)
                .quantity(quantity).lotAmount(amount==null?null:new BigDecimal(amount)).lotCurrency(currency)
                .classScheduleId(kind==LedgerEntryType.CONSUME?cls:null).createdAt(LocalDateTime.of(2026,month,day,12,0)).build();
    }
    @Test void tenantReportSumsEveryClassAndKeepsCurrenciesSeparate() {
        clazz.setClassName("Toán 6");var english=otherClass(11,"Anh văn");
        when(classes.findByPartnerIdIn(any())).thenReturn(List.of(clazz,english));
        // Lớp 10: 10 buổi 1.000.000 VND, học 4 buổi trong kỳ -> 400.000. Lớp 11: 2 buổi 100 USD, học 1 buổi -> 50.
        var ledgerRows=List.of(
                entry(10,5,1,LedgerEntryType.PURCHASE,10,"1000000","VND",8,1),entry(10,5,1,LedgerEntryType.CONSUME,-4,null,null,9,5),
                entry(11,6,2,LedgerEntryType.PURCHASE,2,"100","USD",8,1),entry(11,6,2,LedgerEntryType.CONSUME,-1,null,null,9,6));
        when(ledger.classesHistoryBefore(any(),any())).thenReturn(ledgerRows);

        var result=service.tenantReport(from,to,actor);

        assertThat(result.basis()).isEqualTo("POSTED_SESSION_VALUE");
        assertThat(result.amounts()).extracting(SessionEarnedRevenueService.CurrencyAmount::currencyCode).containsExactly("USD","VND");
        assertThat(result.amounts().stream().filter(a -> a.currencyCode().equals("VND")).findFirst().orElseThrow().amount()).isEqualByComparingTo("400000");
        assertThat(result.amounts().stream().filter(a -> a.currencyCode().equals("USD")).findFirst().orElseThrow().amount()).isEqualByComparingTo("50");
        assertThat(result.chargedSessionChange()).isEqualTo(5);assertThat(result.complete()).isTrue();
        // Mỗi lớp một dòng, xếp theo tên; tổng các dòng bằng số cả đơn vị.
        assertThat(result.classes()).extracting(SessionEarnedRevenueService.ClassRow::className).containsExactly("Anh văn","Toán 6");
        assertThat(result.classes().get(1).amounts()).singleElement().satisfies(a -> assertThat(a.amount()).isEqualByComparingTo("400000"));
    }
    @Test void tenantReportDoesNotCountSessionsHeldOutsideThePeriodOrListIdleClasses() {
        var idle=otherClass(12,"Lớp chưa học");
        when(classes.findByPartnerIdIn(any())).thenReturn(List.of(clazz,idle));
        when(ledger.classesHistoryBefore(any(),any())).thenReturn(List.of(
                entry(10,5,1,LedgerEntryType.PURCHASE,2,"200","USD",8,1),entry(10,5,1,LedgerEntryType.CONSUME,-1,null,null,8,2),
                entry(10,5,1,LedgerEntryType.CONSUME,-1,null,null,9,2)));

        var result=service.tenantReport(from,to,actor);

        // Buổi ngày 2/8 đã ghi nhận ở kỳ trước nên chỉ buổi 2/9 (100 USD) tính vào kỳ này; lớp không có buổi nào không hiện.
        assertThat(result.amounts()).singleElement().satisfies(a -> assertThat(a.amount()).isEqualByComparingTo("100"));
        assertThat(result.classes()).extracting(SessionEarnedRevenueService.ClassRow::classId).containsExactly(10);
    }
    @Test void tenantReportWithNoClassesSkipsTheLedgerAndRejectsNonFinanceCallers() {
        when(classes.findByPartnerIdIn(any())).thenReturn(List.of());
        var empty=service.tenantReport(from,to,actor);
        assertThat(empty.amounts()).isEmpty();assertThat(empty.classes()).isEmpty();assertThat(empty.complete()).isTrue();
        verify(ledger,never()).classesHistoryBefore(any(),any());
        when(callers.resolve(actor)).thenReturn(new CallerContext(1,1,true,8,StaffRole.RECEPTION,false,"Center","Center"));
        assertThatThrownBy(() -> service.tenantReport(from,to,actor)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.tenantReport(to,from,actor)).isInstanceOf(BusinessException.class);
    }
}
