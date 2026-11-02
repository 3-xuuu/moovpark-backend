package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** docs/VONG_DOI_HOC_VIEN_PLAN.md Đợt 0 / B3: dọn link thanh toán + phiếu thu khi đơn đổi trạng thái. */
class RegistrationPaymentCleanupTest {

    private TuitionPaymentIntentRepository intentRepository;
    private TuitionChargeRepository chargeRepository;
    private TuitionCreditHoldService tuitionCreditHolds;
    private RegistrationPaymentCleanup cleanup;

    @BeforeEach
    void setUp() {
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        chargeRepository = mock(TuitionChargeRepository.class);
        tuitionCreditHolds = mock(TuitionCreditHoldService.class);
        cleanup = new RegistrationPaymentCleanup(intentRepository, chargeRepository, mock(VendorLinkCanceller.class),
                tuitionCreditHolds);
    }

    private TuitionPaymentIntent intent(long id, TuitionPaymentSourceType type, TuitionPaymentIntentStatus status) {
        return TuitionPaymentIntent.builder().id(id).sourceType(type).sourceRefId(1).status(status).build();
    }

    private TuitionCharge charge(int id, TuitionChargeStatus status) {
        return TuitionCharge.builder().id(id).registrationRequestId(1).status(status).build();
    }

    @Test
    void cancelPendingIntents_cancelsRegistrationLinksAndChargeLinks_butLeavesPaidOnesAlone() {
        var ownLink = intent(1, TuitionPaymentSourceType.REGISTRATION, TuitionPaymentIntentStatus.PENDING);
        var alreadyPaid = intent(2, TuitionPaymentSourceType.REGISTRATION, TuitionPaymentIntentStatus.PAID);
        var chargeLink = intent(3, TuitionPaymentSourceType.TUITION_CHARGE, TuitionPaymentIntentStatus.PENDING);
        when(intentRepository.findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(
                TuitionPaymentSourceType.REGISTRATION, 1)).thenReturn(List.of(ownLink, alreadyPaid));
        when(chargeRepository.findByRegistrationRequestId(1)).thenReturn(List.of(charge(5, TuitionChargeStatus.DUE)));
        when(intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(
                eq(TuitionPaymentSourceType.TUITION_CHARGE), anyCollection(), eq(TuitionPaymentIntentStatus.PENDING)))
                .thenReturn(List.of(chargeLink));

        int cancelled = cleanup.cancelPendingIntents(1);

        assertThat(cancelled).isEqualTo(2);
        assertThat(ownLink.getStatus()).isEqualTo(TuitionPaymentIntentStatus.CANCELLED);
        assertThat(chargeLink.getStatus()).isEqualTo(TuitionPaymentIntentStatus.CANCELLED);
        assertThat(alreadyPaid.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
        // V119: a cancelled pending intent must free the credit it was holding, without touching a PAID one.
        verify(tuitionCreditHolds).release(1L);
        verify(tuitionCreditHolds).release(3L);
        verify(tuitionCreditHolds, never()).release(2L);
    }

    @Test
    void cancelPendingIntents_withNothingToCancel_writesNothing() {
        when(intentRepository.findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(any(), any())).thenReturn(List.of());
        when(chargeRepository.findByRegistrationRequestId(1)).thenReturn(List.of());

        assertThat(cleanup.cancelPendingIntents(1)).isZero();

        verify(intentRepository, never()).saveAll(any());
    }

    @Test
    void cancelOpenCharges_cancelsDraftAndDue_butNeverAPaidCharge() {
        var draft = charge(1, TuitionChargeStatus.DRAFT);
        var due = charge(2, TuitionChargeStatus.DUE);
        var paid = charge(3, TuitionChargeStatus.PAID);
        when(chargeRepository.findByRegistrationRequestId(1)).thenReturn(List.of(draft, due, paid));
        when(intentRepository.findBySourceTypeAndSourceRefIdOrderByCreatedAtDesc(any(), any())).thenReturn(List.of());
        when(intentRepository.findBySourceTypeAndSourceRefIdInAndStatus(any(), anyCollection(), any()))
                .thenReturn(List.of());

        int cancelled = cleanup.cancelOpenChargesAndIntents(1);

        assertThat(cancelled).isEqualTo(2);
        assertThat(draft.getStatus()).isEqualTo(TuitionChargeStatus.CANCELLED);
        assertThat(due.getStatus()).isEqualTo(TuitionChargeStatus.CANCELLED);
        assertThat(paid.getStatus()).isEqualTo(TuitionChargeStatus.PAID);
    }
}
