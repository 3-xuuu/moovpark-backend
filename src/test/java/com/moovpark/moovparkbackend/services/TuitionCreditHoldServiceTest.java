package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionCreditAccount;
import com.moovpark.moovparkbackend.models.TuitionCreditEntry;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.repositories.TuitionCreditAccountRepository;
import com.moovpark.moovparkbackend.repositories.TuitionCreditEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TuitionCreditHoldServiceTest {
    @Mock TuitionCreditAccountRepository accounts;
    @Mock TuitionCreditEntryRepository credits;
    @Mock JdbcTemplate jdbc;
    TuitionCreditHoldService service;
    TuitionPaymentIntent intent;
    TuitionCharge charge;
    Student student;

    @BeforeEach void setup() {
        service=spy(new TuitionCreditHoldService(accounts,credits,jdbc));
        intent=TuitionPaymentIntent.builder().id(50L).amount(new BigDecimal("70.01")).currencyCode("USD")
                .expiresAt(LocalDateTime.now().plusMinutes(30)).build();
        charge=TuitionCharge.builder().id(7).studentId(3).totalAmount(new BigDecimal("100.01")).currencyCode("USD").build();
        student=Student.builder().id(3).rootTenantId(1).build();
    }

    /** Only the tests that reach allocation need the account lock; replay tests must not stub the repository. */
    private void stubLockedAccount() {
        var account=mock(TuitionCreditAccount.class);
        when(account.getRootTenantId()).thenReturn(1);
        when(accounts.lockAccount(3)).thenReturn(Optional.of(account));
    }

    @Test void reservesFifoAfterSpentAndActiveHolds() {
        stubLockedAccount();
        var first=credit(10,"40.00");
        var second=credit(11,"50.00");
        var spent=application(20,10,"-5.00");
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,3)).thenReturn(List.of(first,second,spent));
        doReturn(Map.of(10,new BigDecimal("10.00"))).when(service).activeHeldByCreditEntry(1,3,"USD");
        var requestHash="a".repeat(64);
        var saved=new TuitionCreditHoldService.Hold(50L,7,1,3,"USD",new BigDecimal("30.00"),requestHash,
                "ACTIVE",intent.getExpiresAt(),99,List.of(new TuitionCreditHoldService.Portion(10,new BigDecimal("25.00")),
                new TuitionCreditHoldService.Portion(11,new BigDecimal("5.00"))));
        doReturn(null,saved).when(service).current(50L);

        assertThat(service.reserve(intent,charge,student,new BigDecimal("30.00"),requestHash,99).portions())
                .containsExactly(new TuitionCreditHoldService.Portion(10,new BigDecimal("25.00")),
                        new TuitionCreditHoldService.Portion(11,new BigDecimal("5.00")));
        ArgumentCaptor<Object[]> args=ArgumentCaptor.forClass(Object[].class);
        verify(jdbc,times(3)).update(anyString(),args.capture());
        // The returned hold is stubbed, so assert the rows actually written: spending must not be
        // subtracted twice from the first issuance (P1-9).
        assertThat(args.getAllValues().get(1)).containsExactly(50L,10,new BigDecimal("25.00"));
        assertThat(args.getAllValues().get(2)).containsExactly(50L,11,new BigDecimal("5.00"));
    }

    @Test void exactReplayReturnsStoredHoldWithoutAllocatingAgain() {
        var saved=new TuitionCreditHoldService.Hold(50L,7,1,3,"USD",new BigDecimal("30.00"),"b".repeat(64),
                "ACTIVE",intent.getExpiresAt(),99,List.of());
        doReturn(saved).when(service).current(50L);
        assertThat(service.reserve(intent,charge,student,new BigDecimal("30.00"),"b".repeat(64),99)).isSameAs(saved);
        verifyNoInteractions(accounts,credits,jdbc);
    }

    @Test void differentReplayIsRejected() {
        var saved=new TuitionCreditHoldService.Hold(50L,7,1,3,"USD",new BigDecimal("30.00"),"b".repeat(64),
                "ACTIVE",intent.getExpiresAt(),99,List.of());
        doReturn(saved).when(service).current(50L);
        assertThatThrownBy(() -> service.reserve(intent,charge,student,new BigDecimal("30.00"),"c".repeat(64),99))
                .hasMessage("A different credit hold already exists.");
    }

    @Test void insufficientUnheldCreditWritesNothing() {
        stubLockedAccount();
        when(credits.findByRootTenantIdAndStudentIdOrderByIdAsc(1,3)).thenReturn(List.of(credit(10,"30.00")));
        doReturn(Map.of(10,new BigDecimal("10.00"))).when(service).activeHeldByCreditEntry(1,3,"USD");
        doReturn(null).when(service).current(50L);
        assertThatThrownBy(() -> service.reserve(intent,charge,student,new BigDecimal("30.00"),"d".repeat(64),99))
                .hasMessage("There is not enough tuition credit in this currency to pay the entire charge.");
        verify(jdbc,never()).update(anyString(),any(Object[].class));
    }

    private TuitionCreditEntry credit(int id,String amount) {
        return TuitionCreditEntry.builder().id(id).rootTenantId(1).studentId(3).sourceRevenueId(100+id)
                .currencyCode("USD").amount(new BigDecimal(amount)).build();
    }
    private TuitionCreditEntry application(int id,int source,String amount) {
        return TuitionCreditEntry.builder().id(id).rootTenantId(1).studentId(3).creditEntryId(source)
                .sourceRevenueId(100+source).currencyCode("USD").entryType("CHARGE_APPLICATION")
                .amount(new BigDecimal(amount)).build();
    }
}
