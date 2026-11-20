package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.ExitResult;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.repositories.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ClassCancellationServiceTest {
    EnrollmentChangeService changes=mock(EnrollmentChangeService.class);
    EnrollmentNotifier notifier=mock(EnrollmentNotifier.class);
    RegistrationService registrations=mock(RegistrationService.class);
    ClassRepository classes=mock(ClassRepository.class);
    ClassScheduleRepository schedules=mock(ClassScheduleRepository.class);
    StudentClassRepository students=mock(StudentClassRepository.class);
    RegistrationRequestRepository orders=mock(RegistrationRequestRepository.class);
    PlatformTransactionManager transactions=mock(PlatformTransactionManager.class);
    TenantClock clock=mock(TenantClock.class);
    EntityManager entityManager=mock(EntityManager.class);
    ClassCancellationService service;
    ClassEntity clazz=ClassEntity.builder().id(10).partnerId(1).className("Class A").build();
    LocalDateTime now=LocalDateTime.of(2026,10,22,10,0);
    @BeforeEach void setup() {
        when(transactions.getTransaction(any())).thenAnswer(i -> new SimpleTransactionStatus());
        when(changes.classInScope(10,1,null)).thenReturn(clazz);when(clock.now(1)).thenReturn(now);
        service=new ClassCancellationService(changes,notifier,registrations,classes,schedules,students,orders,transactions,clock,entityManager,mock(MakeupService.class));
    }
    @Test void cancellationWaitsForGuardianChoicesAndDoesNotCreditAutomatically() {
        when(students.findStudentIdsByClassIdAndStatusIn(eq(10),any())).thenReturn(List.of(5,6));
        when(students.countByClassIdAndStatusIn(eq(10),any())).thenReturn(2L);
        var result=service.cancel(10," reason ",1,null,99);
        assertThat(result.completed()).isFalse();assertThat(result.studentsPending()).isEqualTo(2);
        assertThat(result.studentsExited()).isZero();assertThat(result.totalCredited()).isZero();
        assertThat(clazz.isClosed()).isFalse();assertThat(clazz.isAcceptingEnrollments()).isFalse();
        verify(notifier,times(2)).toParentOf(anyInt(),eq(1),any(),any(),any(),any());
    }
    @Test void retryKeepsOriginalReasonAndDoesNotNotifyAgain() {
        clazz.beginCancellation("first reason",77);var started=clazz.getCancellationStartedAt();
        when(students.countByClassIdAndStatusIn(eq(10),any())).thenReturn(1L);
        var result=service.cancel(10,"different retry reason",1,null,99);
        assertThat(result.completed()).isFalse();assertThat(clazz.getCancellationStartedAt()).isEqualTo(started);
        assertThat(clazz.getCancellationReason()).isEqualTo("first reason");verifyNoInteractions(notifier);
    }
    @Test void finalSettlementClosesClassOnlyWhenNoLiveEnrollmentsRemain() {
        clazz.beginCancellation("reason",99);
        when(students.countByClassIdAndStatusIn(eq(10),any())).thenReturn(1L,0L);
        service.finishIfSettled(10,1);assertThat(clazz.isClosed()).isFalse();
        service.finishIfSettled(10,1);assertThat(clazz.isClosed()).isTrue();
    }
    @Test void repeatedCompletedCancellationDoesNotCreditAgain() {
        clazz.beginCancellation("reason",99);clazz.close();var closed=clazz.getClosedAt();
        var result=service.cancel(10,"retry",1,null,99);
        assertThat(result.completed()).isTrue();assertThat(result.studentsExited()).isZero();assertThat(clazz.getClosedAt()).isEqualTo(closed);
        verifyNoInteractions(registrations);
    }
    @Test void pendingOrderAlsoBlocksFinalClose() {
        when(orders.findOpenByClassId(10)).thenReturn(List.of(RegistrationRequest.builder().id(20).studentId(5).partnerId(1)
                .status(RegistrationStatus.PAID).build()));
        doThrow(new IllegalStateException("Payment needs review")).when(registrations).cancelAwaitingPayment(20,1,"reason");
        when(orders.existsByIdAndStatusIn(eq(20),any())).thenReturn(true);when(orders.countByClassIdAndStatusIn(eq(10),any())).thenReturn(1L);
        var result=service.cancel(10,"reason",1,null,99);
        assertThat(result.completed()).isFalse();assertThat(result.openOrdersPending()).isEqualTo(1);
        assertThat(result.failures()).hasSize(1);assertThat(clazz.isClosed()).isFalse();
    }
    @Test void cancellingSchedulesKeepsPastAndUnknownStartTimes() {
        var past=ClassSchedule.builder().id(1).date(now.toLocalDate().minusDays(1)).startTime(LocalTime.NOON).build();
        var unknown=ClassSchedule.builder().id(2).date(now.toLocalDate()).build();
        var future=ClassSchedule.builder().id(3).date(now.toLocalDate().plusDays(1)).startTime(LocalTime.NOON).build();
        when(schedules.findByClassId(10)).thenReturn(List.of(past,unknown,future));
        var result=service.cancel(10,"reason",1,null,99);
        assertThat(result.sessionsCancelled()).isEqualTo(1);assertThat(future.getStatus()).isEqualTo(ScheduleStatus.CANCELLED);
        assertThat(past.getStatus()).isNotEqualTo(ScheduleStatus.CANCELLED);assertThat(unknown.getStatus()).isNotEqualTo(ScheduleStatus.CANCELLED);
    }
    @Test void statusReadsPendingCountsWithoutChangingMoneyOrClass() {
        clazz.beginCancellation("reason",99);when(students.countByClassIdAndStatusIn(eq(10),any())).thenReturn(2L);
        var status=service.status(10,1,null);
        assertThat(status.completed()).isFalse();assertThat(status.studentsPending()).isEqualTo(2);
        verifyNoInteractions(registrations,entityManager);verify(classes,never()).save(any());
    }
    @Test void missingScopeAndInvalidReasonCannotStartCancellation() {
        assertThatThrownBy(() -> service.cancel(10," ",1,null,99)).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(changes,classes);
        when(changes.classInScope(10,1,null)).thenThrow(new com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException("Class not found"));
        assertThatThrownBy(() -> service.cancel(10,"reason",1,null,99)).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(registrations);
    }
    @Test void legacyClosedClassRequiresSeparateReconciliation() {
        clazz.close();
        assertThatThrownBy(() -> service.cancel(10,"reason",1,null,99)).hasMessageContaining("previously closed");
        assertThat(clazz.getCancellationStartedAt()).isNull();verifyNoInteractions(registrations);
    }
    @Test void cancelledClassCannotReopenButOrdinaryClassStillCan() {
        clazz.beginCancellation("reason",99);clazz.close();
        assertThatThrownBy(clazz::reopen).hasMessageContaining("cannot be reopened");
        var ordinary=ClassEntity.builder().build();ordinary.close();ordinary.reopen();assertThat(ordinary.isClosed()).isFalse();
    }
}
