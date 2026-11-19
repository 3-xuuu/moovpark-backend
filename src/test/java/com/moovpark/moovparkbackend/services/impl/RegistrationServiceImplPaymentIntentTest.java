package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.CreatePaymentIntentRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Bước 1 (PayOS wiring tối thiểu): createPaymentIntent + applyOnlinePayment.
 * Trọng tâm: guard PAID-only, idempotency + amount-mismatch trong
 * applyOnlinePayment, và thứ tự lock (intent trước, registration sau) —
 * mirror PaymentServiceImplLockingTest (unit Mockito, không phải integration
 * test Postgres thật — xem javadoc file đó cho giới hạn phạm vi).
 */
class RegistrationServiceImplPaymentIntentTest {

    private RegistrationRequestRepository registrationRepository;
    private InvoiceRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private MoovPassKeyService moovPassKeyService;
    private RevenueLedgerService revenueLedgerService;
    private TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private TuitionPaymentGatewayResolver tuitionGatewayResolver;
    private StudentClassRepository studentClassRepository;
    private TuitionChargeRepository tuitionChargeRepository;
    private CallerContextService callerContextService;
    private FinanceSettingsService financeSettingsService;

    private RegistrationServiceImpl service;

    /** Mặc định caller trong các test không liên quan tới P0-11 (trần giảm giá). */
    private static final User OWNER = User.builder().id(1).build();
    private static final User STAFF = User.builder().id(2).build();

    @BeforeEach
    void setUp() {
        registrationRepository = mock(RegistrationRequestRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        moovPassKeyService = mock(MoovPassKeyService.class);
        revenueLedgerService = mock(RevenueLedgerService.class);
        tuitionPaymentIntentRepository = mock(TuitionPaymentIntentRepository.class);
        tuitionGatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        callerContextService = mock(CallerContextService.class);
        financeSettingsService = mock(FinanceSettingsService.class);
        // applyOnlinePayment quy đổi số tiền qua gateway của CHÍNH đơn (intent.provider).
        // GOTCHA: phải dựng gateway TRƯỚC rồi mới thenReturn — vndGateway() có when()
        // bên trong, gọi lồng trong thenReturn là Mockito ném UnfinishedStubbingException.
        TuitionPaymentGateway defaultGateway = vndGateway();
        when(tuitionGatewayResolver.gatewayFor(any())).thenReturn(defaultGateway);
        studentClassRepository = mock(StudentClassRepository.class);
        // Mặc định caller = chủ trường (không giới hạn) — các test không liên quan tới
        // P0-11 không phải quan tâm CallerContext. Test riêng cho staff tự stub lại.
        when(callerContextService.resolve(OWNER)).thenReturn(
                new CallerContext(42, 42, true, null, null, true, "Center", "Center"));
        when(callerContextService.resolve(STAFF)).thenReturn(
                new CallerContext(42, 42, true, 55, StaffRole.RECEPTION, false, "Center", "Center"));
        when(financeSettingsService.getForTree(any())).thenReturn(FinanceSettings.defaults());

        var renewalOfferRepository = mock(com.moovpark.moovparkbackend.repositories.RenewalOfferRepository.class);

        service = new RegistrationServiceImpl(
                registrationRepository,
                mock(StudentRepository.class),
                mock(ClassRepository.class),
                mock(ParentRepository.class),
                studentClassRepository,
                invoiceRepository,
                partnerRepository,
                mock(AttendanceRepository.class),
                mock(FileService.class),
                moovPassKeyService,
                revenueLedgerService,
                tuitionPaymentIntentRepository,
                tuitionChargeRepository,
                mock(com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository.class),
                tuitionGatewayResolver,
                mock(NotificationService.class),
                mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class),
                mock(BankAccountService.class),
                callerContextService, financeSettingsService,
                mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class),
                mock(com.moovpark.moovparkbackend.services.RegistrationPaymentCleanup.class),
                mock(com.moovpark.moovparkbackend.services.EnrollmentService.class),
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

        when(moovPassKeyService.issueBundledForRegistration(any(), any())).thenReturn(List.of(1));
    }

    private RegistrationRequest paidRegistration(Integer id, Integer partnerId) {
        return RegistrationRequest.builder()
                .id(id).studentId(10).classId(20).parentId(30).partnerId(partnerId)
                .status(RegistrationStatus.PAID)
                .build();
    }

    // ── createPaymentIntent ─────────────────────────────────────────────

    @Test
    void createPaymentIntent_rejectsWhenRegistrationNotPaid() {
        var registration = paidRegistration(1, 42);
        registration.setStatus(RegistrationStatus.PENDING);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));

        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(500_000), null, null, false, null, null, null, null);

        assertThatThrownBy(() -> service.createPaymentIntent(1, req, 42, OWNER))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionGatewayResolver);
        verifyNoInteractions(tuitionPaymentIntentRepository);
    }

    @Test
    void createPaymentIntent_savesIntentThenUsesItsIdAsOrderCode() {
        var registration = paidRegistration(1, 42);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));

        // WHY save trả về entity đã set id=999: giả lập BIGSERIAL identity
        // generation sau flush — orderCode gửi PayOS PHẢI là id này.
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(999L);
                    return i;
                });

        TuitionPaymentGateway gateway = vndGateway();
        Map<String, String> creds = Map.of("clientId", "c");
        when(tuitionGatewayResolver.resolveFor(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.createCheckout(any(), eq(creds)))
                .thenReturn(new TuitionCheckoutResult("https://payos/checkout/999", "qr-data", 999L, "link-1"));

        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(500_000), "Hoc phi thang 8", 4,
                false, null, null, null, null);

        var result = service.createPaymentIntent(1, req, 42, OWNER);

        assertThat(result.intentId()).isEqualTo(999L);
        assertThat(result.checkoutUrl()).isEqualTo("https://payos/checkout/999");
        assertThat(result.qrCode()).isEqualTo("qr-data");

        var checkoutReqCaptor = org.mockito.ArgumentCaptor.forClass(
                com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest.class);
        verify(gateway).createCheckout(checkoutReqCaptor.capture(), eq(creds));
        assertThat(checkoutReqCaptor.getValue().orderCode()).isEqualTo(999L);
        // amount ĐỔI Long -> BigDecimal (2026-09-07) — xem TuitionCheckoutRequest javadoc.
        assertThat(checkoutReqCaptor.getValue().amount()).isEqualByComparingTo("500000");
        assertThat(checkoutReqCaptor.getValue().currency()).isEqualTo("VND");

        verify(tuitionPaymentIntentRepository, times(2)).save(any(TuitionPaymentIntent.class));
    }

    @Test
    void createPaymentIntent_rootActingForBranch_keepsBranchOwnershipAndResolvesBranchGateway() {
        int rootId = 42;
        int branchId = 100;
        var registration = paidRegistration(1, branchId);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));

        var branch = new Partner();
        branch.setId(branchId);
        branch.setParentId(rootId);
        when(partnerRepository.findById(branchId)).thenReturn(Optional.of(branch));

        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent intent = inv.getArgument(0);
                    if (intent.getId() == null) intent.setId(999L);
                    return intent;
                });

        TuitionPaymentGateway gateway = vndGateway();
        Map<String, String> credentials = Map.of("clientId", "branch-or-root-fallback");
        when(tuitionGatewayResolver.resolveFor(branchId)).thenReturn(new Resolved(gateway, credentials));
        when(gateway.createCheckout(any(), eq(credentials)))
                .thenReturn(new TuitionCheckoutResult("https://payos/checkout/999", "qr-data", 999L, "link-1"));

        var request = new CreatePaymentIntentRequest(BigDecimal.valueOf(500_000), null, 4,
                false, null, null, null, null);

        service.createPaymentIntent(1, request, rootId, OWNER);

        verify(tuitionGatewayResolver).resolveFor(branchId);
        verify(tuitionPaymentIntentRepository, times(2)).save(argThat(intent ->
                Integer.valueOf(branchId).equals(intent.getPartnerId())));
    }

    // ── createPaymentIntent: P0-11 (Đợt D) staff gõ tay số tiền ─────────

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CHƯA có khoản thu, nhân viên gõ tay số tiền -> ForbiddenException")
    void createPaymentIntent_staffNoTuitionCharge_isForbidden() {
        var registration = paidRegistration(1, 42);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatus(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());

        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(500_000), null, null, false, null, null, null, null);

        assertThatThrownBy(() -> service.createPaymentIntent(1, req, 42, STAFF))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(tuitionGatewayResolver);
        verifyNoInteractions(tuitionPaymentIntentRepository);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên gõ số tiền giảm quá 20% giá gốc -> ForbiddenException")
    void createPaymentIntent_staffAmountExceedingDiscountCap_isForbidden() {
        var registration = paidRegistration(1, 42);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatus(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        // Giá gốc 1.000.000, staff gõ 700.000 = giảm 30% -> vượt trần 20%.
        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(700_000), "Ưu đãi", null, false, null, null, null, null);

        assertThatThrownBy(() -> service.createPaymentIntent(1, req, 42, STAFF))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(tuitionPaymentIntentRepository);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên gõ số tiền trong trần 20% kèm lý do -> tạo được link")
    void createPaymentIntent_staffAmountWithinDiscountCap_succeeds() {
        var registration = paidRegistration(1, 42);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatus(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(999L);
                    return i;
                });
        TuitionPaymentGateway gateway = vndGateway();
        Map<String, String> creds = Map.of("clientId", "c");
        when(tuitionGatewayResolver.resolveFor(42)).thenReturn(new Resolved(gateway, creds));
        when(gateway.createCheckout(any(), eq(creds)))
                .thenReturn(new TuitionCheckoutResult("https://payos/checkout/999", "qr-data", 999L, "link-1"));

        // Giá gốc 1.000.000, staff gõ 850.000 = giảm 15% -> trong trần 20%.
        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(850_000), "Học sinh cũ", null, false, null, null, null, null);

        var result = service.createPaymentIntent(1, req, 42, STAFF);

        assertThat(result.intentId()).isEqualTo(999L);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên giảm giá không lý do -> BusinessException")
    void createPaymentIntent_staffAmountDiscountWithoutReason_throws() {
        var registration = paidRegistration(1, 42);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatus(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        var req = new CreatePaymentIntentRequest(BigDecimal.valueOf(850_000), null, null, false, null, null, null, null);

        assertThatThrownBy(() -> service.createPaymentIntent(1, req, 42, STAFF))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionPaymentIntentRepository);
    }

    // ── applyOnlinePayment ──────────────────────────────────────────────

    @Test
    void applyOnlinePayment_intentNotFound_returnsFalse() {
        when(tuitionPaymentIntentRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        boolean applied = service.applyOnlinePayment(999L, 500_000L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(registrationRepository);
    }

    @Test
    void applyOnlinePayment_alreadyPaid_isIdempotent_returnsTrue_noDoubleApply() {
        var intent = TuitionPaymentIntent.builder()
                .id(999L).sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(1).partnerId(42)
                .amount(BigDecimal.valueOf(500_000))
                .status(TuitionPaymentIntentStatus.PAID)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(999L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(999L, 500_000L, "txn1", "PAYOS");

        assertThat(applied).isTrue();
        verifyNoInteractions(registrationRepository);
        verifyNoInteractions(revenueLedgerService);
        verify(tuitionPaymentIntentRepository, never()).save(any());
    }

    @Test
    void applyOnlinePayment_amountMismatch_returnsFalse_doesNotTouchRegistration() {
        var intent = TuitionPaymentIntent.builder()
                .id(999L).sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(1).partnerId(42)
                .amount(BigDecimal.valueOf(500_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(999L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(999L, 499_999L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(registrationRepository);
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PENDING);
    }

    @Test
    void applyOnlinePayment_registrationAlreadyConfirmed_returnsFalse_skipsDoubleIssue() {
        var intent = TuitionPaymentIntent.builder()
                .id(999L).sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(1).partnerId(42)
                .amount(BigDecimal.valueOf(500_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(999L)).thenReturn(Optional.of(intent));

        var registration = paidRegistration(1, 42);
        registration.setStatus(RegistrationStatus.CONFIRMED); // staff đã confirm tay trước
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));

        boolean applied = service.applyOnlinePayment(999L, 500_000L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(moovPassKeyService);
        verifyNoInteractions(revenueLedgerService);
    }

    @Test
    void applyOnlinePayment_success_locksIntentBeforeRegistration_thenConfirmsAndIssuesPass() {
        var intent = TuitionPaymentIntent.builder()
                .id(999L).sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(1).partnerId(42)
                .amount(BigDecimal.valueOf(500_000)).sessions(4).currencyCode("VND")
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(999L)).thenReturn(Optional.of(intent));

        var registration = paidRegistration(1, 42);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));

        boolean applied = service.applyOnlinePayment(999L, 500_000L, "FT001", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
        assertThat(intent.getPaidTransactionId()).isEqualTo("FT001");

        InOrder order = inOrder(tuitionPaymentIntentRepository, registrationRepository);
        order.verify(tuitionPaymentIntentRepository).findByIdForUpdate(999L);
        order.verify(registrationRepository).findByIdForUpdate(1);

        verify(invoiceRepository).save(argThat(inv ->
                "VND".equals(inv.getCurrencyCode())
                        && "PAYOS".equals(inv.getPaymentProvider()) && "FT001".equals(inv.getPaymentReference())
                        && inv.getPaymentProofUrl() == null && Integer.valueOf(42).equals(inv.getPartnerId())));
        verify(revenueLedgerService).recordRegistrationRevenue(eq(registration), any());
        verify(moovPassKeyService).issueBundledForRegistration(registration, 4);
        verify(tuitionPaymentIntentRepository).save(intent);
    }

    /**
     * Mock gateway GIỮ NGUYÊN luật mặc định của interface: chỉ thu VND, quy đổi nguyên
     * đồng. Cố ý {@code thenCallRealMethod} thay vì stub cứng true/giá trị — hai hàm đó
     * chính là luật tiền đang test, stub cứng thì test chỉ còn kiểm tra chính cái stub.
     */
    private static TuitionPaymentGateway vndGateway() {
        TuitionPaymentGateway g = mock(TuitionPaymentGateway.class);
        when(g.supportsCurrency(any())).thenCallRealMethod();
        when(g.toVendorAmount(any(), any())).thenCallRealMethod();
        return g;
    }

}
