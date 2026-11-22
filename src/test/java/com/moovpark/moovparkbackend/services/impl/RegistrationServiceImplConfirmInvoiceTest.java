package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.PartnerType;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.ManualPaymentProof;
import com.moovpark.moovparkbackend.models.PaymentSenderInfo;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.CallerContext;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * confirmInvoice (luồng tay) — thứ tự khoá charge→registration (chống
 * deadlock với luồng cổng, xem TuitionChargeRepository
 * .findByRegistrationRequestIdAndStatusForUpdate javadoc) + auto-settle
 * TuitionCharge DUE nếu có. Xem docs/TUITION_PLAN.md §7.4 + Pha 2.
 */
class RegistrationServiceImplConfirmInvoiceTest {

    private RegistrationRequestRepository registrationRepository;
    private InvoiceRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private TuitionChargeRepository tuitionChargeRepository;
    private StudentClassRepository studentClassRepository;
    private StudentRepository studentRepository;
    private ClassRepository classRepository;
    private MoovPassKeyService moovPassKeyService;
    private RevenueLedgerService revenueLedgerService;
    private FileService fileService;
    private CallerContextService callerContextService;
    private FinanceSettingsService financeSettingsService;

    private RegistrationServiceImpl service;

    private final BankAccountService bankAccountService = mock(BankAccountService.class);
    private final com.moovpark.moovparkbackend.services.EnrollmentService enrollmentService =
            mock(com.moovpark.moovparkbackend.services.EnrollmentService.class);

    /** Mặc định caller trong các test không liên quan tới P0-11 (trần giảm giá). */
    private static final User OWNER = User.builder().id(99).build();
    private static final User STAFF = User.builder().id(2).build();

    @BeforeEach
    void setUp() {
        registrationRepository = mock(RegistrationRequestRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        studentClassRepository = mock(StudentClassRepository.class);
        studentRepository = mock(StudentRepository.class);
        classRepository = mock(ClassRepository.class);
        moovPassKeyService = mock(MoovPassKeyService.class);
        revenueLedgerService = mock(RevenueLedgerService.class);
        fileService = mock(FileService.class);
        callerContextService = mock(CallerContextService.class);
        financeSettingsService = mock(FinanceSettingsService.class);
        // Mặc định caller = chủ trường (không giới hạn) — các test không liên quan tới
        // P0-11 không phải quan tâm CallerContext. Test riêng cho staff tự stub lại.
        when(callerContextService.resolve(OWNER)).thenReturn(
                new CallerContext(10, 10, true, null, null, true, "Center", "Center"));
        when(callerContextService.resolve(STAFF)).thenReturn(
                new CallerContext(10, 10, true, 55, StaffRole.RECEPTION, false, "Center", "Center"));
        when(financeSettingsService.getForTree(any())).thenReturn(FinanceSettings.defaults());

        // Mặc định: lần vào lớp nào cũng là mới (EnrollmentService trả true) → nhánh gán chi nhánh nhà chạy như thật.
        when(enrollmentService.enroll(anyInt(), anyInt(), any(), any())).thenReturn(true);

        var renewalOfferRepository = mock(com.moovpark.moovparkbackend.repositories.RenewalOfferRepository.class);

        service = new RegistrationServiceImpl(
                registrationRepository,
                studentRepository,
                classRepository,
                mock(ParentRepository.class),
                studentClassRepository,
                invoiceRepository,
                partnerRepository,
                mock(AttendanceRepository.class),
                fileService,
                moovPassKeyService,
                revenueLedgerService,
                mock(TuitionPaymentIntentRepository.class),
                tuitionChargeRepository,
                mock(com.moovpark.moovparkbackend.repositories.TuitionChargeAllocationRepository.class),
                mock(TuitionPaymentGatewayResolver.class),
                mock(NotificationService.class),
                mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class),
                bankAccountService,
                callerContextService, financeSettingsService,
                mock(com.moovpark.moovparkbackend.services.quota.PlanQuotaValidator.class),
                mock(com.moovpark.moovparkbackend.services.RegistrationPaymentCleanup.class),
                enrollmentService,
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

        when(fileService.saveFile(any(), any())).thenReturn("proof.jpg");
        when(moovPassKeyService.issueBundledForRegistration(any(), any())).thenReturn(List.of(1));
        when(invoiceRepository.save(any())).thenAnswer(inv -> {
            var invoice = (com.moovpark.moovparkbackend.models.Invoice) inv.getArgument(0);
            invoice.setId(777);
            return invoice;
        });

        Partner partnerWithBank = Partner.builder().id(10)
                .bankAccounts(List.of(new BankAccount("0123", "Vietcombank", "A", null, true, null)))
                .build();
        when(partnerRepository.findById(10)).thenReturn(Optional.of(partnerWithBank));
        // Chủ STK = chính partner 10 (không có zone) → snapshotBankInfo đọc bankAccounts của nó.
        when(bankAccountService.resolvePaymentBankOwnerId(10)).thenReturn(10);
    }

    private RegistrationRequest paidRegistration() {
        return RegistrationRequest.builder()
                .id(1).studentId(100).classId(20).parentId(200).partnerId(10)
                .status(RegistrationStatus.PAID).build();
    }

    private ConfirmInvoiceRequest req() {
        return new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", 0, null,
                null, null, null, null, null, null,
                false, null, null, null, null);
    }

    @Test
    void confirmInvoice_rejectsMalformedTaxCode_beforeSavingProof() {
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(paidRegistration()));
        var request = new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", 0, null,
                null, null, null, null, null, null,
                true, "QA Invalid Tax Co", "INVALID-123", null, null);

        assertThatThrownBy(() -> service.confirmInvoice(request,
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("tax code");

        verify(fileService, never()).saveFile(any(), any());
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void confirmInvoice_locksChargeBeforeRegistration_whenChargeExists() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER);

        InOrder order = inOrder(tuitionChargeRepository, registrationRepository);
        order.verify(tuitionChargeRepository).findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE);
        order.verify(registrationRepository).findByIdForUpdate(1);
    }

    @Test
    void confirmInvoice_settlesDueCharge_afterConfirming() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .totalAmount(BigDecimal.valueOf(1_000_000)).currencyCode("USD").build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER);

        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(charge.getInvoiceId()).isEqualTo(777);
        assertThat(charge.getPaidAt()).isNotNull();
        verify(invoiceRepository).save(argThat(invoice -> "USD".equals(invoice.getCurrencyCode())));
        verify(tuitionChargeRepository).save(charge);
    }

    @Test
    void confirmInvoice_noChargeForRegistration_doesNotTouchChargeSave() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER);

        verify(tuitionChargeRepository, never()).save(any());
        verify(invoiceRepository).save(argThat(invoice -> "VND".equals(invoice.getCurrencyCode())));
    }

    @Test
    void chargePaymentCopiesChargeCurrencyToReceipt() {
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(paidRegistration()));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).partnerId(10)
                .totalAmount(new BigDecimal("12.34")).currencyCode("usd").build();

        var invoice = service.confirmChargePayment(charge, "STRIPE", "txn-5", 1).orElseThrow();

        assertThat(invoice.getCurrencyCode()).isEqualTo("USD");
        assertThat(charge.getCurrencyCode()).isEqualTo("usd");
        assertThat(invoice.getAmount()).isEqualByComparingTo("12.34");
        verify(revenueLedgerService).recordRegistrationRevenue(any(), eq(invoice));
    }

    // ── confirmInvoice: P0-11 (Đợt D) staff gõ tay số tiền ──────────────

    private ConfirmInvoiceRequest reqWithAmount(BigDecimal amount, String note) {
        return new ConfirmInvoiceRequest(1, amount, note, 0, null,
                null, null, null, null, null, null,
                false, null, null, null, null);
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CHƯA có khoản thu, nhân viên gõ tay số tiền -> ForbiddenException")
    void confirmInvoice_staffNoTuitionCharge_isForbidden() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.confirmInvoice(req(),
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, STAFF))
                .isInstanceOf(ForbiddenException.class);
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên giảm quá 20% giá gốc -> ForbiddenException")
    void confirmInvoice_staffAmountExceedingDiscountCap_isForbidden() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        // Giá gốc 1.000.000, staff gõ 700.000 = giảm 30% -> vượt trần 20%.
        assertThatThrownBy(() -> service.confirmInvoice(reqWithAmount(BigDecimal.valueOf(700_000), "Ưu đãi"),
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, STAFF))
                .isInstanceOf(ForbiddenException.class);
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên gõ số tiền trong trần 20% kèm lý do -> xác nhận được")
    void confirmInvoice_staffAmountWithinDiscountCap_succeeds() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        // Giá gốc 1.000.000, staff gõ 850.000 = giảm 15% -> trong trần 20%.
        service.confirmInvoice(reqWithAmount(BigDecimal.valueOf(850_000), "Học sinh cũ"),
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, STAFF);

        verify(invoiceRepository).save(any());
    }

    @Test
    @org.junit.jupiter.api.DisplayName("P0-11: đơn CÓ khoản thu, nhân viên giảm giá không lý do -> BusinessException")
    void confirmInvoice_staffAmountDiscountWithoutReason_throws() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .baseAmount(BigDecimal.valueOf(1_000_000)).totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        assertThatThrownBy(() -> service.confirmInvoice(reqWithAmount(BigDecimal.valueOf(850_000), null),
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, STAFF))
                .isInstanceOf(BusinessException.class);
        verify(invoiceRepository, never()).save(any());
    }

    // ── Đợt A: chứng cứ thanh toán (COLLECTION_HUB_PLAN) ─────────────────

    private ConfirmInvoiceRequest cashReq() {
        return new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", null, null,
                InvoicePaymentMethod.CASH, null, null, null, null, null,
                false, null, null, null, null);
    }

    @Test
    void confirmInvoice_bankTransfer_recordsMethodSenderAndConfirmer() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());
        var req = new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", 0, null,
                null, "NGUYEN VAN A", "Vietcombank", "6789", null, "FT123",
                false, null, null, null, null);
        // L5: người giữ tiền theo luật của BankAccountService (ở đây: chủ STK là root 1).
        when(bankAccountService.resolveManualCustodianId(10, InvoicePaymentMethod.BANK_TRANSFER)).thenReturn(1);

        service.confirmInvoice(req, new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER);

        ArgumentCaptor<Invoice> captor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(captor.capture());
        Invoice inv = captor.getValue();
        // method null từ FE cũ → BANK_TRANSFER (giữ contract), người gửi + người xác nhận đi vào invoice.
        assertThat(inv.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
        assertThat(inv.getConfirmedBy()).isEqualTo(99);
        assertThat(inv.getSender()).isNotNull();
        assertThat(inv.getSender().getSenderName()).isEqualTo("NGUYEN VAN A");
        assertThat(inv.getSender().getSenderAccountLast4()).isEqualTo("6789");
        assertThat(inv.getSender().getTransferRef()).isEqualTo("FT123");
        assertThat(inv.getBankInfoSnapshot()).isNotNull();
        assertThat(inv.getPaymentProofUrl()).isEqualTo("proof.jpg");
        assertThat(inv.getCustodianNodeId()).isEqualTo(1);
    }

    @Test
    void confirmInvoice_cash_doesNotRequireBankOrProof() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());

        when(bankAccountService.resolveManualCustodianId(10, InvoicePaymentMethod.CASH)).thenReturn(10);

        service.confirmInvoice(cashReq(), null, 10, OWNER);

        ArgumentCaptor<Invoice> captor = ArgumentCaptor.forClass(Invoice.class);
        verify(invoiceRepository).save(captor.capture());
        Invoice inv = captor.getValue();
        assertThat(inv.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.CASH);
        assertThat(inv.getBankInfoSnapshot()).isNull();
        assertThat(inv.getPaymentProofUrl()).isNull();
        assertThat(inv.getConfirmedBy()).isEqualTo(99);
        assertThat(inv.getCustodianNodeId()).isEqualTo(10); // L5: tiền mặt ở quầy node đang xác nhận
        verify(fileService, never()).saveFile(any(), any());
    }

    @Test
    void confirmInvoice_bankTransfer_stillRequiresBankAndProof() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());
        var noBank = new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", null, null,
                InvoicePaymentMethod.BANK_TRANSFER, null, null, null, null, null,
                false, null, null, null, null);

        assertThatThrownBy(() -> service.confirmInvoice(noBank,
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.confirmInvoice(req(), null, 10, OWNER))
                .isInstanceOf(BusinessException.class);
        verify(invoiceRepository, never()).save(any());
    }

    @Test
    void confirmInvoice_onlineMethod_rejected() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());
        var online = new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", 0, null,
                InvoicePaymentMethod.PAYOS, null, null, null, null, null,
                false, null, null, null, null);

        assertThatThrownBy(() -> service.confirmInvoice(online,
                new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void confirmChargePaymentManual_copiesProofEvidenceIntoInvoice() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = dueChargeFor(registration);
        var bank = new BankAccount("0123", "Vietcombank", "A", null, true, null);
        var proof = ManualPaymentProof.builder()
                .id(9).proofUrl("https://cdn/p.jpg").bankAccountSnapshot(bank).reviewedBy(42).bankOwnerPartnerId(3)
                .sender(PaymentSenderInfo.of("BA NOI", "MB", "1111", null, "REF9"))
                .build();

        var result = service.confirmChargePaymentManual(charge, proof);

        assertThat(result).isPresent();
        Invoice inv = result.get();
        assertThat(inv.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.BANK_TRANSFER);
        assertThat(inv.getConfirmedBy()).isEqualTo(42);
        assertThat(inv.getPaymentProofUrl()).isEqualTo("https://cdn/p.jpg");
        assertThat(inv.getBankInfoSnapshot()).isEqualTo(bank);
        assertThat(inv.getSender().getSenderName()).isEqualTo("BA NOI");
        assertThat(inv.getPaymentProvider()).isNull();
        assertThat(inv.getCustodianNodeId()).isEqualTo(3); // L5: chủ STK chốt lúc PH nộp ảnh
    }

    // ── confirmChargePayment ─────────────────────────────────────────────

    private TuitionCharge dueChargeFor(RegistrationRequest reg) {
        return TuitionCharge.builder().id(5).registrationRequestId(reg.getId()).partnerId(reg.getPartnerId())
                .status(TuitionChargeStatus.DUE).totalAmount(BigDecimal.valueOf(500_000)).build();
    }

    @Test
    void confirmChargePayment_registrationNotFound_returnsEmpty() {
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.empty());
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).partnerId(10).build();

        assertThat(service.confirmChargePayment(charge, "PAYOS", "tx1", null)).isEmpty();
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void confirmChargePayment_registrationNotPaid_returnsEmpty() {
        var registration = paidRegistration();
        registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = dueChargeFor(registration);

        assertThat(service.confirmChargePayment(charge, "PAYOS", "tx1", null)).isEmpty();
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void confirmChargePayment_success_returnsInvoiceAndConfirmsRegistration() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = dueChargeFor(registration);

        var result = service.confirmChargePayment(charge, "PAYOS", "tx1", 42);

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(777);
        assertThat(result.get().getCustodianNodeId()).isEqualTo(42); // L5: merchant của link
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(registrationRepository).save(registration);
    }

    @Test
    void tuitionCreditUsesCommonConfirmationAndMarksInvoiceAsNonCash() {
        var registration=paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge=dueChargeFor(registration);charge.setStudentId(100);charge.setClassId(20);
        var result=service.confirmChargePaymentCredit(charge,99).orElseThrow();
        assertThat(result.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.TUITION_CREDIT);
        assertThat(result.getTuitionCreditChargeId()).isEqualTo(5);
        assertThat(result.getCustodianNodeId()).isNull();assertThat(result.getPaymentProvider()).isNull();
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(revenueLedgerService).recordRegistrationRevenue(registration,result);
        verify(moovPassKeyService).issueBundledForRegistration(registration,charge.getSessions());
    }

    @Test
    void tuitionCreditRejectsChargeForDifferentStudent() {
        var registration=paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge=dueChargeFor(registration);charge.setStudentId(999);charge.setClassId(20);
        assertThatThrownBy(() -> service.confirmChargePaymentCredit(charge,99)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void mixedCreditCopiesSplitAndCashEvidenceBeforeRevenueAndBundledPass() {
        var registration=paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge=dueChargeFor(registration);charge.setStudentId(100);charge.setClassId(20);
        var mixed=new com.moovpark.moovparkbackend.services.RegistrationService.MixedCreditEvidence(
                new BigDecimal("300000"),"a".repeat(64),InvoicePaymentMethod.CASH,10,null,"receipt-123",null);
        var invoice=service.confirmChargePaymentMixed(charge,99,mixed).orElseThrow();
        assertThat(invoice.getAmount()).isEqualByComparingTo(charge.getTotalAmount());
        assertThat(invoice.getTuitionCreditAmount()).isEqualByComparingTo("300000");
        assertThat(invoice.getTuitionCreditChargeId()).isEqualTo(5);
        assertThat(invoice.getTuitionCreditPaymentHash()).isEqualTo("a".repeat(64));
        assertThat(invoice.getPaymentMethod()).isEqualTo(InvoicePaymentMethod.CASH);
        assertThat(invoice.getCustodianNodeId()).isEqualTo(10);assertThat(invoice.getConfirmedBy()).isEqualTo(99);
        assertThat(invoice.getPaymentReference()).isEqualTo("receipt-123");assertThat(invoice.getPaymentProvider()).isNull();
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(revenueLedgerService).recordRegistrationRevenue(registration,invoice);
        verify(moovPassKeyService).issueBundledForRegistration(registration,charge.getSessions());
    }

    @Test
    void mixedCreditRejectsChargeForDifferentStudent() {
        var registration=paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge=dueChargeFor(registration);charge.setStudentId(999);charge.setClassId(20);
        var mixed=new com.moovpark.moovparkbackend.services.RegistrationService.MixedCreditEvidence(
                new BigDecimal("300000"),"a".repeat(64),InvoicePaymentMethod.CASH,10,null,null,null);
        assertThatThrownBy(() -> service.confirmChargePaymentMixed(charge,99,mixed)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void mixedCreditRegistrationMustUseExitInsteadOfPlainRevenueReversal() {
        var registration=paidRegistration();registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        when(invoiceRepository.findByRegistrationRequestId(1)).thenReturn(List.of(Invoice.builder()
                .status(com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED)
                .paymentMethod(InvoicePaymentMethod.CASH).tuitionCreditChargeId(5).tuitionCreditAmount(new BigDecimal("30")).build()));
        assertThatThrownBy(() -> service.cancelConfirmed(1,10,"cancel")).isInstanceOf(BusinessException.class)
                .hasMessageContaining("withdrawal");
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verifyNoInteractions(moovPassKeyService);
    }

    @Test
    void registrationWithCreditTopUpMustUseExitInsteadOfPlainRevenueReversal() {
        var registration=paidRegistration();registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        when(invoiceRepository.existsByMoovPassKeyRegistrationRequestIdAndTuitionCreditTopupIdIsNotNullAndStatus(
                1,com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED)).thenReturn(true);
        assertThatThrownBy(() -> service.cancelConfirmed(1,10,"cancel")).isInstanceOf(BusinessException.class)
                .hasMessageContaining("withdrawal");
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verifyNoInteractions(moovPassKeyService,revenueLedgerService);
    }

    @Test
    void creditPaidRegistrationMustUseExitInsteadOfPlainRevenueReversal() {
        var registration=paidRegistration();registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        when(invoiceRepository.findByRegistrationRequestId(1)).thenReturn(List.of(Invoice.builder()
                .status(com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED)
                .paymentMethod(InvoicePaymentMethod.TUITION_CREDIT).build()));
        assertThatThrownBy(() -> service.cancelConfirmed(1,10,"mistake")).isInstanceOf(BusinessException.class)
                .hasMessageContaining("withdrawal");
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verifyNoInteractions(revenueLedgerService);
    }

    @Test
    void paidCashRegistrationMustUseExitInsteadOfSilentRevenueReversal() {
        // TC-E-02: huỷ đăng ký đã thu tiền không được đảo doanh thu âm thầm khi charge vẫn PAID, hoá đơn vẫn CONFIRMED.
        var registration=paidRegistration();registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findById(1)).thenReturn(Optional.of(registration));
        when(invoiceRepository.findByRegistrationRequestId(1)).thenReturn(List.of(Invoice.builder()
                .status(com.moovpark.moovparkbackend.models.enums.InvoiceStatus.CONFIRMED)
                .paymentMethod(InvoicePaymentMethod.CASH).amount(new BigDecimal("400000")).build()));
        assertThatThrownBy(() -> service.cancelConfirmed(1,10,"changed mind")).isInstanceOf(BusinessException.class)
                .hasMessageContaining("withdrawal");
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verifyNoInteractions(moovPassKeyService,revenueLedgerService);
    }

    // ── P4.5: đơn vị nhà của học viên lấy theo lớp đầu tiên được xác nhận ──

    private Student confirmWithClassAt(Partner classNode, Partner root, Integer existingBranch) {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        Student student = Student.builder().id(100).branchId(existingBranch).build();
        when(studentRepository.findById(100)).thenReturn(Optional.of(student));
        when(classRepository.findById(20)).thenReturn(Optional.of(ClassEntity.builder().id(20).partnerId(classNode.getId()).build()));
        when(partnerRepository.findById(classNode.getId())).thenReturn(Optional.of(classNode));
        when(partnerRepository.findById(root.getId())).thenReturn(Optional.of(root));

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10, OWNER);
        return student;
    }

    @Test
    void confirmInvoice_studentWithoutHome_getsTheBranchOfTheClass() {
        Partner center = Partner.builder().id(1).type(PartnerType.CENTER).build();
        Partner branch = Partner.builder().id(30).type(PartnerType.PARTNER).parentId(1).build();

        assertThat(confirmWithClassAt(branch, center, null).getBranchId()).isEqualTo(30);
    }

    @Test
    void confirmInvoice_selfOperatedZone_leavesHomeAtTheComplex() {
        Partner complex = Partner.builder().id(2).type(PartnerType.COMPLEX).build();
        Partner zone = Partner.builder().id(31).type(PartnerType.PARTNER).parentId(2).build();

        assertThat(confirmWithClassAt(zone, complex, null).getBranchId()).isNull();
    }

    @Test
    void confirmInvoice_existingHome_isNotOverwritten() {
        Partner center = Partner.builder().id(1).type(PartnerType.CENTER).build();
        Partner other = Partner.builder().id(32).type(PartnerType.PARTNER).parentId(1).build();

        assertThat(confirmWithClassAt(other, center, 30).getBranchId()).isEqualTo(30);
    }
}
