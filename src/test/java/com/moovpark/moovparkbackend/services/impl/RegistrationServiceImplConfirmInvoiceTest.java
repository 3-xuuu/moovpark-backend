package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.ConfirmInvoiceRequest;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.RegistrationRequest;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.RegistrationStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.BankAccountService;
import com.moovpark.moovparkbackend.services.FileService;
import com.moovpark.moovparkbackend.services.MoovPassKeyService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
    private MoovPassKeyService moovPassKeyService;
    private RevenueLedgerService revenueLedgerService;
    private FileService fileService;

    private RegistrationServiceImpl service;

    @BeforeEach
    void setUp() {
        registrationRepository = mock(RegistrationRequestRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        tuitionChargeRepository = mock(TuitionChargeRepository.class);
        studentClassRepository = mock(StudentClassRepository.class);
        moovPassKeyService = mock(MoovPassKeyService.class);
        revenueLedgerService = mock(RevenueLedgerService.class);
        fileService = mock(FileService.class);

        service = new RegistrationServiceImpl(
                registrationRepository,
                mock(StudentRepository.class),
                mock(ClassRepository.class),
                mock(ParentRepository.class),
                studentClassRepository,
                invoiceRepository,
                partnerRepository,
                mock(NotificationRepository.class),
                mock(AttendanceRepository.class),
                fileService,
                moovPassKeyService,
                revenueLedgerService,
                mock(TuitionPaymentIntentRepository.class),
                tuitionChargeRepository,
                mock(TuitionPaymentGatewayResolver.class),
                mock(NotificationService.class),
                mock(com.moovpark.moovparkbackend.services.TenantLanguageService.class),
                mock(BankAccountService.class));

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
    }

    private RegistrationRequest paidRegistration() {
        return RegistrationRequest.builder()
                .id(1).studentId(100).classId(20).parentId(200).partnerId(10)
                .status(RegistrationStatus.PAID).build();
    }

    private ConfirmInvoiceRequest req() {
        return new ConfirmInvoiceRequest(1, BigDecimal.valueOf(1_000_000), "note", 0, null,
                false, null, null, null, null);
    }

    @Test
    void confirmInvoice_locksChargeBeforeRegistration_whenChargeExists() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10);

        InOrder order = inOrder(tuitionChargeRepository, registrationRepository);
        order.verify(tuitionChargeRepository).findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE);
        order.verify(registrationRepository).findByIdForUpdate(1);
    }

    @Test
    void confirmInvoice_settlesDueCharge_afterConfirming() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = TuitionCharge.builder().id(5).registrationRequestId(1).status(TuitionChargeStatus.DUE)
                .totalAmount(BigDecimal.valueOf(1_000_000)).build();
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.of(charge));

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10);

        assertThat(charge.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
        assertThat(charge.getInvoiceId()).isEqualTo(777);
        assertThat(charge.getPaidAt()).isNotNull();
        verify(tuitionChargeRepository).save(charge);
    }

    @Test
    void confirmInvoice_noChargeForRegistration_doesNotTouchChargeSave() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        when(tuitionChargeRepository.findByRegistrationRequestIdAndStatusForUpdate(1, TuitionChargeStatus.DUE))
                .thenReturn(Optional.empty());

        service.confirmInvoice(req(), new MockMultipartFile("proof", "a.jpg", "image/jpeg", new byte[]{1}), 10);

        verify(tuitionChargeRepository, never()).save(any());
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

        assertThat(service.confirmChargePayment(charge, "PAYOS", "tx1")).isEmpty();
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void confirmChargePayment_registrationNotPaid_returnsEmpty() {
        var registration = paidRegistration();
        registration.setStatus(RegistrationStatus.CONFIRMED);
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = dueChargeFor(registration);

        assertThat(service.confirmChargePayment(charge, "PAYOS", "tx1")).isEmpty();
        verifyNoInteractions(invoiceRepository);
    }

    @Test
    void confirmChargePayment_success_returnsInvoiceAndConfirmsRegistration() {
        var registration = paidRegistration();
        when(registrationRepository.findByIdForUpdate(1)).thenReturn(Optional.of(registration));
        var charge = dueChargeFor(registration);

        var result = service.confirmChargePayment(charge, "PAYOS", "tx1");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(777);
        assertThat(registration.getStatus()).isEqualTo(RegistrationStatus.CONFIRMED);
        verify(registrationRepository).save(registration);
    }
}
