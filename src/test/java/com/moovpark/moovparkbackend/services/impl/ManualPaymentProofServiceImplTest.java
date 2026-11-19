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
import static org.assertj.core.api.Assertions.assertThatCode;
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
    private com.moovpark.moovparkbackend.repositories.StudentRepository studentRepository;
    private com.moovpark.moovparkbackend.repositories.UserRepository userRepository;

    private ManualPaymentProofServiceImpl service;

    @BeforeEach
    void setUp() {
        proofRepository = mock(ManualPaymentProofRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        topUpRequestRepository = mock(MoovPassTopUpRequestRepository.class);
        keyRepository = mock(MoovPassKeyRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        parentRepository = mock(ParentRepository.class);
        studentRepository = mock(com.moovpark.moovparkbackend.repositories.StudentRepository.class);
        userRepository = mock(com.moovpark.moovparkbackend.repositories.UserRepository.class);
        bankAccountService = mock(BankAccountService.class);
        fileService = mock(FileService.class);
        notificationRepository = mock(NotificationRepository.class);
        notificationService = mock(NotificationService.class);
        applyDispatcher = mock(ManualPaymentApplyDispatcher.class);

        service = new ManualPaymentProofServiceImpl(
                proofRepository, tuitionChargeRepository, topUpRequestRepository,
                mock(com.moovpark.moovparkbackend.repositories.PointTopupRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PointWalletRepository.class),
                mock(com.moovpark.moovparkbackend.repositories.PointProgramRepository.class), keyRepository,
                partnerRepository, parentRepository, studentRepository, userRepository,
                bankAccountService, fileService,
                notificationRepository, notificationService, mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class), applyDispatcher,
                new com.moovpark.moovparkbackend.services.payment.VietQrService());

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
                new BankAccountDetail(1, null, "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436")));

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
    void submit_oversizedFile_isRejectedBeforeAnyLookup() {
        var big = new MockMultipartFile("file", "proof.jpg", "image/jpeg", new byte[10 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> service.submit(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID,
                null, null, sender(), big))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("10 MB");
        verifyNoInteractions(tuitionChargeRepository);
    }

    @Test
    void reject_blankReason_isRejectedAndProofStaysPending() {
        assertThatThrownBy(() -> service.reject(PROOF_ID, PARTNER_ID, 55, "   "))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.reject(PROOF_ID, PARTNER_ID, 55, null))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(proofRepository, applyDispatcher);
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
    void confirm_bySourceBranchWhoseMoneyWentToRootBank_isAllowed() {
        int rootId = 10;
        var proof = pendingProof();
        proof.setPartnerId(PARTNER_ID); // khoản thu của chi nhánh
        proof.setBankOwnerPartnerId(rootId); // tiền vào STK root
        when(proofRepository.findByIdForUpdate(PROOF_ID)).thenReturn(Optional.of(proof));
        when(partnerRepository.findById(rootId)).thenReturn(Optional.of(
                Partner.builder().id(rootId).parentId(null).build()));
        when(applyDispatcher.apply(any())).thenReturn(true);
        when(proofRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // TC-C-10: chi nhánh tạo khoản thu vẫn được duyệt minh chứng dù tiền vào STK root.
        assertThatCode(() -> service.confirm(PROOF_ID, PARTNER_ID, 55)).doesNotThrowAnyException();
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

    // ── đợt B: listForStaff — scope root+zone, enrich, tìm, phân trang ──

    @Test
    void listForStaff_enrichesNamesAndFiltersByQuery() {
        var p1 = pendingProof();
        p1.setId(1);
        p1.setSender(PaymentSenderInfo.of("BA NOI", "MB", "1111", null, "FT001"));
        var p2 = pendingProof();
        p2.setId(2);
        p2.setSourceRefId(2);
        p2.setParentId(901);
        p2.setAmount(BigDecimal.valueOf(2_000_000));
        p2.setStatus(ManualPaymentProofStatus.CONFIRMED);
        p2.setReviewedBy(55);
        p2.setBankOwnerPartnerId(12); // zone con tự thu — root vẫn thấy

        when(partnerRepository.findIdsByParentId(PARTNER_ID)).thenReturn(List.of(12));
        when(proofRepository.findByPartnerIdInOrderBySubmittedAtDesc(List.of(PARTNER_ID, 12)))
                .thenReturn(List.of(p1, p2));
        when(proofRepository.countByPartnerIdInAndStatus(List.of(PARTNER_ID, 12), ManualPaymentProofStatus.PENDING))
                .thenReturn(1L);
        var c1 = dueCharge();
        c1.setStudentId(500);
        c1.setClassNameSnapshot("Toan 6A");
        var c2 = TuitionCharge.builder().id(2).partnerId(PARTNER_ID).parentId(901).studentId(501)
                .classNameSnapshot("Van 7B").totalAmount(BigDecimal.valueOf(2_000_000)).currencyCode("VND")
                .status(TuitionChargeStatus.PAID).build();
        when(tuitionChargeRepository.findAllById(List.of(1, 2))).thenReturn(List.of(c1, c2));
        when(studentRepository.findAllById(List.of(500, 501))).thenReturn(List.of(
                com.moovpark.moovparkbackend.models.Student.builder().id(500).fullName("Nguyen Be A").build(),
                com.moovpark.moovparkbackend.models.Student.builder().id(501).fullName("Tran Be B").build()));
        when(parentRepository.findAllById(List.of(PARENT_ID, 901))).thenReturn(List.of(
                com.moovpark.moovparkbackend.models.Parent.builder().id(PARENT_ID).fullName("Me A").build(),
                com.moovpark.moovparkbackend.models.Parent.builder().id(901).fullName("Bo B").build()));
        when(partnerRepository.findAllById(List.of(PARTNER_ID))).thenReturn(List.of(
                Partner.builder().id(PARTNER_ID).name("Chi nhanh Q1").build()));
        var staff = new com.moovpark.moovparkbackend.models.User();
        staff.setId(55);
        staff.setFullName("Ke toan Lan");
        when(userRepository.findAllById(List.of(55))).thenReturn(List.of(staff));

        var all = service.listForStaff(PARTNER_ID, null, null, 0, 20);
        assertThat(all.totalElements()).isEqualTo(2);
        assertThat(all.pendingCount()).isEqualTo(1);
        var first = all.items().get(0);
        assertThat(first.parentName()).isEqualTo("Me A");
        assertThat(first.studentName()).isEqualTo("Nguyen Be A");
        assertThat(first.className()).isEqualTo("Toan 6A");
        assertThat(first.branchName()).isEqualTo("Chi nhanh Q1");
        assertThat(first.sourceLabel()).isEqualTo("Học phí — Toan 6A");
        assertThat(all.items().get(1).reviewedByName()).isEqualTo("Ke toan Lan");

        // Tìm theo tên HV (không phân biệt hoa thường), mã GD, số tiền thuần.
        assertThat(service.listForStaff(PARTNER_ID, null, "tran be", 0, 20).items()).extracting("id").containsExactly(2);
        assertThat(service.listForStaff(PARTNER_ID, null, "ft001", 0, 20).items()).extracting("id").containsExactly(1);
        assertThat(service.listForStaff(PARTNER_ID, null, "1000000", 0, 20).items()).extracting("id").containsExactly(1);
        assertThat(service.listForStaff(PARTNER_ID, null, "khong-co", 0, 20).totalElements()).isZero();

        // Phân trang in-memory.
        var page2 = service.listForStaff(PARTNER_ID, null, null, 1, 1);
        assertThat(page2.items()).extracting("id").containsExactly(2);
        assertThat(page2.totalPages()).isEqualTo(2);
    }

    @Test
    void listForStaff_statusFilter_usesStatusQuery() {
        when(partnerRepository.findIdsByParentId(PARTNER_ID)).thenReturn(List.of());
        when(proofRepository.findByPartnerIdInAndStatusOrderBySubmittedAtDesc(
                List.of(PARTNER_ID), ManualPaymentProofStatus.REJECTED)).thenReturn(List.of());

        var page = service.listForStaff(PARTNER_ID, ManualPaymentProofStatus.REJECTED, null, 0, 20);

        assertThat(page.items()).isEmpty();
        verify(proofRepository, never()).findByPartnerIdInOrderBySubmittedAtDesc(any());
    }

    // ── đợt D: mã đối chiếu HP{chargeId} + VietQR động ─────────────────

    @Test
    void listBankAccounts_vnd_withBin_returnsDynamicVietQrAndCode() {
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(dueCharge()));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(
                bank(),
                new BankAccountDetail(1, null, "9999", "NoBin", "X", "https://cdn/static.png", true, null)));

        var options = service.listBankAccounts(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID);

        assertThat(options).hasSize(2);
        var dyn = options.get(0);
        assertThat(dyn.transferContent()).isEqualTo("HP" + CHARGE_ID);
        assertThat(dyn.dynamicQr()).isTrue();
        assertThat(dyn.qrCodeUrl()).startsWith("https://img.vietqr.io/image/970436-0123456789-")
                .contains("amount=1000000").contains("addInfo=HP" + CHARGE_ID);
        // Không có bankBin → giữ QR tĩnh tenant upload, vẫn có mã để PH gõ tay.
        var stat = options.get(1);
        assertThat(stat.dynamicQr()).isFalse();
        assertThat(stat.qrCodeUrl()).isEqualTo("https://cdn/static.png");
        assertThat(stat.transferContent()).isEqualTo("HP" + CHARGE_ID);
    }

    @Test
    void listBankAccounts_nonVnd_keepsStaticQr() {
        var charge = dueCharge();
        charge.setCurrencyCode("SGD");
        when(tuitionChargeRepository.findById(CHARGE_ID)).thenReturn(Optional.of(charge));
        when(bankAccountService.listActiveForPayment(PARTNER_ID)).thenReturn(List.of(bank()));

        var options = service.listBankAccounts(TuitionPaymentSourceType.TUITION_CHARGE, CHARGE_ID, PARENT_ID);

        assertThat(options.get(0).dynamicQr()).isFalse();
        assertThat(options.get(0).transferContent()).isEqualTo("HP" + CHARGE_ID);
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
        return new BankAccountDetail(0, null, "0123456789", "Vietcombank", "Trung tam ABC", null, true, "970436");
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "proof.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }
}
