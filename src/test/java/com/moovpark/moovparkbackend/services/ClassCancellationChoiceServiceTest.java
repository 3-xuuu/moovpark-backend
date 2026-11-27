package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.*;
import com.moovpark.moovparkbackend.models.ClassCancellationChoice.Option;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.dto.response.EnrollmentChangeResponses.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class) @MockitoSettings(strictness=Strictness.LENIENT)
class ClassCancellationChoiceServiceTest {
    @Mock ClassRepository classes; @Mock SeatWaitlistService seats; @Mock ClassCancellationChoiceRepository choices; @Mock EnrollmentExitRepository exitRecords; @Mock StudentClassRepository enrollments; @Mock MoovPassKeyRepository keys; @Mock StudentRepository students;
    @Mock CallerContextService callers; @Mock GuardianAccessService guardians; @Mock EnrollmentChangeService changes;
    @Mock EnrollmentTransferService transfers; @Mock EnrollmentExitService exits; @Mock ClassCancellationService cancellations;
    @Mock FinanceSettingsService finance; @Mock DelegationGuard delegation; @Mock PlatformTransactionManager transactions; @Mock jakarta.persistence.EntityManager entityManager;
    @Mock EnrollmentNotifier notifier;
    @InjectMocks ClassCancellationChoiceService service;
    User parent=User.builder().id(70).build(),owner=User.builder().id(99).build();
    Student child=Student.builder().id(5).fullName("Student Five").rootTenantId(1).parentId(7).build();
    ClassEntity clazz=ClassEntity.builder().id(10).partnerId(1).build();
    StudentClass enrollment=StudentClass.builder().studentId(5).classId(10).build();
    CallerContext parentContext=new CallerContext(CallerContext.Persona.PARENT,null,null,false,null,null,false,null,null,List.of(),null,7,List.of(5));
    BigDecimal amount=new BigDecimal("10.01");
    EnrollmentChangeService.ExitFacts facts(boolean priced) {
        var lots=List.of(new SessionLotAccounting.Slice(80,7,amount,"USD"));
        return new EnrollmentChangeService.ExitFacts(clazz,enrollment,null,10,3,7,new BigDecimal("20"),new BigDecimal("2"),
                new EnrollmentExitPolicy.Suggestion(amount,EnrollmentExitPolicy.Rule.UNUSED_SESSIONS),10,7,List.of(40),amount,"USD",priced,lots,lots);
    }
    @BeforeEach void setup() {
        clazz.beginCancellation("reason",99);
        when(transactions.getTransaction(any())).thenAnswer(i -> new SimpleTransactionStatus());
        when(callers.resolve(parent)).thenReturn(parentContext);
        when(callers.requireStudent(parentContext,5)).thenReturn(child);
        when(guardians.has(7,child,GuardianAccessService.Right.PAY)).thenReturn(true);
        when(callers.resolve(owner)).thenReturn(new CallerContext(1,1,true,null,null,true,"root","root"));
        when(changes.classInScope(10,1,null)).thenReturn(clazz);
        when(changes.exitFacts(5,10,1,null)).thenReturn(facts(true));
        when(changes.lockedExitFacts(5,10,1,null)).thenReturn(facts(true));
        when(choices.saveAndFlush(any())).thenAnswer(i -> {var row=(ClassCancellationChoice)i.getArgument(0);row.setId(12);when(choices.findById(12)).thenReturn(Optional.of(row));return row;});
        when(exits.refundForCenterCancellation(5,10,1,99,"receipt",12,amount,7))
                .thenReturn(new ExitResult(50,5,10,"REFUNDED_OUTSIDE",amount,7));
    }
    ClassCancellationChoice chooseRefund() {
        var quote=service.preview(5,10,Option.REFUND,null,parent);
        var decision=service.choose(5,10,Option.REFUND,null,quote.quoteHash(),parent);
        assertThat(decision.resolved()).isFalse();assertThat(decision.studentName()).isEqualTo("Student Five");
        var row=choices.findById(12).orElseThrow();when(choices.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(row));return row;
    }
    @Test void refundChoiceNotifiesCenterOnlyOnFirstChoice() {
        var row=chooseRefund();
        verify(notifier).toStaffAbout(eq(5),eq(clazz.getPartnerId()),eq(1),eq("cancellation_refund_pending"),
                eq(ParentNotificationI18n.Key.CANCELLATION_REFUND_STAFF_TITLE),eq(ParentNotificationI18n.Key.CANCELLATION_REFUND_STAFF_BODY),
                any(),any());
        // Gọi lại đúng lựa chọn cũ là replay — không báo lần hai.
        service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent);
        verify(notifier,times(1)).toStaffAbout(any(),any(),any(),any(),any(),any(),any(),any());
    }
    @Test void refundChoiceRecordsConsentWithoutWithdrawingOrMovingMoney() {
        var row=chooseRefund();assertThat(row.getAmount()).isEqualByComparingTo(amount);assertThat(row.getGuardianUserId()).isEqualTo(70);
        var decision=service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent);
        // Parent responses hide internal guardian/staff user ids (P5-2).
        assertThat(decision.guardianUserId()).isNull();
        assertThat(decision.resolvedAt()).isNull();
        verifyNoInteractions(exits,transfers,finance,cancellations);
    }
    /** TC-B-05: người giám hộ chọn tín dụng học phí — thanh toán nội bộ nên được xử lý ngay, không đợi trung tâm hoàn tiền. */
    @Test void creditChoiceIsSettledImmediatelyAsTuitionCredit() {
        when(exits.creditForCenterCancellation(5,10,1,70,12,amount,7))
                .thenReturn(new ExitResult(51,5,10,"TUITION_CREDIT",amount,7));
        var quote=service.preview(5,10,Option.CREDIT,null,parent);
        assertThat(quote.amount()).isEqualByComparingTo(amount);

        var decision=service.choose(5,10,Option.CREDIT,null,quote.quoteHash(),parent);

        assertThat(decision.resolved()).isTrue();
        assertThat(decision.exitId()).isEqualTo(51);
        verify(exits).creditForCenterCancellation(5,10,1,70,12,amount,7);
        verify(cancellations).finishIfSettled(10,1);
    }
    @Test void creditAndRefundQuotesNeverShareAHash() {
        assertThat(service.preview(5,10,Option.CREDIT,null,parent).quoteHash())
                .isNotEqualTo(service.preview(5,10,Option.REFUND,null,parent).quoteHash());
    }
    @Test void refundDecisionShowsOnlyEvidenceLinkedToItsChoice() {
        var row=chooseRefund();row.setResolvedAt(LocalDateTime.now());row.setExitId(50);
        var evidence=EnrollmentExit.builder().id(50).cancellationChoiceId(12).studentId(5).classId(10)
                .outcome(ExitOutcome.REFUNDED_OUTSIDE).externalRef("receipt-50").actorUserId(99).build();
        when(exitRecords.findById(50)).thenReturn(Optional.of(evidence));

        var decision=service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent);
        assertThat(decision.resolvedAt()).isEqualTo(row.getResolvedAt());
        assertThat(decision.refundReference()).isEqualTo("receipt-50");
        assertThat(decision.refundRecordedByUserId()).isNull();

        evidence.setCancellationChoiceId(13);
        var mismatched=service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent);
        assertThat(mismatched.refundReference()).isNull();
        assertThat(mismatched.refundRecordedByUserId()).isNull();

        evidence.setCancellationChoiceId(12);
        evidence.setOutcome(ExitOutcome.TUITION_CREDIT);
        assertThat(service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent).refundReference()).isNull();
    }
    @Test void nonOwnerRefundIsRejectedByServiceNotOnlyByPreAuthorize() {
        var reception=User.builder().id(77).build();
        when(callers.resolve(reception)).thenReturn(new CallerContext(1,1,false,77,StaffRole.RECEPTION,false,"root","root"));
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,reception))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class);
        verifyNoInteractions(exits);
    }

    @Test void ownerRecordsExactRefundOnceAndFinalizesClassAfterSettlement() {
        var row=chooseRefund();
        var result=service.recordRefund(5,10,"receipt",amount,owner);
        assertThat(result.resolved()).isTrue();assertThat(result.exitId()).isEqualTo(50);assertThat(row.getTransferId()).isNull();
        when(exitRecords.findById(50)).thenReturn(Optional.of(EnrollmentExit.builder().id(50)
                .cancellationChoiceId(12).studentId(5).classId(10)
                .outcome(ExitOutcome.REFUNDED_OUTSIDE).externalRef("receipt").build()));
        clazz.close();service.recordRefund(5,10,"receipt",amount,owner);
        assertThatThrownBy(() -> service.recordRefund(5,10,"different-receipt",amount,owner))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class)
                .extracting("errorCode").isEqualTo("REFUND_REFERENCE_MISMATCH");
        verify(exits,times(1)).refundForCenterCancellation(5,10,1,99,"receipt",12,amount,7);
        verify(cancellations,times(2)).finishIfSettled(10,1);
    }
    @Test void resolvedRefundWithoutMatchingEvidenceRequiresReviewOnReplay() {
        var row=chooseRefund();row.setResolvedAt(LocalDateTime.now());row.setExitId(50);
        when(exitRecords.findById(50)).thenReturn(Optional.of(EnrollmentExit.builder().id(50)
                .cancellationChoiceId(12).studentId(5).classId(10)
                .outcome(ExitOutcome.TUITION_CREDIT).externalRef("receipt").build()));

        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.BusinessException.class)
                .extracting("errorCode").isEqualTo("REFUND_EVIDENCE_REVIEW_REQUIRED");
        verifyNoInteractions(exits);
    }
    @Test void resolvedRefundReplayStillRequiresPaymentConfirmationPermission() {
        var row=chooseRefund();row.setResolvedAt(LocalDateTime.now());row.setExitId(50);
        doThrow(new com.moovpark.moovparkbackend.exceptions.ForbiddenException("Payment confirmation disabled"))
                .when(finance).assertCanConfirmPayments(owner);

        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner))
                .isInstanceOf(com.moovpark.moovparkbackend.exceptions.ForbiddenException.class)
                .hasMessageContaining("Payment confirmation disabled");
        verifyNoInteractions(exitRecords,exits);
    }
    @Test void parentChoiceReplayWorksAfterTransferOrRefundAndCannotChangeDecision() {
        var row=chooseRefund();row.setResolvedAt(LocalDateTime.now());row.setExitId(50);clazz.close();
        assertThat(service.choose(5,10,Option.REFUND,null,row.getQuoteHash(),parent).exitId()).isEqualTo(50);
        assertThatThrownBy(() -> service.choose(5,10,Option.REFUND,null,"changed",parent)).hasMessageContaining("different guardian");
        verifyNoInteractions(exits,transfers);
    }
    @Test void viewOnlyGuardianCannotReadQuoteChooseOrSeeFinancialDecision() {
        when(guardians.has(7,child,GuardianAccessService.Right.PAY)).thenReturn(false);
        assertThatThrownBy(() -> service.preview(5,10,Option.REFUND,null,parent)).hasMessageContaining("payment permission");
        assertThatThrownBy(() -> service.choose(5,10,Option.REFUND,null,"stale",parent)).hasMessageContaining("payment permission");
        assertThatThrownBy(() -> service.list(5,parent)).hasMessageContaining("payment permission");
        verifyNoInteractions(choices,transfers,exits);
    }
    @Test void foreignChildIsDeniedBeforeClassOrSettlementAccess() {
        when(callers.requireStudent(parentContext,5)).thenThrow(new com.moovpark.moovparkbackend.exceptions.ForbiddenException("not your child"));
        assertThatThrownBy(() -> service.choose(5,10,Option.REFUND,null,"hash",parent)).hasMessageContaining("not your child");
        verifyNoInteractions(choices,changes,exits,transfers);
    }
    @Test void staleOrUnpricedQuoteNeverRecordsConsent() {
        assertThatThrownBy(() -> service.choose(5,10,Option.REFUND,null,"stale",parent)).hasMessageContaining("fresh");
        when(changes.lockedExitFacts(5,10,1,null)).thenReturn(facts(false));
        assertThatThrownBy(() -> service.choose(5,10,Option.REFUND,null,"stale",parent)).hasMessageContaining("historical");
        verify(choices,never()).saveAndFlush(any());verifyNoInteractions(exits,transfers);
    }
    @Test void refundRequiresPriorConsentExactAmountAndOwnerPaymentPermission() {
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner)).hasMessageContaining("first choose");
        chooseRefund();
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",BigDecimal.ONE,owner)).hasMessageContaining("exact agreed");
        doThrow(new com.moovpark.moovparkbackend.exceptions.ForbiddenException("payment denied")).when(finance).assertCanConfirmPayments(owner);
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner)).hasMessageContaining("payment denied");
        verifyNoInteractions(exits);
    }
    @Test void nonOwnerCannotRecordRefund() {
        when(callers.resolve(owner)).thenReturn(new CallerContext(1,1,true,80,StaffRole.RECEPTION,false,"root","root"));
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner)).hasMessageContaining("Only the school owner");
        verifyNoInteractions(choices,exits);
    }
    @Test void changedLotsBlockRefundWithoutClosingClass() {
        chooseRefund();when(changes.lockedExitFacts(5,10,1,null)).thenReturn(facts(false));
        assertThatThrownBy(() -> service.recordRefund(5,10,"receipt",amount,owner)).hasMessageContaining("historical");
        verifyNoInteractions(exits,cancellations);
    }
    @Test void equivalentTransferExecutesWithinChoiceAndStoresSettlement() {
        String hash="a".repeat(64);var destination=ClassEntity.builder().id(20).partnerId(1).build();
        when(changes.classInScope(20,1,null)).thenReturn(destination);
        when(transfers.cancellationPreview(5,10,20,1)).thenReturn(new TransferPreview(5,10,20,null,7,7,amount,BigDecimal.ZERO,amount,amount,BigDecimal.ZERO,"USD",hash));
        when(transfers.executeCancellation(any(),eq(1),eq(70),eq(12))).thenReturn(new EnrollmentChangeResult(5,20,EnrollmentStatus.ACTIVE,7,7,90,BigDecimal.ZERO,null,BigDecimal.ZERO,"USD"));
        var result=service.choose(5,10,Option.TRANSFER,20,hash,parent);
        assertThat(result.resolved()).isTrue();assertThat(result.transferId()).isEqualTo(90);assertThat(result.exitId()).isNull();
        verify(cancellations).finishIfSettled(10,1);verifyNoInteractions(exits,finance);
    }
    @Test void invalidOptionAndClosedClassCannotCreateChoice() {
        assertThatThrownBy(() -> service.preview(5,10,Option.REFUND,20,parent)).hasMessageContaining("Choose refund");
        clazz.close();assertThatThrownBy(() -> service.preview(5,10,Option.REFUND,null,parent)).hasMessageContaining("awaiting cancellation");
        verifyNoInteractions(exits,choices);
    }
    @Test void staffListDoesNotMistakePreviouslySettledV99StudentsForPendingChoices() {
        var settled=StudentClass.builder().studentId(6).classId(10).status(EnrollmentStatus.WITHDRAWN).build();
        when(enrollments.findByClassId(10)).thenReturn(List.of(enrollment,settled));
        when(students.findAllById(any())).thenReturn(List.of(child));
        var result=service.staffList(10,owner);
        assertThat(result).hasSize(1);assertThat(result.get(0).studentId()).isEqualTo(5);
        assertThat(result.get(0).studentName()).isEqualTo("Student Five");
        assertThat(result.get(0).choice()).isNull();
        // Settled student 6 is not rendered, so its name is not fetched (P5-9).
        verify(students).findAllById(List.of(5));
    }

    @Test void optionsUseTheChildTenantAndExcludeOtherCoursesClosedAndExistingEnrollments() {
        clazz.setCourseId(7);
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(enrollment));
        var enrolled=StudentClass.builder().studentId(5).classId(21).status(EnrollmentStatus.FROZEN).build();
        when(enrollments.findByStudentId(5)).thenReturn(List.of(enrollment,enrolled));
        var available=ClassEntity.builder().id(20).partnerId(1).courseId(7).className("Equivalent").capacity(2).build();
        var existing=ClassEntity.builder().id(21).partnerId(1).courseId(7).build();
        var different=ClassEntity.builder().id(22).partnerId(1).courseId(8).build();
        var closed=ClassEntity.builder().id(23).partnerId(1).courseId(7).build();closed.close();
        var cancelling=ClassEntity.builder().id(24).partnerId(1).courseId(7).build();cancelling.beginCancellation("reason",99);
        when(classes.findByPartnerIdWithTeacher(1)).thenReturn(List.of(clazz,available,existing,different,closed,cancelling));
        when(seats.seatsTaken(20)).thenReturn(2L);
        var result=service.options(5,10,parent);
        assertThat(result).hasSize(1);assertThat(result.get(0).id()).isEqualTo(20);assertThat(result.get(0).full()).isTrue();
        verify(classes).findByPartnerIdWithTeacher(child.getRootTenantId());
    }
    @Test void optionsRequirePayPermissionAndLiveSourceEnrollment() {
        when(guardians.has(7,child,GuardianAccessService.Right.PAY)).thenReturn(false);
        assertThatThrownBy(() -> service.options(5,10,parent)).hasMessageContaining("payment permission");
        when(guardians.has(7,child,GuardianAccessService.Right.PAY)).thenReturn(true);
        assertThatThrownBy(() -> service.options(5,10,parent)).hasMessageContaining("enrollment not found");
        enrollment.setStatus(EnrollmentStatus.WITHDRAWN);
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(enrollment));
        assertThatThrownBy(() -> service.options(5,10,parent)).hasMessageContaining("active or frozen");
        verifyNoInteractions(classes,seats);
    }

    @Test void optionsIncludeBranchLabelsAndTreatUnlimitedCapacityAsAvailableForFrozenStudent() {
        clazz.setCourseId(7);enrollment.setStatus(EnrollmentStatus.FROZEN);
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(enrollment));
        when(enrollments.findByStudentId(5)).thenReturn(List.of(enrollment));
        var destination=ClassEntity.builder().id(20).partnerId(2).courseId(7).className("Equivalent")
                .teacher(Teacher.builder().fullName("Teacher").build())
                .partner(Partner.builder().id(2).name("Branch").build()).build();
        when(classes.findByPartnerIdWithTeacher(1)).thenReturn(List.of(destination));
        var option=service.options(5,10,parent).getFirst();
        assertThat(option.className()).isEqualTo("Equivalent");
        assertThat(option.teacherName()).isEqualTo("Teacher");assertThat(option.partnerName()).isEqualTo("Branch");
        assertThat(option.full()).isFalse();verifyNoInteractions(seats);
    }

    @Test void optionsDoNotOfferAnotherChoiceAfterGuardianHasChosenRefund() {
        chooseRefund();
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(enrollment));
        assertThat(service.options(5,10,parent)).isEmpty();
        verifyNoInteractions(classes,seats);
    }

    @Test void optionsReturnEmptyForMissingCourseAndRejectClosedSource() {
        when(enrollments.findByStudentIdAndClassId(5,10)).thenReturn(Optional.of(enrollment));
        assertThat(service.options(5,10,parent)).isEmpty();
        clazz.close();
        assertThatThrownBy(() -> service.options(5,10,parent)).hasMessageContaining("awaiting cancellation");
        verifyNoInteractions(classes,seats);
    }

    @Test void optionsRejectForeignChildBeforeReadingClasses() {
        when(callers.requireStudent(parentContext,5)).thenThrow(new com.moovpark.moovparkbackend.exceptions.ForbiddenException("not your child"));
        assertThatThrownBy(() -> service.options(5,10,parent)).hasMessageContaining("not your child");
        verifyNoInteractions(choices,classes,seats,changes,enrollments);
    }

}
