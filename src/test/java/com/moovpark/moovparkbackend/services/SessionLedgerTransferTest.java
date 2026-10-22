package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.LedgerEntryType;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SessionLedgerTransferTest {
    private final SessionLedgerRepository ledger=mock(SessionLedgerRepository.class);
    private final MoovPassKeyRepository keys=mock(MoovPassKeyRepository.class);
    private final StudentClassRepository enrollments=mock(StudentClassRepository.class);
    private final SessionLedgerService service=new SessionLedgerService(ledger,keys,null,null,null,null,null,null,enrollments);
    private final List<SessionLedgerEntry> entries=new ArrayList<>();
    private int nextId=100;

    SessionLedgerTransferTest() {
        when(ledger.findByStudentIdAndClassIdOrderByCreatedAtAscIdAsc(anyInt(),anyInt())).thenAnswer(i -> entries.stream()
                .filter(e -> Objects.equals(e.getStudentId(),i.getArgument(0)) && Objects.equals(e.getClassId(),i.getArgument(1))).toList());
        when(ledger.save(any())).thenAnswer(i -> {var row=(SessionLedgerEntry)i.getArgument(0);row.setId(nextId++);entries.add(row);return row;});
    }
    private void purchase(int id,int key,int count,String amount) {
        entries.add(SessionLedgerEntry.builder().id(id).studentId(5).classId(10).moovPassKeyId(key).entryType(LedgerEntryType.PURCHASE)
                .quantity(count).lotAmount(new BigDecimal(amount)).lotCurrency("USD").build());
    }
    private MoovPassKey card(int id,int count) {return MoovPassKey.builder().id(id).studentId(5).classId(10).remainingSessions(count).totalSessions(count).build();}
    private SessionLotAccounting.Valuation target(Integer... ids) {return SessionLotAccounting.value(entries.stream().filter(e -> e.getClassId()==20).toList(),List.of(ids));}

    @Test void giftOrderAndQuantityArePreservedWhilePaidSessionsReceiveTheSettledValue() {
        purchase(1,1,2,"0");purchase(2,1,8,"800000");
        var card=card(1,10);
        service.transferPriced(List.of(card),20,90,new BigDecimal("1600000"),"USD","move",99);
        var v=target(1);assertThat(v.balance()).isEqualTo(10);assertThat(v.paidRemaining()).isEqualTo(8);
        assertThat(v.remainingValue()).isEqualByComparingTo("1600000");
        assertThat(v.remainingLots().get(0).paid()).isFalse();
        entries.add(SessionLedgerEntry.builder().id(nextId++).studentId(5).classId(20).moovPassKeyId(1)
                .entryType(LedgerEntryType.CONSUME).quantity(-3).classScheduleId(1).build());
        assertThat(target(1).remainingValue()).isEqualByComparingTo("1400000");
        assertThat(entries.stream().filter(e -> e.getClassId()==10).mapToInt(SessionLedgerEntry::getQuantity).sum()).isZero();
    }
    @Test void multipleCardsConserveTheTotalAndUseTheNewTransferAsTheRefundSource() {
        purchase(1,1,3,"300");purchase(2,2,2,"200");
        service.transferPriced(List.of(card(1,3),card(2,2)),20,90,new BigDecimal("750"),"USD","move",99);
        assertThat(target(1,2).remainingValue()).isEqualByComparingTo("750");
        assertThat(target(1,2).balance()).isEqualTo(5);
        assertThat(entries.stream().filter(e -> e.getClassId()==20)).allSatisfy(e -> {
            assertThat(e.getRefType()).isEqualTo("TRANSFER_PRICED");assertThat(e.getRefId()).isEqualTo(90);assertThat(e.getSourceLotId()).isNull();
        });
    }
    @Test void tinyRoundedSlicesDoNotTurnPaidSeatsIntoGiftSeats() {
        purchase(1,1,10,"0.01");
        service.transferPriced(List.of(card(1,10)),20,90,new BigDecimal("0.01"),"USD","move",99);
        assertThat(target(1).paidRemaining()).isEqualTo(10);
        assertThat(target(1).remainingValue()).isEqualByComparingTo("0.01");
    }
    @Test void returningToTheSameClassDoesNotCountTheOldAcquisitionAgain() {
        purchase(1,1,10,"1000000");
        entries.add(SessionLedgerEntry.builder().id(2).studentId(5).classId(10).moovPassKeyId(1).entryType(LedgerEntryType.TRANSFER_OUT).quantity(-10).build());
        entries.add(SessionLedgerEntry.builder().id(3).studentId(5).classId(10).moovPassKeyId(1).entryType(LedgerEntryType.TRANSFER_IN)
                .quantity(8).lotAmount(new BigDecimal("800000")).lotCurrency("VND").refType("TRANSFER_PRICED").refId(91).build());
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(StudentClass.builder().studentId(5).classId(10).enrollmentTransferId(91).build()));
        var value=service.lotValue(5,10,List.of(1));
        assertThat(value.acquiredValue()).isEqualByComparingTo("800000");
        assertThat(value.acquiredSessions()).isEqualTo(8);
        assertThat(value.balance()).isEqualTo(8);
    }

    @Test void exhaustedCardsAreRevokedAndDoNotCreateUnpricedDestinationCards() {
        var empty=card(1,0);
        service.transferPriced(List.of(empty),20,90,BigDecimal.ZERO,"USD","move",99);
        assertThat(empty.isRevoked()).isTrue();assertThat(empty.getClassId()).isEqualTo(10);
        assertThat(entries).isEmpty();
    }
}
