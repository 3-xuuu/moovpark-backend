package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.BankAccountResponses.BankAccountDetail;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.ManualPaymentProofStatus;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.ManualPaymentProofRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.payment.ManualPaymentApplyDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: số tiền LUÔN đọc từ nguồn (không nhận từ client), chỉ nộp được khi
 * nguồn còn ở trạng thái hợp lệ (charge DUE / topup APPROVED), dedupe PENDING,
 * và confirm KHÔNG được tự ý đánh dấu CONFIRMED khi dispatcher áp thất bại (race
 * với đường online) — sai một trong bốn là mất tiền thật hoặc kẹt trạng thái.
 */
class ManualPaymentProofServiceImplTest {

    private static final int CHARGE_ID = 1;
    private static final int PARENT_ID = 900;
    private static final int PARTNER_ID = 11;
    private static final int PROOF_ID = 5;

    private ManualPaymentProofRepository proofRepository;
    private TuitionChargeRepository tuitionChargeRepository;
    private MoovPassTopUpRequestRepository topUpRequestRepository;
    private MoovPassKeyRepository keyRepository;
    private PartnerRepository partnerRepository;
    private ParentRepository parentRepository;
    private BankAccountService bankAccountService;
    private FileService fileService;
    private NotificationRepository notificationRepository;
    private NotificationService notificationService;
    private ManualPaymentApplyDispatcher applyDispatcher;

    private ManualPaymentProofServiceImpl service;

    @BeforeEach
    void setUp() {
        proofRepository = mock(ManualPaymentProofRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        topUpRequestRepository = mock(MoovPassTopUpRequestRepository.class);
        keyRepository = mock(MoovPassKeyRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        parentRepository = mock(ParentRepository.class);
        bankAccountService = mock(BankAccountService.class);
        fileService = mock(FileService.class);
        notificationRepository = mock(NotificationRepository.class);
        notificationService = mock(NotificationService.class);
        applyDispatcher = mock(ManualPaymentApplyDispatcher.class);

        service = new ManualPaymentProofServiceImpl(
                proofRepository, tuitionChargeRepository, topUpRequestRepository, keyRepository,
                partnerRepository, parentRepository, bankAccountService, fileService,
                notificationRepository, notificationService, mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class), applyDispatcher);

        when(proofRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(fileService.saveFile(any(), any())).thenReturn("https://cdn/proof.jpg");
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        // Mặc định: center tự thu bằng STK của chính nó (không fallback root).
        when(bankAccountService.resolvePaymentBankOwnerId(PARTNER_ID)).thenReturn(PARTNER_ID);
    }

    // ── submit: số tiền luôn đọc từ nguồn ───────────────────────────────

    @Test
    void submit_tuitionCharge_readsAmountFromChargeNotClient() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(bank()));

        var summary = service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                0, "note", sender(), file());

        assertThat(summary.amount()).isEqualByComparingTo("1000000");
        assertThat(summary.currencyCode()).isEqualTo("VND");
        assertThat(summary.status()).isEqualTo("PENDING");
    }

    /**
     * REGRESSION: BankAccountDetail.index là vị trí trong MẢNG GỐC, không phải trong
     * list đã lọc active. Center có STK[0] tắt + STK[1] bật → list trả 1 phần tử mang
     * index=1; tra theo vị trí list sẽ IndexOutOfBounds.
     */
    @Test
    void submit_bankAccountIndex_matchesOriginalArrayPositionNotListPosition() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(
                new BankAccountDetail(1, "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436")));

        var summary = service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                1, null, sender(), file());

        assertThat(summary.status()).isEqualTo("PENDING");
        var saved = org.mockito.ArgumentCaptor.forClass(ManualPaymentProof.class);
        verify(proofRepository).save(saved.capture());
        assertThat(saved.getValue().getBankAccountSnapshot().bankAccountNumber()).isEqualTo("0123456789");
    }

    @Test
    void submit_unknownBankAccountIndex_isRejected() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(bank()));

        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                9, null, sender(), file()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void submit_chargeNotDue_isRejected() {
        var charge = dueCharge();
        charge.setStatus(TuitionChargeStatus.PAID);
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(charge));

        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), file()))
                .isInstanceOf(BusinessException.class);
        verify(proofRepository, never()).save(any());
    }

    @Test
    void submit_wrongParent_isForbidden() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));

        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, 12345,
                null, null, sender(), file()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void submit_topUpRequest_pendingNotApproved_isRejected() {
        var request = topUpRequest(MoovPassTopUpRequestStatus.PENDING);
        when(topUpRequestRepository.findById(CHARGE_ID)).thenReturn(Optional.of(request));

        // Chưa duyệt = chưa có giá nào chốt — không có gì để đối chiếu ảnh.
        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.MOOVPASS_TOPUP, CHARGE_ID, PARENT_ID,
                null, null, sender(), file()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void submit_topUpRequest_approved_readsAmountFromRequest() {
        var request = topUpRequest(MoovPassTopUpRequestStatus.APPROVED);
        when(topUpRequestRepository.findById(CHARGE_ID)).thenReturn(Optional.of(request));

        var summary = service.submit(TuitionPaymentSourceType.MOOVPASS_TOPUP, CHARGE_ID, PARENT_ID,
                null, null, sender(), file());

        assertThat(summary.amount()).isEqualByComparingTo("1600000");
    }

    @Test
    void submit_missingFile_isRejected() {
        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), null))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionChargeRepository);
    }

    @Test
    void submit_existingPendingProof_isRejected() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(proofRepository.existsBySourceTypeAndSourceRefIdAndStatus(
                TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, ManualPaymentProofStatus.PENDING))
                .thenReturn(true);

        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), file()))
                .isInstanceOf(BusinessException.class);
        verify(proofRepository, never()).save(any());
    }

    // ── đợt A: STK bắt buộc khi có danh sách + tên người chuyển bắt buộc ──

    @Test
    void submit_bankListPresent_withoutBankIndex_isRejected() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(bank()));

        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), file()))
                .isInstanceOf(BusinessException.class);
        verify(proofRepository, never()).save(any());
    }

    @Test
    void submit_noBankList_bankIndexOptional() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of());

        var summary = service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), file());

        assertThat(summary.status()).isEqualTo("PENDING");
        assertThat(summary.sender()).isNotNull();
        assertThat(summary.sender().senderName()).isEqualTo("NGUYEN VAN A");
    }

    @Test
    void submit_missingSenderName_isRejected() {
        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                0, null, null, file()))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                0, null, PaymentSenderInfo.of("  ", "MB", null, null, null), file()))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionChargeRepository);
    }

    @Test
    void submit_persistsSenderOnProof() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(bank()));

        service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                0, null, PaymentSenderInfo.of("BA NOI", "MB", "0123456789", null, "REF1"), file());

        var saved = org.mockito.ArgumentCaptor.forClass(ManualPaymentProof.class);
        verify(proofRepository).save(saved.capture());
        var sender = saved.getValue().getSender();
        assertThat(sender.getSenderName()).isEqualTo("BA NOI");
        // last4 chuẩn hoá: chỉ giữ 4 ký tự cuối dù client gửi cả số.
        assertThat(sender.getSenderAccountLast4()).isEqualTo("6789");
        assertThat(sender.getTransferRef()).isEqualTo("REF1");
    }

    /** reviewedBy phải có TRƯỚC khi dispatcher chạy — applier chép nó sang Invoice.confirmedBy. */
    @Test
    void confirm_stampsReviewerBeforeDispatch() {
        var proof = pendingProof();
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(applyDispatcher.apply(proof)).thenAnswer(inv -> {
            ManualPaymentProof p = inv.getArgument(0);
            assertThat(p.getReviewedBy()).isEqualTo(55);
            assertThat(p.getReviewedAt()).isNotNull();
            return true;
        });

        service.confirm(PROOF_ID, PARTNER_ID, 55);

        verify(applyDispatcher).apply(proof);
    }

    // ── định tuyến duyệt theo CHỦ TÀI KHOẢN nhận tiền (V20260907_04) ───

    /**
     * Zone chưa khai STK riêng → tiền vào STK của root → proof phải rơi vào hàng chờ
     * của ROOT, vì chỉ root xem được sao kê tài khoản đó.
     */
    @Test
    void submit_zoneWithoutOwnBank_routesApprovalToRootNotZone() {
        int rootId = 10;
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.resolvePaymentBankOwnerId(PARTNER_ID)).thenReturn(rootId);

        service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID, null, null, sender(), file());

        var saved = org.mockito.ArgumentCaptor.forClass(ManualPaymentProof.class);
        verify(proofRepository).save(saved.capture());
        assertThat(saved.getValue().getPartnerId()).isEqualTo(PARTNER_ID);
        assertThat(saved.getValue().getBankOwnerPartnerId()).isEqualTo(rootId);
    }

    @Test
    void confirm_byZoneWhoseMoneyWentToRootBank_isForbidden() {
        int rootId = 10;
        var proof = pendingProof();
        proof.setBankOwnerPartnerId(rootId); // tiền vào STK root
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(partnerRepository.findById(rootId)).thenReturn(Optional.of(
                Partner.builder().id(rootId).parentId(null).build()));

        // Staff zone (partnerId=PARTNER_ID) không xem được sao kê tài khoản root.
        assertThatThrownBy(() -> service.confirm(PROOF_ID, PARTNER_ID, 55))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(applyDispatcher);
    }

    @Test
    void confirm_byRootOfBankOwningZone_isAllowed() {
        int rootId = 10;
        var proof = pendingProof(); // bankOwner = PARTNER_ID (zone tự thu)
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(
                Partner.builder().id(PARTNER_ID).parentId(rootId).build()));
        when(applyDispatcher.apply(proof)).thenReturn(true);

        assertThat(service.confirm(PROOF_ID, rootId, 55).status()).isEqualTo("CONFIRMED");
    }

    // ── confirm: KHÔNG tự ý CONFIRMED khi dispatcher áp thất bại ────────

    @Test
    void confirm_dispatcherFails_doesNotMarkConfirmed() {
        var proof = pendingProof();
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(applyDispatcher.apply(proof)).thenReturn(false);

        assertThatThrownBy(() -> service.confirm(PROOF_ID, PARTNER_ID, 55))
                .isInstanceOf(BusinessException.class);
        assertThat(proof.getStatus()).isEqualTo(ManualPaymentProofStatus.PENDING);
    }

    @Test
    void confirm_success_marksConfirmedAndStampsReviewer() {
        var proof = pendingProof();
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(applyDispatcher.apply(proof)).thenReturn(true);

        var summary = service.confirm(PROOF_ID, PARTNER_ID, 55);

        assertThat(summary.status()).isEqualTo("CONFIRMED");
        assertThat(proof.getReviewedBy()).isEqualTo(55);
        assertThat(proof.getReviewedAt()).isNotNull();
    }

    @Test
    void confirm_alreadyReviewed_isRejected() {
        var proof = pendingProof();
        proof.setStatus(ManualPaymentProofStatus.CONFIRMED);
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));

        assertThatThrownBy(() -> service.confirm(PROOF_ID, PARTNER_ID, 55))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(applyDispatcher);
    }

    @Test
    void confirm_wrongCenter_isForbidden() {
        var proof = pendingProof();
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(partnerRepository.findById(PARTNER_ID)).thenReturn(Optional.of(
                Partner.builder().id(PARTNER_ID).parentId(null).build()));

        assertThatThrownBy(() -> service.confirm(PROOF_ID, 999, 55))
                .isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(applyDispatcher);
    }

    @Test
    void reject_success_marksRejectedWithReason() {
        var proof = pendingProof();
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));

        var summary = service.reject(PROOF_ID, PARTNER_ID, 55, "Ảnh mờ, không đọc được số tiền");

        assertThat(summary.status()).isEqualTo("REJECTED");
        assertThat(summary.rejectReason()).isEqualTo("Ảnh mờ, không đọc được số tiền");
        // reviewed_by phải là USER id của staff, không phải partnerId (cột user id).
        assertThat(proof.getReviewedBy()).isEqualTo(55);
        verifyNoInteractions(applyDispatcher);
    }

    // ── helpers ─────────────────────────────────────────────────────────

    private PaymentSenderInfo sender() {
        return PaymentSenderInfo.of("NGUYEN VAN A", "Vietcombank", "6789", null, null);
    }

    private TuitionCharge dueCharge() {
        return TuitionCharge.builder().id(CHARGE_ID).partnerId(PARTNER_ID).parentId(PARENT_ID)
                .totalAmount(BigDecimal.valueOf(1_000_000)).currencyCode("VND")
                .status(TuitionChargeStatus.DUE).build();
    }

    private MoovPassTopUpRequest topUpRequest(MoovPassTopUpRequestStatus status) {
        return MoovPassTopUpRequest.builder().id(CHARGE_ID).partnerId(PARTNER_ID).parentId(PARENT_ID)
                .moovPassKeyId(77).requestedSessions(10).approvedSessions(8)
                .totalAmount(BigDecimal.valueOf(1_600_000)).currencyCode("VND")
                .status(status).build();
    }

    private ManualPaymentProof pendingProof() {
        var p = ManualPaymentProof.builder()
                .sourceType(TuitionPaymentSourceType.TUITION_CHARGE)
                .sourceRefId(CHARGE_ID)
                .partnerId(PARTNER_ID)
                .parentId(PARENT_ID)
                .amount(BigDecimal.valueOf(1_000_000))
                .currencyCode("VND")
                .proofUrl("https://cdn/proof.jpg")
                .bankOwnerPartnerId(PARTNER_ID)
                .status(ManualPaymentProofStatus.PENDING)
                .build();
        p.setId(PROOF_ID);
        return p;
    }

    private BankAccountDetail bank() {
        return new BankAccountDetail(0, "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436");
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "proof.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }
}
