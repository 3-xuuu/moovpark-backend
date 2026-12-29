package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.StudentClass;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.StudentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.*;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator;
import com.moovpark.moovparkbackend.services.quota.QuotaResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 — vòng đời đơn đăng ký: sĩ số, huỷ đơn chờ tiền, đăng ký lại sau khi bị từ chối,
 * ghi danh lại lớp đã rút, học viên cũ quay lại, dọn link thanh toán, thông báo phụ huynh / nhân viên.
 */
class RegistrationServiceImplLifecycleTest {

    private static final int ROOT = 10;
    private static final int CLASS_ID = 20;
    private static final int STUDENT_ID = 5;
    private static final int PARENT_ID = 30;
    private static final int PARENT_USER_ID = 99;

    private RegistrationRequestRepository registrationRepository;
    private StudentRepository studentRepository;
    private ClassRepository classRepository;
    private ParentRepository parentRepository;
    private StudentClassRepository studentClassRepository;
    private PartnerRepository partnerRepository;
    private TuitionChargeRepository tuitionChargeRepository;
    private NotificationService notificationService;
    private TenantLanguageService tenantLanguageService;
    private PlanQuotaValidator quotaValidator;
    private RegistrationPaymentCleanup paymentCleanup;
    private EnrollmentService enrollmentService;
    private MoovPassKeyService moovPassKeyService;
    private InvoiceRepository invoiceRepository;

    private RegistrationServiceImpl service;
    private Student student;

    @BeforeEach
    void setUp() {
        registrationRepository = mock(RegistrationRequestRepository.class);
        studentRepository = mock(StudentRepository.class);
        classRepository = mock(ClassRepository.class);
        parentRepository = mock(ParentRepository.class);
        studentClassRepository = mock(StudentClassRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        notificationService = mock(NotificationService.class);
        tenantLanguageService = mock(TenantLanguageService.class);
        quotaValidator = mock(PlanQuotaValidator.class);
        paymentCleanup = mock(RegistrationPaymentCleanup.class);
        enrollmentService = mock(EnrollmentService.class);
        moovPassKeyService = mock(MoovPassKeyService.class);
        invoiceRepository = mock(InvoiceRepository.class);

        var renewalOfferRepository = mock(com.moovpark.moovparkbackend.repositories.RenewalOfferRepository.class);

        service = new RegistrationServiceImpl(
                registrationRepository, studentRepository, classRepository, parentRepository,
                studentClassRepository, invoiceRepository, partnerRepository,
                mock(AttendanceRepository.class), mock(FileService.class), moovPassKeyService,
                mock(RevenueLedgerService.class), mock(TuitionPaymentIntentRepository.class),
                tuitionChargeRepository, mock(com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository.class),
                mock(TuitionPaymentGatewayResolver.class), notificationService,
                tenantLanguageService, mock(BankAccountService.class), mock(CallerContextService.class),
                mock(FinanceSettingsService.class), quotaValidator, paymentCleanup, enrollmentService,
                mock(com.moovpark.moovparkbackend.repositories.LeadRepository.class),
                mock(com.moovpark.moovparkbackend.services.LeadFunnelService.class),
                mock(com.moovpark.moovparkbackend.services.SeatWaitlistService.class),
                mock(com.moovpark.moovparkbackend.services.AcademicPolicyService.class),
                renewalOfferRepository,
                mock(com.moovpark.moovparkbackend.services.WinbackService.class),
                new com.moovpark.moovparkbackend.services.ClassOccupancyService(studentClassRepository,
                        registrationRepository, renewalOfferRepository,
                        mock(com.moovpark.moovparkbackend.repositories.TrialBookingRepository.class),
                        mock(com.moovpark.moovparkbackend.repositories.MakeupRightRepository.class)));

        student = new Student();
        student.setId(STUDENT_ID);
        student.setFullName("Be An");
        student.setParentId(PARENT_ID);
        student.setRootTenantId(ROOT);
        student.setStatus(StudentStatus.CURRENTLY_STUDYING);
        when(studentRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));

        Parent parent = new Parent();
        parent.setUserId(PARENT_USER_ID);
        when(parentRepository.findById(PARENT_ID)).thenReturn(Optional.of(parent));
        when(partnerRepository.findById(ROOT)).thenReturn(Optional.of(Partner.builder().id(ROOT)
                .type(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER).build()));
        when(tenantLanguageService.uiLangFor(ROOT)).thenReturn("en");
        when(registrationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.save(any())).thenAnswer(inv -> {
            var invoice = (com.moovpark.moovparkbackend.models.Invoice) inv.getArgument(0);
            invoice.setId(777);
            return invoice;
        });
    }

    private ClassEntity classWithCapacity(Integer capacity) {
        ClassEntity clazz = new ClassEntity();
        clazz.setId(CLASS_ID);
        clazz.setPartnerId(ROOT);
        clazz.setClassName("Little Stars");
        clazz.setCapacity(capacity);
        when(classRepository.findById(CLASS_ID)).thenReturn(Optional.of(clazz));
        when(classRepository.findByIdForUpdate(CLASS_ID)).thenReturn(Optional.of(clazz));
        return clazz;
    }

    private RegistrationRequest registration(int id, RegistrationStatus status) {
        return RegistrationRequest.builder().id(id).studentId(STUDENT_ID).classId(CLASS_ID)
                .parentId(PARENT_ID).partnerId(ROOT).status(status).build();
    }

    // ── Sĩ số ───────────────────────────────────────────────────────────

    @Test
    void approve_fullClass_isBlocked_andRegistrationStaysPending() {
        classWithCapacity(2);
        var reg = registration(1, RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));
        // 1 học viên đang học + 1 đơn đã duyệt đang giữ chỗ = đủ 2/2
        when(studentClassRepository.countActiveByClassId(CLASS_ID)).thenReturn(1);
        when(registrationRepository.countByClassIdAndStatus(CLASS_ID, RegistrationStatus.PAID)).thenReturn(1L);

        assertThatThrownBy(() -> service.approve(1, ROOT))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("CLASS_FULL"));

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        verify(notificationService, never()).notifyParentUser(any(), any(), any(), any(), any());
    }

    @Test
    void approve_fullClass_ownerCanOverride_andReasonIsKeptOnTheOrder() {
        classWithCapacity(2);
        var reg = registration(1, RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));
        when(studentClassRepository.countActiveByClassId(CLASS_ID)).thenReturn(2);

        service.approve(1, ROOT, "Sibling of an enrolled student");

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.PAID);
        assertThat(reg.getNote()).contains("Capacity override (2/2)").contains("Sibling of an enrolled student");
    }

    @Test
    void approve_classWithFreeSeat_works_andTellsTheParent() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));
        when(studentClassRepository.countActiveByClassId(CLASS_ID)).thenReturn(3);

        service.approve(1, ROOT);

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.PAID);
        verify(notificationService).notifyParentUser(eq(ROOT), eq(PARENT_USER_ID), anyString(), contains("Little Stars"), isNull());
    }

    @Test
    void approve_classWithoutCapacityLimit_neverCountsSeats() {
        classWithCapacity(null);
        var reg = registration(1, RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));

        service.approve(1, ROOT);

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.PAID);
        verify(studentClassRepository, never()).countActiveByClassId(anyInt());
    }

    @Test
    void approve_closedClass_isBlocked() {
        ClassEntity clazz = classWithCapacity(10);
        clazz.close();
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration(1, RegistrationStatus.PENDING)));

        assertThatThrownBy(() -> service.approve(1, ROOT))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("closed");
    }

    // ── Quota học viên cũ quay lại ─────────────────────────────────────

    @Test
    void approve_returningStudent_isCheckedAgainstTheStudentQuota() {
        classWithCapacity(10);
        student.setStatus(StudentStatus.FINISH);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration(1, RegistrationStatus.PENDING)));

        service.approve(1, ROOT);

        verify(quotaValidator).assertCanAdd(QuotaResource.STUDENT, ROOT);
    }

    @Test
    void approve_currentlyStudying_doesNotUseUpQuotaAgain() {
        classWithCapacity(10);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration(1, RegistrationStatus.PENDING)));

        service.approve(1, ROOT);

        verify(quotaValidator, never()).assertCanAdd(any(), any());
    }

    // ── Từ chối / đăng ký lại ───────────────────────────────────────────

    @Test
    void reject_tellsTheParentWhy() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));

        service.reject(1, ROOT, "Wrong age group");

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        verify(notificationService).notifyParentUser(eq(ROOT), eq(PARENT_USER_ID), anyString(),
                contains("Wrong age group"), isNull());
    }

    @Test
    void registerClass_afterAnEarlierRejection_isAllowed_evenForAFinishedStudent() {
        classWithCapacity(10);
        student.setStatus(StudentStatus.FINISH);
        // Đơn cũ đã CANCELLED / EXPIRED không được tính vào kiểm trùng.
        when(registrationRepository.existsByStudentIdAndClassIdAndStatusNotIn(
                STUDENT_ID, CLASS_ID, RegistrationStatus.WITHOUT_SEAT)).thenReturn(false);

        var saved = service.registerClass(STUDENT_ID, CLASS_ID, PARENT_ID);

        assertThat(saved.getStatus()).isEqualTo(RegistrationStatus.PENDING);
        verify(registrationRepository).save(any(RegistrationRequest.class));
        // Nhân viên (lễ tân + chủ) được báo bằng thông báo có ngôn ngữ, có tên thật.
        verify(notificationService).notifyStaffRole(eq(ROOT), eq(StaffRole.RECEPTION),
                eq(StaffNotice.REGISTRATION_SUBMITTED), contains("Be An"), anyString());
    }

    @Test
    void registerClass_forAClassThatHasEnded_isRejected() {
        classWithCapacity(10).setEndDate(java.time.LocalDate.now().minusDays(2));

        assertThatThrownBy(() -> service.registerClass(STUDENT_ID, CLASS_ID, PARENT_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already ended");
    }

    @Test
    void registerClass_whileAnActiveOrderExists_isStillRejected() {
        classWithCapacity(10);
        when(registrationRepository.existsByStudentIdAndClassIdAndStatusNotIn(
                STUDENT_ID, CLASS_ID, RegistrationStatus.WITHOUT_SEAT)).thenReturn(true);

        assertThatThrownBy(() -> service.registerClass(STUDENT_ID, CLASS_ID, PARENT_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already registered");
    }

    // ── Huỷ đơn đã duyệt chờ tiền ──────────────────────────────────────

    @Test
    void cancelAwaitingPayment_cancelsChargesAndLinks_andTellsTheParent() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PAID);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(reg));
        when(paymentCleanup.cancelOpenChargesAndIntents(1)).thenReturn(1);

        service.cancelAwaitingPayment(1, ROOT, "Parent changed their mind");

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        assertThat(reg.getRejectedReason()).isEqualTo("Parent changed their mind");
        verify(paymentCleanup).cancelOpenChargesAndIntents(1);
        verify(notificationService).notifyParentUser(eq(ROOT), eq(PARENT_USER_ID), anyString(),
                contains("Parent changed their mind"), isNull());
    }

    @Test
    void cancelAwaitingPayment_locksChargeBeforeRegistration_toAvoidDeadlockWithTheGatewayPath() {
        classWithCapacity(10);
        when(registrationRepository.findByIdForUpdate(1))
                .thenReturn(Optional.of(registration(1, RegistrationStatus.PAID)));

        service.cancelAwaitingPayment(1, ROOT, "No show");

        InOrder order = inOrder(tuitionChargeRepository, registrationRepository);
        order.verify(tuitionChargeRepository).findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE);
        order.verify(registrationRepository).findByIdForUpdate(1);
    }

    @Test
    void cancelAwaitingPayment_onlyWorksForOrdersAwaitingPayment() {
        for (RegistrationStatus status : List.of(RegistrationStatus.PENDING, RegistrationStatus.CONFIRMED,
                RegistrationStatus.CANCELLED)) {
            when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration(1, status)));

            assertThatThrownBy(() -> service.cancelAwaitingPayment(1, ROOT, "x"))
                    .as("status %s", status)
                    .isInstanceOf(BusinessException.class);
        }
        verify(paymentCleanup, never()).cancelOpenChargesAndIntents(any());
    }

    @Test
    void cancelAwaitingPayment_needsAReason() {
        assertThatThrownBy(() -> service.cancelAwaitingPayment(1, ROOT, "  "))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("reason");
        verifyNoInteractions(registrationRepository);
    }

    // ── Xác nhận thanh toán → vào lớp ───────────────────────────────────

    private TuitionCharge charge() {
        return TuitionCharge.builder().id(5).registrationRequestId(1).partnerId(ROOT)
                .status(TuitionChargeStatus.DUE).totalAmount(BigDecimal.valueOf(1_000_000)).build();
    }

    @Test
    void confirmOnline_enrollsThroughTheEnrollmentService_cancelsLinks_andTellsTheParent() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PAID);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(reg));
        when(enrollmentService.enroll(STUDENT_ID, CLASS_ID, 1, null)).thenReturn(true);
        when(moovPassKeyService.issueBundledForRegistration(any(), any())).thenReturn(List.of(1));

        var invoice = service.confirmChargePayment(charge(), "PAYOS", "txn-1", ROOT);

        assertThat(invoice).isPresent();
        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        // Tạo dòng ghi danh / mở lại dòng đã rút / đặt học viên về "đang học" nằm ở EnrollmentService (có test riêng).
        verify(enrollmentService).enroll(STUDENT_ID, CLASS_ID, 1, null);
        verify(paymentCleanup).cancelPendingIntents(1);
        verify(notificationService).notifyParentUser(eq(ROOT), eq(PARENT_USER_ID), anyString(),
                contains("Little Stars"), isNull());
    }

    @Test
    void confirmOnline_alreadyEnrolled_stillConfirmsTheOrder() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PAID);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(reg));
        // false = đã đang học lớp này (idempotent): xác nhận thanh toán vẫn phải xong.
        when(enrollmentService.enroll(STUDENT_ID, CLASS_ID, 1, null)).thenReturn(false);
        when(moovPassKeyService.issueBundledForRegistration(any(), any())).thenReturn(List.of(1));

        var invoice = service.confirmChargePayment(charge(), "PAYOS", "txn-1", ROOT);

        assertThat(invoice).isPresent();
        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
    }

    @Test
    void cancelConfirmed_withdrawsTheEnrollmentWithTheReason_andCancelsLinks() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.CONFIRMED);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(reg));

        service.cancelConfirmed(1, ROOT, "Moved abroad");

        assertThat(reg.getStatus()).isEqualTo(RegistrationStatus.CANCELLED);
        verify(enrollmentService).withdraw(STUDENT_ID, CLASS_ID, "Moved abroad", null);
        verify(paymentCleanup).cancelPendingIntents(1);
        verify(moovPassKeyService).revokeBundledForRegistration(1, "Moved abroad");
    }

    @Test
    void confirmManualProof_doesNotNotifyTheParentTwice() {
        classWithCapacity(10);
        var reg = registration(1, RegistrationStatus.PAID);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(reg));
        when(moovPassKeyService.issueBundledForRegistration(any(), any())).thenReturn(List.of(1));

        service.confirmChargePaymentManual(charge(), new com.moovpark.moovparkbackend.models.ManualPaymentProof());

        // Luồng ảnh chuyển khoản đã có thông báo "đã xác nhận chuyển khoản" riêng.
        verify(notificationService, never()).notifyParentUser(any(), any(), any(), any(), any());
        verify(paymentCleanup).cancelPendingIntents(1);
    }

    @org.junit.jupiter.api.Test
    @org.junit.jupiter.api.DisplayName("TC-J-200: studentId không tồn tại → 404, không lưu đơn (không FK 500)")
    void saveRequestRejectsUnknownStudent() {
        classWithCapacity(10);
        var req = new com.moovpark.moovparkbackend.dto.request.RegistrationRequest(999999, CLASS_ID, null, null);

        org.junit.jupiter.api.Assertions.assertThrows(
                com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException.class,
                () -> service.saveRequest(req, ROOT));

        verify(registrationRepository, never()).save(any());
    }
}
