package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.request.EnrollmentChangeRequests.ExitRequest;
import com.moovpark.moovparkbackend.exceptions.*;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import java.math.BigDecimal;
import java.util.List;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class EnrollmentExitCreditTest {
    @Mock EnrollmentChangeService change; @Mock EnrollmentExitRepository exits; @Mock SessionLedgerService sessions;
    @Mock RegistrationService registrations; @Mock RegistrationRequestRepository requests; @Mock RevenueLedgerService revenues;
    @Mock TuitionCreditService credits; @Mock EnrollmentService enrollments; @Mock SeatWaitlistService seats;
    @Mock EnrollmentNotifier notifier; @Mock MakeupService makeup;
    @InjectMocks EnrollmentExitService service;
    final BigDecimal money=new BigDecimal("10.01");
    final List<SessionLotAccounting.Slice> lots=List.of(new SessionLotAccounting.Slice(80,7,new BigDecimal("10.01"),"USD"));
    EnrollmentChangeService.ExitFacts facts(boolean priced) {
        return new EnrollmentChangeService.ExitFacts(ClassEntity.builder().id(20).partnerId(2).className("Class").build(),
                StudentClass.builder().studentId(5).classId(20).build(),null,10,3,7,new BigDecimal("20"),new BigDecimal("2"),
                new EnrollmentExitPolicy.Suggestion(money,EnrollmentExitPolicy.Rule.UNUSED_SESSIONS),10,7,List.of(40),money,"USD",priced,lots,lots);
    }
    @BeforeEach void setup() {
        when(change.lockedExitFacts(5,20,1,null)).thenReturn(facts(true));
        when(exits.save(any())).thenAnswer(i -> {var e=(EnrollmentExit)i.getArgument(0);e.setId(90);return e;});
        when(sessions.forfeitRemaining(eq(5),eq(20),anyString(),eq(99),eq(90))).thenReturn(7);
        when(revenues.recordSessionLotCredit(lots,money,90,"Move")).thenReturn(List.of(new RevenueLedgerService.CreditFunding(80,2,money)));
        when(notifier.languageOf(1)).thenReturn("en");
    }
    @Test void oldWalletRequestIsNormalizedToTuitionCreditWithoutRoundingToPoints() {
        var result=service.exit(new ExitRequest(5,20,ExitOutcome.WALLET_CREDIT,money,"Move",null),1,null,99,false);
        assertThat(result.outcome()).isEqualTo("TUITION_CREDIT");assertThat(result.amountReturned()).isEqualByComparingTo("10.01");
        verify(credits).issueExit(eq(1),eq(5),eq(90),eq("USD"),eq(money),anyList(),eq(99));
        verify(revenues,never()).recordSessionLotRefund(anyList(),any(),anyInt(),anyString());
        verify(enrollments).withdraw(5,20,"Move",99);
    }
    @Test void oldAutomaticCancellationWriterFailsWithoutFinancialEffects() {
        assertThatThrownBy(() -> service.exitForCenterCancellation(5,20,1,99,"Move"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("guardian");
        verifyNoInteractions(exits,credits,revenues,sessions);
    }
    @Test void chosenRefundReturnsFullUnusedMoneyWithoutCredit() {
        var facts=facts(true);facts.clazz().beginCancellation("Move",99);
        when(change.lockedExitFacts(5,20,1,null)).thenReturn(facts);
        var result=service.refundForCenterCancellation(5,20,1,99,"receipt-1",12,money,7);
        assertThat(result.outcome()).isEqualTo("REFUNDED_OUTSIDE");assertThat(result.amountReturned()).isEqualByComparingTo(money);
        verify(revenues).recordSessionLotRefund(lots,money,90,"Move");verifyNoInteractions(credits);
        var row=ArgumentCaptor.forClass(EnrollmentExit.class);verify(exits,times(2)).save(row.capture());
        assertThat(row.getValue().getCancellationChoiceId()).isEqualTo(12);
        assertThat(row.getValue().getExternalRef()).isEqualTo("receipt-1");
    }
    @Test void refundRejectsMissingEvidenceChangedBalanceAndUnpricedLots() {
        var facts=facts(true);facts.clazz().beginCancellation("Move",99);
        when(change.lockedExitFacts(5,20,1,null)).thenReturn(facts);
        assertThatThrownBy(() -> service.refundForCenterCancellation(5,20,1,99," ",12,money,7)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.refundForCenterCancellation(5,20,1,99,"proof",12,money,8)).hasMessageContaining("changed");
        var unpriced=facts(false);unpriced.clazz().beginCancellation("Move",99);
        when(change.lockedExitFacts(5,20,1,null)).thenReturn(unpriced);
        assertThatThrownBy(() -> service.refundForCenterCancellation(5,20,1,99,"proof",12,money,7)).hasMessageContaining("pricing evidence");
        verifyNoInteractions(exits,credits,revenues);
    }
    @Test void ordinaryWithdrawalCannotBypassCancellationConsent() {
        var facts=facts(true);facts.clazz().beginCancellation("Move",99);
        when(change.lockedExitFacts(5,20,1,null)).thenReturn(facts);
        assertThatThrownBy(() -> service.exit(new ExitRequest(5,20,ExitOutcome.NO_REFUND,null,"Move",null),1,null,99,true))
                .hasMessageContaining("guardian");verifyNoInteractions(exits,credits,revenues);
    }
    @Test void nonOwnerCannotCreditMoreThanSignedSuggestion() {
        assertThatThrownBy(() -> service.exit(new ExitRequest(5,20,ExitOutcome.TUITION_CREDIT,new BigDecimal("11"),"Move",null),1,null,99,false))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(exits,credits,revenues);
    }
}
