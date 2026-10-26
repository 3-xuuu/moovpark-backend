package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.ApproveRequest;
import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.RejectRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: staff phải duyệt TRƯỚC khi phụ huynh trả được tiền, giá được chốt
 * lúc duyệt (không phải lúc phụ huynh xin), và nhánh áp tiền cộng đúng số buổi
 * đã duyệt — sai một trong ba là mất tiền thật hoặc cộng buổi sai.
 */
class MoovPassTopUpServiceImplTest {

    private static final int KEY_ID = 77;
    private static final int PARTNER_ID = 11;
    private static final int PARENT_ID = 900;
    private static final int REQUEST_ID = 200;
    private static final long INTENT_ID = 501L;

    private MoovPassKeyRepository keyRepository;
    private PartnerRepository partnerRepository;
    private ParentRepository parentRepository;
    private CenterKeyConfigRepository keyConfigRepository;
    private MoovPassTopUpRequestRepository requestRepository;
    private TuitionPaymentIntentRepository intentRepository;
    private TuitionPaymentGatewayResolver gatewayResolver;
    private RevenueLedgerService revenueLedgerService;
    private InvoiceRepository invoiceRepository;
    private NotificationRepository notificationRepository;
    private NotificationService notificationService;
    private CallerContextService callerContextService;
    private FinanceSettingsService financeSettingsService;
    private com.moovpark.moovparkbackend.services.SessionPriceResolver sessionPriceResolver;

    private MoovPassTopUpServiceImpl service;

    /** Mặc định caller trong các test không liên quan tới P0-11 (trần giảm giá). */
    private static final User STAFF = User.builder().id(55).build();
    private static final User OWNER = User.builder().id(1).build();

    @BeforeEach
    void setUp() {
        keyRepository = mock(MoovPassKeyRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        parentRepository = mock(ParentRepository.class);
        keyConfigRepository = mock(CenterKeyConfigRepository.class);
        requestRepository = mock(MoovPassTopUpRequestRepository.class);
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        gatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        revenueLedgerService = mock(RevenueLedgerService.class);
        invoiceRepository = mock(InvoiceRepository.class);
        notificationRepository = mock(NotificationRepository.class);
        notificationService = mock(NotificationService.class);
        callerContextService = mock(CallerContextService.class);
        financeSettingsService = mock(FinanceSettingsService.class);
        // Mặc định caller = staff (id 55, khớp giá trị approvedBy các test cũ đã
        // dùng). Test riêng cho P0-11 tự stub OWNER khi cần không giới hạn.
        when(callerContextService.resolve(STAFF)).thenReturn(
                new CallerContext(PARTNER_ID, PARTNER_ID, true, 99, StaffRole.RECEPTION, false, "Center", "Center"));
        when(callerContextService.resolve(OWNER)).thenReturn(
                new CallerContext(PARTNER_ID, PARTNER_ID, true, null, null, true, "Center", "Center"));
        when(financeSettingsService.getForTree(any())).thenReturn(FinanceSettings.defaults());
        // Mặc định lớp không có gói học phí → giá/buổi rơi về giá thẻ chung của trung tâm (hành vi cũ).
        sessionPriceResolver = mock(com.moovpark.moovparkbackend.services.SessionPriceResolver.class);
        when(sessionPriceResolver.unitPriceFor(any(), any())).thenAnswer(inv -> inv.getArgument(1));

        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gateway.toVendorAmount(any(), any())).thenCallRealMethod();
        when(gatewayResolver.gatewayFor(any())).thenReturn(gateway);

        service = new MoovPassTopUpServiceImpl(
                keyRepository, partnerRepository, parentRepository, keyConfigRepository,
                requestRepository, intentRepository, gatewayResolver, revenueLedgerService,
                invoiceRepository, notificationRepository, notificationService,
                mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class),
                callerContextService, financeSettingsService,
                mock(com.moovpark.moovparkbackend.services.DelegationGuard.class),
                mock(com.moovpark.moovparkbackend.services.SessionLedgerService.class),
                sessionPriceResolver);

        when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(keyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(intentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(invoiceRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ── requestTopUp: phụ huynh XIN, chưa có giá nào chốt ──────────────

    @Test
    void approvedPaymentQueueIncludesReviewedChildrenButNotPendingRequests() {
        Partner child = Partner.builder().parentId(PARTNER_ID).build();
        child.setId(12);
        when(partnerRepository.findByParentId(PARTNER_ID)).thenReturn(List.of(child));
        var approved = approvedRequest(5, "1000000");
        when(requestRepository.findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                List.of(PARTNER_ID, 12), MoovPassTopUpRequestStatus.APPROVED)).thenReturn(List.of(approved));
        when(keyRepository.findAllById(List.of(KEY_ID))).thenReturn(List.of(sessionPassKey(4)));

        var rows = service.listApprovedForPartner(PARTNER_ID);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).status()).isEqualTo("APPROVED");
        assertThat(rows.get(0).totalAmount()).isEqualByComparingTo("1000000");
        verify(requestRepository).findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                List.of(PARTNER_ID, 12), MoovPassTopUpRequestStatus.APPROVED);
        verify(requestRepository, never()).findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                any(), eq(MoovPassTopUpRequestStatus.PENDING));
    }

    @Test
    void requestTopUp_createsPendingRequestWithNoPriceCommitted() {
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(requestRepository.existsByMoovPassKeyIdAndStatusIn(eq(KEY_ID), any())).thenReturn(false);

        var summary = service.requestTopUp(KEY_ID, PARENT_ID, 10);

        assertThat(summary.status()).isEqualTo("PENDING");
        assertThat(summary.requestedSessions()).isEqualTo(10);
        // Chưa staff duyệt = chưa có giá nào — đây là điểm khác biệt cốt lõi so với
        // bản tự phục vụ cũ (đã bỏ).
        assertThat(summary.approvedSessions()).isNull();
        assertThat(summary.totalAmount()).isNull();
        verify(notificationRepository).save(any()); // báo staff
    }

    @Test
    void requestTopUp_existingActiveRequest_isRejected() {
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(requestRepository.existsByMoovPassKeyIdAndStatusIn(eq(KEY_ID), any())).thenReturn(true);

        assertThatThrownBy(() -> service.requestTopUp(KEY_ID, PARENT_ID, 10))
                .isInstanceOf(BusinessException.class);
        verify(requestRepository, never()).save(any());
    }

    @Test
    void requestTopUp_wrongParent_isForbidden() {
        var key = sessionPassKey(4);
        key.setParentId(999);
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));

        assertThatThrownBy(() -> service.requestTopUp(KEY_ID, PARENT_ID, 10))
                .isInstanceOf(ForbiddenException.class);
    }

    // ── approve: staff CHỐT giá, KHÔNG cộng buổi ngay ──────────────────

    @Test
    void approve_snapshotsCurrentPriceAndMovesToApproved_withoutAddingSessionsYet() {
        var request = pendingRequest(10);
        var key = sessionPassKey(4);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        var summary = service.approve(REQUEST_ID, PARTNER_ID, STAFF, new ApproveRequest(8, null, null));

        assertThat(summary.status()).isEqualTo("APPROVED");
        assertThat(summary.approvedSessions()).isEqualTo(8);
        assertThat(summary.unitPrice()).isEqualByComparingTo("200000");
        assertThat(summary.totalAmount()).isEqualByComparingTo("1600000"); // 8 × 200.000
        // Duyệt chỉ CHỐT giá — cộng buổi chỉ xảy ra sau khi cổng xác nhận đã thu tiền.
        assertThat(key.getRemainingSessions()).isEqualTo(4);
        verify(keyRepository, never()).save(any());
    }

    @Test
    void approve_usesTheClassTuitionPlanPriceInsteadOfTheCenterWidePrice() {
        var request = pendingRequest(10);
        var key = sessionPassKey(4);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(key));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("150000")));
        // A3-02: lớp IELTS có gói 300.000đ/buổi, giá thẻ chung của trung tâm chỉ 150.000đ.
        when(sessionPriceResolver.unitPriceFor(eq(key), any())).thenReturn(new BigDecimal("300000"));

        var summary = service.approve(REQUEST_ID, PARTNER_ID, STAFF, new ApproveRequest(10, null, null));

        assertThat(summary.unitPrice()).isEqualByComparingTo("300000");
        assertThat(summary.totalAmount()).isEqualByComparingTo("3000000"); // 10 × 300.000, không phải 1.500.000
    }

    @Test
    void approve_appliesDiscount_reducesTotalNotBase() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        var summary = service.approve(REQUEST_ID, PARTNER_ID, STAFF,
                new ApproveRequest(8, new BigDecimal("100000"), "Học sinh cũ"));

        assertThat(summary.baseAmount()).isEqualByComparingTo("1600000");
        assertThat(summary.discountAmount()).isEqualByComparingTo("100000");
        assertThat(summary.totalAmount()).isEqualByComparingTo("1500000");
    }

    @Test
    void approve_discountExceedsBase_isRejected() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        assertThatThrownBy(() -> service.approve(REQUEST_ID, PARTNER_ID, STAFF,
                new ApproveRequest(8, new BigDecimal("9999999"), "quá tay")))
                .isInstanceOf(BusinessException.class);
    }

    // ── approve: P0-11 (Đợt D) trần giảm giá của nhân viên ─────────────

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: nhân viên giảm giá vượt trần 20% so với giá gốc -> ForbiddenException")
    void approve_staffDiscountExceedingCap_isForbidden() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        // Giá gốc = 8 × 200.000 = 1.600.000. Giảm 400.000 = 25% -> vượt trần 20%.
        assertThatThrownBy(() -> service.approve(REQUEST_ID, PARTNER_ID, STAFF,
                new ApproveRequest(8, new BigDecimal("400000"), "Ưu đãi lớn")))
                .isInstanceOf(ForbiddenException.class);
        verify(requestRepository, never()).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: nhân viên giảm giá không kèm lý do -> BusinessException")
    void approve_staffDiscountWithoutReason_throws() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        assertThatThrownBy(() -> service.approve(REQUEST_ID, PARTNER_ID, STAFF,
                new ApproveRequest(8, new BigDecimal("100000"), null)))
                .isInstanceOf(BusinessException.class);
        verify(requestRepository, never()).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: chủ trường giảm giá vượt 20% vẫn được (không giới hạn)")
    void approve_ownerDiscountExceedingStaffCap_isNotBlocked() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.of(sessionConfig("200000")));

        // Giảm 800.000 trên giá gốc 1.600.000 = 50% -> vượt xa trần nhân viên,
        // nhưng chủ trường không bị giới hạn.
        var summary = service.approve(REQUEST_ID, PARTNER_ID, OWNER,
                new ApproveRequest(8, new BigDecimal("800000"), "Khuyến mãi khai trương"));

        assertThat(summary.discountAmount()).isEqualByComparingTo("800000");
        assertThat(summary.totalAmount()).isEqualByComparingTo("800000");
    }

    @Test
    void approve_noPriceConfigured_isRejected() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(centerPartner()));
        when(keyConfigRepository.findByCenterIdAndPassTypeAndEffectiveToIsNull(any(), eq(3)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(REQUEST_ID, PARTNER_ID, STAFF, new ApproveRequest(8, null, null)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void approve_alreadyDecided_isRejected() {
        var request = pendingRequest(10);
        request.setStatus(MoovPassTopUpRequestStatus.APPROVED);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.approve(REQUEST_ID, PARTNER_ID, STAFF, new ApproveRequest(8, null, null)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void approve_wrongCenter_isForbidden() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(
                Partner.builder().id(PARTNER_ID).parentId(null).build()));

        assertThatThrownBy(() -> service.approve(REQUEST_ID, 999, STAFF, new ApproveRequest(8, null, null)))
                .isInstanceOf(ForbiddenException.class);
    }

    // ── reject ──────────────────────────────────────────────────────────

    @Test
    void reject_movesToRejected_withReason() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findById(KEY_ID)).thenReturn(Optional.of(sessionPassKey(4)));

        var summary = service.reject(REQUEST_ID, PARTNER_ID, new RejectRequest("Học viên đã nghỉ"));

        assertThat(summary.status()).isEqualTo("REJECTED");
        assertThat(summary.rejectReason()).isEqualTo("Học viên đã nghỉ");
    }

    @Test
    void reject_alreadyApproved_isRejected() {
        var request = pendingRequest(10);
        request.setStatus(MoovPassTopUpRequestStatus.APPROVED);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.reject(REQUEST_ID, PARTNER_ID, new RejectRequest("đổi ý")))
                .isInstanceOf(BusinessException.class);
    }

    // ── createPaymentIntent: chỉ khi APPROVED ──────────────────────────

    @Test
    void createPaymentIntent_pendingRequest_isRejected() {
        var request = pendingRequest(10);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.createPaymentIntent(REQUEST_ID, PARENT_ID))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(gatewayResolver);
    }

    @Test
    void createPaymentIntent_rejectedRequest_isRejected() {
        var request = pendingRequest(10);
        request.setStatus(MoovPassTopUpRequestStatus.REJECTED);
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.createPaymentIntent(REQUEST_ID, PARENT_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void createPaymentIntent_wrongParent_isForbidden() {
        var request = approvedRequest(8, "1600000");
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.createPaymentIntent(REQUEST_ID, 12345))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void createPaymentIntent_approved_createsIntentUsingCommittedAmount() {
        var request = approvedRequest(8, "1600000");
        when(requestRepository.findById(REQUEST_ID)).thenReturn(Optional.of(request));
        when(intentRepository.findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                any(), any(), any(), any())).thenReturn(Optional.empty());

        TuitionPaymentGateway gateway = mock(TuitionPaymentGateway.class);
        when(gateway.provider()).thenReturn(TuitionPaymentProvider.PAYOS);
        when(gateway.supportsCurrency("VND")).thenReturn(true);
        when(gateway.createCheckout(any(), any())).thenReturn(
                new com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult(
                        "https://checkout", "qr", 1L, "link1"));
        when(gatewayResolver.resolveFor(PARTNER_ID))
                .thenReturn(new TuitionPaymentGatewayResolver.Resolved(gateway, java.util.Map.of()));

        var result = service.createPaymentIntent(REQUEST_ID, PARENT_ID);

        assertThat(result.checkoutUrl()).isEqualTo("https://checkout");
        var captor = org.mockito.ArgumentCaptor.forClass(TuitionPaymentIntent.class);
        verify(intentRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getAmount()).isEqualByComparingTo("1600000");
        assertThat(captor.getValue().getSourceType()).isEqualTo(TuitionPaymentSourceType.MOOVPASS_TOPUP);
        assertThat(captor.getValue().getSourceRefId()).isEqualTo(REQUEST_ID);
    }

    // ── applyOnlinePayment: nhánh ÁP TIỀN sau webhook ──────────────────

    // ── applyManualPayment (chuyển khoản tay) ─────────────────────────────

    @Test
    void applyManualPayment_requestNotApproved_returnsFalse() {
        var request = pendingRequest(10); // PENDING, chưa duyệt — chưa có giá nào chốt
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("url").build();

        assertThat(service.applyManualPayment(REQUEST_ID, proof)).isFalse();
        verify(keyRepository, never()).save(any());
    }

    @Test
    void applyManualPayment_alreadyPaid_isIdempotent() {
        var request = approvedRequest(8, "1600000");
        request.setStatus(MoovPassTopUpRequestStatus.PAID);
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("url").build();

        assertThat(service.applyManualPayment(REQUEST_ID, proof)).isTrue();
        verify(keyRepository, never()).save(any());
    }

    @Test
    void applyManualPayment_success_addsApprovedSessionsUsingProofEvidence() {
        var request = approvedRequest(8, "1600000");
        var key = sessionPassKey(4);
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findByIdForUpdate(KEY_ID)).thenReturn(Optional.of(key));
        var bankSnapshot = new com.moovpark.moovparkbackend.models.BankAccount(
                "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436");
        var proof = com.moovpark.moovparkbackend.models.ManualPaymentProof.builder()
                .id(9).proofUrl("https://cdn/proof.jpg").bankAccountSnapshot(bankSnapshot)
                .bankOwnerPartnerId(55).build();

        assertThat(service.applyManualPayment(REQUEST_ID, proof)).isTrue();

        // Cộng đúng approvedSessions (8), KHÔNG phải requestedSessions (10) —
        // cùng bất biến đã khoá ở applyOnlinePayment.
        assertThat(key.getRemainingSessions()).isEqualTo(12);
        var lockedWrites = inOrder(requestRepository, keyRepository);
        lockedWrites.verify(requestRepository).findByIdForUpdate(REQUEST_ID);
        lockedWrites.verify(keyRepository).findByIdForUpdate(KEY_ID);
        lockedWrites.verify(keyRepository).save(key);
        verify(keyRepository, never()).findById(KEY_ID);
        assertThat(request.getStatus()).isEqualTo(MoovPassTopUpRequestStatus.PAID);
        // L5: tiền nằm ở chủ STK đã chốt lúc PH nộp ảnh.
        verify(revenueLedgerService).recordMoovPassTopUp(eq(key), eq(new BigDecimal("1600000")), anyString(), eq(55), eq("VND"));

        var invoiceCaptor = org.mockito.ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());
        assertThat(invoiceCaptor.getValue().getCustodianNodeId()).isEqualTo(55);
        assertThat(invoiceCaptor.getValue().getCurrencyCode()).isEqualTo("VND");
        // Bằng chứng là ảnh + STK snapshot — KHÔNG phải provider/reference (2 nhánh
        // loại trừ nhau, mirror RegistrationServiceImpl.PaymentEvidence).
        assertThat(invoiceCaptor.getValue().getPaymentProofUrl()).isEqualTo("https://cdn/proof.jpg");
        assertThat(invoiceCaptor.getValue().getBankInfoSnapshot()).isEqualTo(bankSnapshot);
        assertThat(invoiceCaptor.getValue().getPaymentProvider()).isNull();
    }

    @Test
    void applyOnlinePayment_success_addsApprovedSessionsAndMarksPaid() {
        var request = approvedRequest(8, "1600000");
        var key = sessionPassKey(4);
        var intent = pendingIntent(8, "1600000");
        intent.setGatewayPartnerId(66);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(intent));
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findByIdForUpdate(KEY_ID)).thenReturn(Optional.of(key));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 1_600_000L, "FT123", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(key.getRemainingSessions()).isEqualTo(12);
        var lockedWrites = inOrder(requestRepository, keyRepository);
        lockedWrites.verify(requestRepository).findByIdForUpdate(REQUEST_ID);
        lockedWrites.verify(keyRepository).findByIdForUpdate(KEY_ID);
        lockedWrites.verify(keyRepository).save(key);
        verify(keyRepository, never()).findById(KEY_ID); // 4 + 8, KHÔNG phải 4+10 (requested)
        assertThat(request.getStatus()).isEqualTo(MoovPassTopUpRequestStatus.PAID);
        // L5: tiền nằm ở merchant đã tạo link.
        verify(revenueLedgerService).recordMoovPassTopUp(eq(key), eq(new BigDecimal("1600000")), anyString(), eq(66), eq("VND"));

        var invoiceCaptor = org.mockito.ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(invoiceCaptor.capture());
        assertThat(invoiceCaptor.getValue().getCustodianNodeId()).isEqualTo(66);
        assertThat(invoiceCaptor.getValue().getCurrencyCode()).isEqualTo("VND");
        assertThat(invoiceCaptor.getValue().getPaymentProvider()).isEqualTo("PAYOS");
        assertThat(invoiceCaptor.getValue().getPaymentReference()).isEqualTo("FT123");
    }

    @Test
    void applyOnlinePayment_alreadyPaidIntent_isIdempotent_doesNotAddSessionsTwice() {
        var intent = pendingIntent(8, "1600000");
        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 1_600_000L, "FT123", "PAYOS");

        assertThat(applied).isTrue();
        verify(keyRepository, never()).save(any());
        verify(requestRepository, never()).save(any());
    }

    @Test
    void applyOnlinePayment_amountMismatch_addsNothing() {
        var request = approvedRequest(8, "1600000");
        var key = sessionPassKey(4);
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(pendingIntent(8, "1600000")));
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));
        when(keyRepository.findByIdForUpdate(KEY_ID)).thenReturn(Optional.of(key));

        boolean applied = service.applyOnlinePayment(INTENT_ID, 1_000_000L, "FT123", "PAYOS");

        assertThat(applied).isFalse();
        assertThat(key.getRemainingSessions()).isEqualTo(4);
    }

    /**
     * Không thể xảy ra qua luồng bình thường (createPaymentIntent chỉ tạo intent cho
     * request APPROVED), nhưng nếu dữ liệu lệch thì TUYỆT ĐỐI không được cộng buổi —
     * approvedSessions là nguồn duy nhất, không suy ngược từ số tiền.
     */
    @Test
    void applyOnlinePayment_requestNotApproved_addsNothing() {
        var request = pendingRequest(10); // PENDING, chưa duyệt
        when(intentRepository.findByIdForUpdate(INTENT_ID)).thenReturn(Optional.of(pendingIntent(8, "1600000")));
        when(requestRepository.findByIdForUpdate(REQUEST_ID)).thenReturn(Optional.of(request));

        assertThat(service.applyOnlinePayment(INTENT_ID, 1_600_000L, "FT123", "PAYOS")).isFalse();
        verify(keyRepository, never()).save(any());
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private MoovPassKey sessionPassKey(int remaining) {
        MoovPassKey key = new MoovPassKey();
        key.setId(KEY_ID);
        key.setParentId(PARENT_ID);
        key.setPartnerId(PARTNER_ID);
        key.setPassType(3);
        key.setTotalSessions(remaining);
        key.setRemainingSessions(remaining);
        return key;
    }

    private Partner centerPartner() {
        return Partner.builder().id(PARTNER_ID).parentId(null)
                .type(com.moovpark.moovparkbackend.models.enums.PartnerType.CENTER).build();
    }

    private CenterKeyConfig sessionConfig(String pricePerSession) {
        return CenterKeyConfig.builder()
                .pricePerSession(new BigDecimal(pricePerSession))
                .currencyCode("VND")
                .build();
    }

    private MoovPassTopUpRequest pendingRequest(int requestedSessions) {
        var r = MoovPassTopUpRequest.builder()
                .partnerId(PARTNER_ID)
                .moovPassKeyId(KEY_ID)
                .parentId(PARENT_ID)
                .requestedSessions(requestedSessions)
                .status(MoovPassTopUpRequestStatus.PENDING)
                .discountAmount(BigDecimal.ZERO)
                .build();
        r.setId(REQUEST_ID);
        return r;
    }

    private MoovPassTopUpRequest approvedRequest(int approvedSessions, String totalAmount) {
        var r = pendingRequest(10);
        r.setStatus(MoovPassTopUpRequestStatus.APPROVED);
        r.setApprovedSessions(approvedSessions);
        r.setUnitPrice(new BigDecimal("200000"));
        r.setCurrencyCode("VND");
        r.setBaseAmount(new BigDecimal(totalAmount));
        r.setTotalAmount(new BigDecimal(totalAmount));
        return r;
    }

    private TuitionPaymentIntent pendingIntent(int sessions, String amount) {
        return TuitionPaymentIntent.builder()
                .id(INTENT_ID)
                .sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP)
                .sourceRefId(REQUEST_ID)
                .partnerId(PARTNER_ID)
                .provider(TuitionPaymentProvider.PAYOS)
                .amount(new BigDecimal(amount))
                .currencyCode("VND")
                .sessions(sessions)
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
    }
}
