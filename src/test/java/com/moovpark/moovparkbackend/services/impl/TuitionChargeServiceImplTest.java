package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.ClassTuitionPlan;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.RenewalOffer;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.TuitionPlan;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.ClassTuitionPlanRepository;
import com.moovpark.moovparkbackend.repositories.RenewalOfferRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPlanRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.RegistrationService;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: tính amount (override/discount/due date), guard VND, dedupe
 * intent, và idempotent/lock-order của applyOnlinePayment — xem
 * docs/TUITION_PLAN.md Pha 2.
 */
class TuitionChargeServiceImplTest {

    private TuitionChargeRepository tuitionChargeRepository;
    private TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private TuitionPlanRepository tuitionPlanRepository;
    private ClassTuitionPlanRepository classTuitionPlanRepository;
    private ClassRepository classRepository;
    private StudentRepository studentRepository;
    private RegistrationService registrationService;
    private TuitionPaymentGatewayResolver tuitionGatewayResolver;
    private CallerContextService callerContextService;
    private FinanceSettingsService financeSettingsService;
    private RenewalOfferRepository renewalOfferRepository;
    private com.moovpark.moovparkbackend.services.TenantClock clock;
    private com.moovpark.moovparkbackend.services.CohortProration cohortProration;
    private com.moovpark.moovparkbackend.services.TuitionCreditHoldService tuitionCreditHolds;

    private TuitionChargeServiceImpl service;

    private static final Integer PARTNER_ID = 10;
    /** Mặc định caller trong các test không liên quan tới P0-11 (trần giảm giá). */
    private static final User OWNER = User.builder().id(1).build();
    private static final User STAFF = User.builder().id(2).build();

    @BeforeEach
    void setUp() {
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        tuitionPaymentIntentRepository = mock(TuitionPaymentIntentRepository.class);
        tuitionPlanRepository = mock(TuitionPlanRepository.class);
        classTuitionPlanRepository = mock(ClassTuitionPlanRepository.class);
        classRepository = mock(ClassRepository.class);
        studentRepository = mock(StudentRepository.class);
        registrationService = mock(RegistrationService.class);
        tuitionGatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        callerContextService = mock(CallerContextService.class);
        financeSettingsService = mock(FinanceSettingsService.class);
        renewalOfferRepository = mock(RenewalOfferRepository.class);
        clock = mock(com.moovpark.moovparkbackend.services.TenantClock.class);
        cohortProration = mock(com.moovpark.moovparkbackend.services.CohortProration.class); // null = không theo buổi còn lại
        tuitionCreditHolds = mock(com.moovpark.moovparkbackend.services.TuitionCreditHoldService.class);
        when(clock.today(any())).thenAnswer(inv -> java.time.LocalDate.now());
        when(clock.toServer(any(), any())).thenAnswer(inv -> inv.getArgument(1));
        // Mặc định caller = chủ trường (không giới hạn) — các test không liên quan tới
        // P0-11 không phải quan tâm CallerContext. Test riêng cho staff cap tự stub lại.
        when(callerContextService.resolve(OWNER)).thenReturn(ownerContext());
        when(callerContextService.resolve(STAFF)).thenReturn(staffContext());
        when(financeSettingsService.getForTree(any())).thenReturn(FinanceSettings.defaults());
        // applyOnlinePayment quy đổi số tiền qua gateway của CHÍNH đơn (intent.provider).
        // GOTCHA: phải dựng gateway TRƯỚC rồi mới thenReturn — vndGateway() có when()
        // bên trong, gọi lồng trong thenReturn là Mockito ném UnfinishedStubbingException.
        TuitionPaymentGateway defaultGateway = vndGateway();
        when(tuitionGatewayResolver.gatewayFor(any())).thenReturn(defaultGateway);

        // 3 dep cuối chỉ phục vụ gửi thông báo cho phụ huynh (Pha 3) — mock rỗng là đủ,
        // notifyParentAboutCharge tự thoát sớm khi không tra được parent/tenant và nuốt
        // mọi lỗi, nên không test nào ở đây phụ thuộc vào chúng.
        service = new TuitionChargeServiceImpl(
                tuitionChargeRepository, tuitionPaymentIntentRepository, tuitionPlanRepository,
                classTuitionPlanRepository, classRepository, studentRepository, registrationService,
                tuitionGatewayResolver,
                mock(com.moovpark.moovparkbackend.repositories.ParentRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PartnerRepository.class),
                mock(com.moovpark.moovparkbackend.services.NotificationService.class),
                mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class),
                callerContextService, financeSettingsService,
                renewalOfferRepository, clock, cohortProration, tuitionCreditHolds,
                mock(org.springframework.transaction.PlatformTransactionManager.class));

        when(tuitionChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tuitionPaymentIntentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private RegistrationRequest paidRegistration() {
        return RegistrationRequest.builder()
                .id(1).studentId(100).parentId(200).classId(20).partnerId(PARTNER_ID)
                .status(RegistrationStatus.PAID).build();
    }

    private static CallerContext ownerContext() {
        return new CallerContext(PARTNER_ID, PARTNER_ID, true, null, null, true, "Center", "Center");
    }

    private static CallerContext staffContext() {
        return new CallerContext(PARTNER_ID, PARTNER_ID, true, 99, StaffRole.RECEPTION, false, "Center", "Center");
    }

    // ── generateForRegistration ─────────────────────────────────────────

    @Test
    void generateForRegistration_registrationNotPaid_throws() {
        var reg = RegistrationRequest.builder().id(1).partnerId(PARTNER_ID).status(RegistrationStatus.PENDING).build();
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(reg);

        assertThatThrownBy(() -> service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER))
                .isInstanceOf(BusinessException.class);
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    void generateForRegistration_alreadyHasActiveCharge_throws() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(1, TuitionChargeStatus.CANCELLED))
                .thenReturn(true);

        assertThatThrownBy(() -> service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER))
                .isInstanceOf(BusinessException.class);
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    void generateForRegistration_planFromAnotherPartner_throws() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(999).chargeType(TuitionChargeType.ONE_TIME)
                .price(BigDecimal.TEN).currencyCode("VND").build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));

        assertThatThrownBy(() -> service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void generateForRegistration_oneTime_noOverride_usesPlanPrice() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).name("Gói A")
                .chargeType(TuitionChargeType.ONE_TIME).price(BigDecimal.valueOf(2_400_000))
                .currencyCode("VND").dueDays(7).build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        var classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).className("Lớp A")
                .numberOfSessions(8).build();
        when(classRepository.findById(20)).thenReturn(Optional.of(classEntity));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(charge.getTotalAmount()).isEqualByComparingTo("2400000");
        assertThat(charge.getBaseAmount()).isEqualByComparingTo("2400000");
        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.DUE);
        assertThat(charge.getDueDate()).isEqualTo(java.time.LocalDate.now().plusDays(7));
        assertThat(charge.getCurrencyCode()).isEqualTo("VND");
    }

    @Test
    void generateForRegistration_midCohortEnrolment_chargesTheRemainingSessionsAndIssuesThatMany() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).name("Gói A")
                .chargeType(TuitionChargeType.ONE_TIME).price(BigDecimal.valueOf(3_600_000))
                .currencyCode("VND").build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        var classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).className("Lớp A").numberOfSessions(12).build();
        when(classRepository.findById(20)).thenReturn(Optional.of(classEntity));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());
        when(cohortProration.prorate(eq(classEntity), eq(PARTNER_ID), eq(BigDecimal.valueOf(3_600_000)), eq(12), eq("VND")))
                .thenReturn(new com.moovpark.moovparkbackend.services.CohortProration.Result(BigDecimal.valueOf(2_400_000), 8, 12));

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(charge.getBaseAmount()).isEqualByComparingTo("2400000");
        assertThat(charge.getTotalAmount()).isEqualByComparingTo("2400000");
        assertThat(charge.getSessions()).isEqualTo(8);
        assertThat(charge.getNote()).contains("8 of 12");
    }

    @Test
    void generateForRegistration_extendsTheSeatHoldToTheEndOfTheDueDate() {
        var registration = paidRegistration();
        registration.setHoldExpiresAt(java.time.LocalDateTime.now().plusHours(72));
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(registration);
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).name("Gói A")
                .chargeType(TuitionChargeType.ONE_TIME).price(BigDecimal.valueOf(2_400_000))
                .currencyCode("VND").dueDays(7).build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        when(classRepository.findById(20)).thenReturn(Optional.of(
                ClassEntity.builder().id(20).partnerId(PARTNER_ID).className("Lớp A").numberOfSessions(8).build()));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());

        service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(registration.getHoldExpiresAt())
                .isEqualTo(java.time.LocalDate.now().plusDays(7).atTime(23, 59, 59));
    }

    @Test
    void generateForRegistration_keepsALongerSeatHold() {
        var registration = paidRegistration();
        var longHold = java.time.LocalDate.now().plusDays(30).atStartOfDay();
        registration.setHoldExpiresAt(longHold);
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(registration);
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).name("Gói A")
                .chargeType(TuitionChargeType.ONE_TIME).price(BigDecimal.valueOf(2_400_000))
                .currencyCode("VND").dueDays(7).build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        when(classRepository.findById(20)).thenReturn(Optional.of(
                ClassEntity.builder().id(20).partnerId(PARTNER_ID).className("Lớp A").numberOfSessions(8).build()));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());

        service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(registration.getHoldExpiresAt()).isEqualTo(longHold);
    }

    @Test
    void generateForRegistration_override_winsOverPlanPrice() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).name("Gói A")
                .chargeType(TuitionChargeType.PER_SESSION).pricePerSession(BigDecimal.valueOf(300_000))
                .currencyCode("VND").build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        var classEntity = ClassEntity.builder().id(20).partnerId(PARTNER_ID).numberOfSessions(8).build();
        when(classRepository.findById(20)).thenReturn(Optional.of(classEntity));
        var link = ClassTuitionPlan.builder().classId(20).tuitionPlanId(5)
                .priceOverride(BigDecimal.valueOf(2_000_000)).build();
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.of(link));

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(charge.getBaseAmount()).isEqualByComparingTo("2000000"); // override, not 300k*8=2.4M
    }

    @Test
    void generateForRegistration_discount_clampedAtZero() {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).chargeType(TuitionChargeType.ONE_TIME)
                .price(BigDecimal.valueOf(100_000)).currencyCode("VND").build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        when(classRepository.findById(20)).thenReturn(Optional.of(ClassEntity.builder().id(20).partnerId(PARTNER_ID).build()));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, BigDecimal.valueOf(500_000), "khuyến mãi lớn", OWNER);

        assertThat(charge.getTotalAmount()).isEqualByComparingTo("0"); // không âm
        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("500000");
    }

    @Test
    void generateForRegistration_renewalEarlyBird_isAppliedBySystemAndSkipsTheStaffCap() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(2_000_000));
        when(renewalOfferRepository.findFirstByRegistrationRequestId(1))
                .thenReturn(Optional.of(RenewalOffer.builder().earlyBirdPercent(5).build()));

        // Nhân viên (không phải chủ) không nhập giảm giá nào; ưu đãi 5% vẫn được trừ.
        var charge = service.generateForRegistration(1, PARTNER_ID, 5, null, null, STAFF);

        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("100000");
        assertThat(charge.getTotalAmount()).isEqualByComparingTo("1900000");
        assertThat(charge.getDiscountReason()).contains("Early-bird renewal 5%");
    }

    @Test
    void generateForRegistration_renewalEarlyBird_addsToTheStaffDiscountAndKeepsItsReason() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(2_000_000));
        when(renewalOfferRepository.findFirstByRegistrationRequestId(1))
                .thenReturn(Optional.of(RenewalOffer.builder().earlyBirdPercent(10).build()));

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, BigDecimal.valueOf(50_000), "Anh chị em", OWNER);

        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("250000");
        assertThat(charge.getTotalAmount()).isEqualByComparingTo("1750000");
        assertThat(charge.getDiscountReason()).startsWith("Anh chị em; Early-bird renewal 10%");
    }

    @Test
    void generateForRegistration_offerWithoutEarlyBird_changesNothing() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(2_000_000));
        when(renewalOfferRepository.findFirstByRegistrationRequestId(1))
                .thenReturn(Optional.of(RenewalOffer.builder().build()));

        var charge = service.generateForRegistration(1, PARTNER_ID, 5, null, null, OWNER);

        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("0");
        assertThat(charge.getTotalAmount()).isEqualByComparingTo("2000000");
    }

    // ── generateForRegistration: P0-11 (Đợt D) trần giảm giá của nhân viên ──

    private void stubPlanAndClassWithBasePrice(BigDecimal basePrice) {
        when(registrationService.getOwnedRequest(1, PARTNER_ID)).thenReturn(paidRegistration());
        when(tuitionChargeRepository.existsByRegistrationRequestIdAndStatusNot(any(), any())).thenReturn(false);
        var plan = TuitionPlan.builder().id(5).partnerId(PARTNER_ID).chargeType(TuitionChargeType.ONE_TIME)
                .price(basePrice).currencyCode("VND").build();
        when(tuitionPlanRepository.findById(5)).thenReturn(Optional.of(plan));
        when(classRepository.findById(20)).thenReturn(Optional.of(ClassEntity.builder().id(20).partnerId(PARTNER_ID).build()));
        when(classTuitionPlanRepository.findByClassIdAndTuitionPlanId(20, 5)).thenReturn(Optional.empty());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11a: nhân viên giảm giá vượt trần 20% so với giá gói -> ForbiddenException")
    void generateForRegistration_staffDiscountExceedingCap_isForbidden() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(1_000_000));

        // Giảm 300.000 trên giá gốc 1.000.000 = 30% -> vượt trần 20%.
        assertThatThrownBy(() -> service.generateForRegistration(
                1, PARTNER_ID, 5, BigDecimal.valueOf(300_000), "Ưu đãi lớn", STAFF))
                .isInstanceOf(ForbiddenException.class);
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11b: nhân viên giảm giá trong trần 20% kèm lý do -> tạo được charge")
    void generateForRegistration_staffDiscountWithinCap_succeeds() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(1_000_000));

        // Giảm 150.000 trên giá gốc 1.000.000 = 15% -> trong trần 20%.
        var charge = service.generateForRegistration(
                1, PARTNER_ID, 5, BigDecimal.valueOf(150_000), "Học sinh cũ", STAFF);

        assertThat(charge.getDiscountAmount()).isEqualByComparingTo("150000");
        assertThat(charge.getTotalAmount()).isEqualByComparingTo("850000");
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11c: nhân viên giảm giá không kèm lý do -> BusinessException")
    void generateForRegistration_staffDiscountWithoutReason_throws() {
        stubPlanAndClassWithBasePrice(BigDecimal.valueOf(1_000_000));

        assertThatThrownBy(() -> service.generateForRegistration(
                1, PARTNER_ID, 5, BigDecimal.valueOf(150_000), null, STAFF))
                .isInstanceOf(BusinessException.class);
        verify(tuitionChargeRepository, never()).save(any());
    }

    // ── createPaymentIntentForParent ────────────────────────────────────

    private TuitionCharge dueCharge() {
        return TuitionCharge.builder().id(1).partnerId(PARTNER_ID).parentId(200)
                .totalAmount(BigDecimal.valueOf(1_000_000)).currencyCode("VND")
                .status(TuitionChargeStatus.DUE).build();
    }

    @Test
    void createPaymentIntentForParent_wrongParent_forbidden() {
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(dueCharge()));

        assertThatThrownBy(() -> service.createPaymentIntentForParent(1, 999))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void createPaymentIntentForParent_notDue_throws() {
        var charge = dueCharge();
        charge.setStatus(TuitionChargeStatus.PAID);
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(charge));

        assertThatThrownBy(() -> service.createPaymentIntentForParent(1, 200))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createPaymentIntentForParent_currencyGatewayCannotCollect_throws() {
        // ĐỔI 2026-09-07: guard hỏi vendor thay vì so chuỗi "VND" cứng, nên resolver
        // được gọi TRƯỚC guard (phải biết vendor mới biết nó thu được gì).
        var charge = dueCharge();
        charge.setCurrencyCode("SGD");
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(charge));
        TuitionPaymentGateway gateway = vndGateway();
        when(tuitionGatewayResolver.resolveFor(any()))
                .thenReturn(new TuitionPaymentGatewayResolver.Resolved(gateway, Map.of()));

        assertThatThrownBy(() -> service.createPaymentIntentForParent(1, 200))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SGD");
        verify(tuitionPaymentIntentRepository, never()).save(any());
    }

    @Test
    void createPaymentIntentForParent_dedupe_reusesExistingPendingIntent() {
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(dueCharge()));
        var existing = TuitionPaymentIntent.builder().id(999L).checkoutUrl("https://pay.example/999").build();
        when(tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        eq(TuitionPaymentSourceType.TUITION_CHARGE), eq(1), eq(TuitionPaymentIntentStatus.PENDING), any()))
                .thenReturn(Optional.of(existing));

        var result = service.createPaymentIntentForParent(1, 200);

        assertThat(result.intentId()).isEqualTo(999L);
        assertThat(result.checkoutUrl()).isEqualTo("https://pay.example/999");
        // Chỉ kiểm cổng còn ACTIVE (TC-E-12), không tạo intent mới.
        verify(tuitionGatewayResolver).resolveFor(any());
        verify(tuitionPaymentIntentRepository, never()).save(any());
    }

    @Test
    void createPaymentIntentForParent_dedupe_gatewayDisconnected_doesNotReserveOldLink() {
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(dueCharge()));
        var existing = TuitionPaymentIntent.builder().id(999L).checkoutUrl("https://pay.example/999").build();
        when(tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        eq(TuitionPaymentSourceType.TUITION_CHARGE), eq(1), eq(TuitionPaymentIntentStatus.PENDING), any()))
                .thenReturn(Optional.of(existing));
        when(tuitionGatewayResolver.resolveFor(any()))
                .thenThrow(new BusinessException("The tuition payment gateway is temporarily suspended."));

        assertThatThrownBy(() -> service.createPaymentIntentForParent(1, 200))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("suspended");
    }

    @Test
    void createPaymentIntentForParent_noExisting_createsNewIntentViaGateway() {
        when(tuitionChargeRepository.findById(1)).thenReturn(Optional.of(dueCharge()));
        when(tuitionPaymentIntentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(any(), any(), any(), any()))
                .thenReturn(Optional.empty());

        var gateway = vndGateway();
        when(gateway.provider()).thenReturn(TuitionPaymentProvider.PAYOS);
        when(gateway.createCheckout(any(), any())).thenReturn(
                new TuitionCheckoutResult("https://pay.example/new", "emv-qr", 1L, "link-1"));
        when(tuitionGatewayResolver.resolveFor(PARTNER_ID))
                .thenReturn(new TuitionPaymentGatewayResolver.Resolved(gateway, Map.of()));

        var result = service.createPaymentIntentForParent(1, 200);

        assertThat(result.checkoutUrl()).isEqualTo("https://pay.example/new");
        verify(tuitionPaymentIntentRepository, times(2)).save(any()); // save id-only, then save with checkoutUrl
    }

    // ── applyOnlinePayment ───────────────────────────────────────────────

    @Test
    void applyOnlinePayment_intentAlreadyPaid_idempotentTrue() {
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PAID).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));

        assertThat(service.applyOnlinePayment(1L, 1000L, "tx1", "PAYOS")).isTrue();
        verifyNoInteractions(tuitionChargeRepository);
    }

    @Test
    void applyOnlinePayment_amountMismatch_returnsFalse() {
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));

        assertThat(service.applyOnlinePayment(1L, 999_999L, "tx1", "PAYOS")).isFalse();
        verifyNoInteractions(tuitionChargeRepository);
    }

    @Test
    void applyOnlinePayment_chargeNotDue_returnsFalse() {
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(1_000_000)).sourceRefId(1).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));
        var charge = dueCharge();
        charge.setStatus(TuitionChargeStatus.CANCELLED);
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(charge));

        assertThat(service.applyOnlinePayment(1L, 1_000_000L, "tx1", "PAYOS")).isFalse();
        verifyNoInteractions(registrationService);
    }

    @Test
    void applyOnlinePayment_registrationNoLongerPaid_returnsFalse() {
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(1_000_000)).sourceRefId(1).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(dueCharge()));
        when(registrationService.confirmChargePayment(any(), any(), any(), any())).thenReturn(Optional.empty());

        assertThat(service.applyOnlinePayment(1L, 1_000_000L, "tx1", "PAYOS")).isFalse();
        verify(tuitionChargeRepository, never()).save(any());
    }

    // ── applyManualPayment (chuyển khoản tay) ─────────────────────────────

    @Test
    void applyManualPayment_chargeNotFound_returnsFalse() {
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.empty());
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("url").build();

        assertThat(service.applyManualPayment(1, proof)).isFalse();
    }

    @Test
    void applyManualPayment_chargeNotDue_returnsFalse() {
        var charge = dueCharge();
        charge.setStatus(TuitionChargeStatus.CANCELLED);
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(charge));
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("url").build();

        assertThat(service.applyManualPayment(1, proof)).isFalse();
        verifyNoInteractions(registrationService);
    }

    @Test
    void applyManualPayment_registrationNoLongerPaid_returnsFalse() {
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(dueCharge()));
        when(registrationService.confirmChargePaymentManual(any(), any())).thenReturn(Optional.empty());
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("url").build();

        assertThat(service.applyManualPayment(1, proof)).isFalse();
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    void applyManualPayment_success_settlesChargeUsingManualEvidence() {
        var charge = dueCharge();
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(charge));
        var invoice = Invoice.builder().id(777).build();
        var bankSnapshot = new com.moovpark.moovparkbackend.models.BankAccount(
                "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436");
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("https://cdn/proof.jpg").bankAccountSnapshot(bankSnapshot).build();
        when(registrationService.confirmChargePaymentManual(charge, proof))
                .thenReturn(Optional.of(invoice));

        assertThat(service.applyManualPayment(1, proof)).isTrue();

        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(charge.getInvoiceId()).isEqualTo(777);
        // KHÔNG được gọi nhánh online — 2 luồng loại trừ nhau.
        verify(registrationService, never()).confirmChargePayment(any(), any(), any(), any());
    }

    @Test
    void applyOnlinePayment_success_settlesChargeAndIntent() {
        // L5: merchant đã tạo link (42) phải đi tới invoice làm "người giữ tiền".
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(1_000_000)).sourceRefId(1).gatewayPartnerId(42).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));
        var charge = dueCharge();
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(charge));
        var invoice = Invoice.builder().id(555).build();
        when(registrationService.confirmChargePayment(charge, "PAYOS", "tx1", 42)).thenReturn(Optional.of(invoice));

        assertThat(service.applyOnlinePayment(1L, 1_000_000L, "tx1", "PAYOS")).isTrue();

        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(charge.getInvoiceId()).isEqualTo(555);
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
    }

    // ── applyOnlinePayment với hold tín dụng online (V119) ────────────────

    private static TuitionCreditHoldService.Hold hold(long intentId, int chargeId, String status) {
        return new TuitionCreditHoldService.Hold(intentId, chargeId, PARTNER_ID, 100, "VND",
                BigDecimal.valueOf(300_000), "a".repeat(64), status,
                LocalDateTime.now().plusMinutes(30), 7, List.of());
    }

    private TuitionPaymentIntent mixedIntent() {
        var intent = TuitionPaymentIntent.builder().id(1L).status(TuitionPaymentIntentStatus.PENDING)
                .amount(BigDecimal.valueOf(700_000)).sourceRefId(1).gatewayPartnerId(42).build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(intent));
        when(tuitionChargeRepository.findByIdForUpdate(1)).thenReturn(Optional.of(dueCharge()));
        return intent;
    }

    @Test
    void applyOnlinePayment_holdConsumed_settlesMixedInvoiceWithCreditEvidence() {
        var intent = mixedIntent();
        var hold = hold(1L, 1, "ACTIVE");
        when(tuitionCreditHolds.current(1L)).thenReturn(hold);
        when(tuitionCreditHolds.consume(eq(intent), any(), eq(7))).thenReturn(hold);
        var invoice = Invoice.builder().id(555).build();
        when(registrationService.confirmChargePaymentMixed(any(), any(), any())).thenReturn(Optional.of(invoice));

        assertThat(service.applyOnlinePayment(1L, 700_000L, "tx1", "PAYOS")).isTrue();

        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
        // The credit path must not fall back to the cash-only invoice writer.
        verify(registrationService, never()).confirmChargePayment(any(), any(), any(), any());
    }

    @Test
    void applyOnlinePayment_mixedInvoiceMissing_throwsSoTransactionRollsBack() {
        var intent = mixedIntent();
        var hold = hold(1L, 1, "ACTIVE");
        when(tuitionCreditHolds.current(1L)).thenReturn(hold);
        when(tuitionCreditHolds.consume(eq(intent), any(), eq(7))).thenReturn(hold);
        when(registrationService.confirmChargePaymentMixed(any(), any(), any())).thenReturn(Optional.empty());

        // Throw so the transaction rolls back the consumed hold; the dispatcher catches it and records
        // the captured money as unapplied (P1-3).
        assertThatThrownBy(() -> service.applyOnlinePayment(1L, 700_000L, "tx1", "PAYOS"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("hoàn tác khoản tín dụng");
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PENDING);
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    void applyOnlinePayment_releasedHold_returnsFalseWithoutSettling() {
        when(tuitionCreditHolds.current(1L)).thenReturn(hold(1L, 1, "RELEASED"));
        mixedIntent();
        when(tuitionCreditHolds.consume(any(), any(), any())).thenReturn(null);

        assertThat(service.applyOnlinePayment(1L, 700_000L, "tx1", "PAYOS")).isFalse();
        verify(registrationService, never()).confirmChargePaymentMixed(any(), any(), any());
        verify(tuitionChargeRepository, never()).save(any());
    }

    @Test
    void applyOnlinePayment_unknownProvider_keepsHoldActiveBeforeConsuming() {
        mixedIntent();
        when(tuitionCreditHolds.current(1L)).thenReturn(hold(1L, 1, "ACTIVE"));

        assertThat(service.applyOnlinePayment(1L, 700_000L, "tx1", "SEPAY")).isFalse();
        // Ordering matters: no credit may be debited before the invoice method is known.
        verify(tuitionCreditHolds, never()).consume(any(), any(), any());
        verify(tuitionChargeRepository, never()).save(any());
    }

    /**
     * Mock gateway GIỮ NGUYÊN luật mặc định của interface: chỉ thu VND, quy đổi nguyên
     * đồng. Cố ý {@code thenCallRealMethod} thay vì stub cứng true/giá trị — hai hàm đó
     * chính là luật tiền đang test, stub cứng thì test chỉ còn kiểm tra chính cái stub.
     */    private static TuitionPaymentGateway vndGateway() {
        TuitionPaymentGateway g = mock(TuitionPaymentGateway.class);
        when(g.supportsCurrency(any())).thenCallRealMethod();
        when(g.toVendorAmount(any(), any())).thenCallRealMethod();
        return g;
    }

}
