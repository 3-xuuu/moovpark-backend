package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.UnappliedPayment;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.repositories.UnappliedPaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 / B3: tiền đã vào cổng mà không áp được phải thành một dòng có người xử lý. */
class UnappliedPaymentServiceTest {

    private UnappliedPaymentRepository repository;
    private TuitionPaymentIntentRepository intentRepository;
    private PartnerRepository partnerRepository;
    private NotificationService notificationService;
    private UnappliedPaymentService service;

    @BeforeEach
    void setUp() {
        repository = mock(UnappliedPaymentRepository.class);
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        notificationService = mock(NotificationService.class);
        service = new UnappliedPaymentService(repository, intentRepository, partnerRepository, notificationService);
        // Chi nhánh 22 thuộc trung tâm gốc 10.
        when(partnerRepository.findById(22)).thenReturn(Optional.of(Partner.builder().id(22).parentId(10).name("Branch").build()));
    }

    private TuitionPaymentIntent intent(TuitionPaymentIntentStatus status) {
        return TuitionPaymentIntent.builder().id(9L).sourceType(TuitionPaymentSourceType.REGISTRATION)
                .sourceRefId(1).partnerId(22).provider(TuitionPaymentProvider.PAYOS)
                .amount(new BigDecimal("1500000.00")).currencyCode("VND").status(status).build();
    }

    @Test
    void record_cancelledIntent_savesRowAndTellsAccountantsOfTheRootTenant() {
        when(intentRepository.findById(9L)).thenReturn(Optional.of(intent(TuitionPaymentIntentStatus.CANCELLED)));
        when(repository.existsByIntentIdAndTransactionId(9L, "txn")).thenReturn(false);

        service.record(9L, 1_500_000L, "txn", "PAYOS");

        ArgumentCaptor<UnappliedPayment> saved = ArgumentCaptor.forClass(UnappliedPayment.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getReason()).isEqualTo(UnappliedPayment.REASON_INTENT_CANCELLED);
        assertThat(saved.getValue().getStatus()).isEqualTo(UnappliedPayment.STATUS_OPEN);
        assertThat(saved.getValue().getPartnerId()).isEqualTo(22);
        assertThat(saved.getValue().getPaidAmountVendor()).isEqualTo(1_500_000L);
        // Báo theo ROOT của chi nhánh, không phải chi nhánh: nhân viên kế toán thuộc trung tâm gốc.
        verify(notificationService).notifyStaffRole(eq(10), eq(StaffRole.ACCOUNTANT),
                eq(StaffNotice.PAYMENT_UNAPPLIED), anyString(), anyString());
    }

    @Test
    void record_pendingIntentThatCouldNotBeApplied_isNotApplied() {
        when(intentRepository.findById(9L)).thenReturn(Optional.of(intent(TuitionPaymentIntentStatus.PENDING)));

        service.record(9L, 100L, "txn", "VNPAY");

        ArgumentCaptor<UnappliedPayment> saved = ArgumentCaptor.forClass(UnappliedPayment.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getReason()).isEqualTo(UnappliedPayment.REASON_NOT_APPLIED);
    }

    @Test
    void record_sameWebhookTwice_writesAndNotifiesOnlyOnce() {
        when(intentRepository.findById(9L)).thenReturn(Optional.of(intent(TuitionPaymentIntentStatus.CANCELLED)));
        when(repository.existsByIntentIdAndTransactionId(9L, "txn")).thenReturn(true);

        service.record(9L, 1_500_000L, "txn", "PAYOS");

        verify(repository, never()).save(any());
        verifyNoInteractions(notificationService);
    }

    @Test
    void record_withoutTransactionId_dedupesOnTheIntentAlone() {
        when(intentRepository.findById(9L)).thenReturn(Optional.of(intent(TuitionPaymentIntentStatus.CANCELLED)));
        when(repository.existsByIntentIdAndTransactionIdIsNull(9L)).thenReturn(true);

        service.record(9L, 1_500_000L, null, "PAYOS");

        verify(repository, never()).save(any());
    }

    @Test
    void record_paidIntent_isNotAnIncident() {
        when(intentRepository.findById(9L)).thenReturn(Optional.of(intent(TuitionPaymentIntentStatus.PAID)));

        service.record(9L, 1_500_000L, "txn", "PAYOS");

        verify(repository, never()).save(any());
    }

    @Test
    void resolve_needsANote_andOnlyForAnOpenRowInScope() {
        var open = UnappliedPayment.builder().id(1).partnerId(22).intentId(9L)
                .sourceType(TuitionPaymentSourceType.REGISTRATION).sourceRefId(1).providerTag("PAYOS")
                .paidAmountVendor(1L).reason(UnappliedPayment.REASON_NOT_APPLIED).build();
        when(repository.findById(1)).thenReturn(Optional.of(open));

        assertThatThrownBy(() -> service.resolve(1, List.of(22), UnappliedPayment.RESOLUTION_REFUNDED_OUTSIDE, " ", 7))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.resolve(1, List.of(22), "WHATEVER", "note", 7))
                .isInstanceOf(BusinessException.class);
        // Ngoài phạm vi của caller → coi như không tồn tại (không lộ dữ liệu tenant khác).
        assertThatThrownBy(() -> service.resolve(1, List.of(99), UnappliedPayment.RESOLUTION_HANDLED_MANUALLY, "n", 7))
                .isInstanceOf(ResourceNotFoundException.class);

        var row = service.resolve(1, List.of(22), UnappliedPayment.RESOLUTION_REFUNDED_OUTSIDE, " refunded via bank ", 7);

        assertThat(open.getStatus()).isEqualTo(UnappliedPayment.STATUS_RESOLVED);
        assertThat(open.getResolutionNote()).isEqualTo("refunded via bank");
        assertThat(open.getResolvedBy()).isEqualTo(7);
        assertThat(open.getResolvedAt()).isNotNull();
        assertThat(row.status()).isEqualTo(UnappliedPayment.STATUS_RESOLVED);

        // Đã đóng thì không đóng lại.
        assertThatThrownBy(() -> service.resolve(1, List.of(22), UnappliedPayment.RESOLUTION_HANDLED_MANUALLY, "again", 7))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already");
    }
}
