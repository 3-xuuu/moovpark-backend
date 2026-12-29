package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.UnappliedPaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Trọng tâm: dispatcher route ĐÚNG applier theo sourceType của intent, không
 * đoán mù/gọi nhầm nghiệp vụ khác — webhook chỉ biết orderCode (= intent.id).
 */
class TuitionPaymentApplyDispatcherTest {

    private TuitionPaymentIntentRepository intentRepository;
    private TuitionPaymentApplier registrationApplier;
    private TuitionPaymentApplier guestOrderApplier;
    private UnappliedPaymentService unappliedPaymentService;
    private TuitionPaymentApplyDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        unappliedPaymentService = mock(UnappliedPaymentService.class);
        registrationApplier = mock(TuitionPaymentApplier.class);
        when(registrationApplier.sourceType()).thenReturn(TuitionPaymentSourceType.REGISTRATION);
        guestOrderApplier = mock(TuitionPaymentApplier.class);
        when(guestOrderApplier.sourceType()).thenReturn(TuitionPaymentSourceType.GUEST_ORDER);

        dispatcher = new TuitionPaymentApplyDispatcher(
                List.of(registrationApplier, guestOrderApplier), intentRepository, unappliedPaymentService,
                mock(com.moovpark.moovparkbackend.services.TuitionCreditHoldService.class));
    }

    @Test
    void apply_routesToRegistrationApplier_whenIntentSourceTypeIsRegistration() {
        var intent = TuitionPaymentIntent.builder()
                .id(1L).sourceType(TuitionPaymentSourceType.REGISTRATION).build();
        when(intentRepository.findById(1L)).thenReturn(Optional.of(intent));
        when(registrationApplier.applyOnlinePayment(1L, 100L, "txn", "PAYOS")).thenReturn(true);

        boolean applied = dispatcher.apply(1L, 100L, "txn", "PAYOS");

        assertThat(applied).isTrue();
        verify(registrationApplier).applyOnlinePayment(1L, 100L, "txn", "PAYOS");
        verify(guestOrderApplier, never()).applyOnlinePayment(any(), anyLong(), any(), any());
    }

    @Test
    void apply_routesToGuestOrderApplier_whenIntentSourceTypeIsGuestOrder() {
        var intent = TuitionPaymentIntent.builder()
                .id(2L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).build();
        when(intentRepository.findById(2L)).thenReturn(Optional.of(intent));
        when(guestOrderApplier.applyOnlinePayment(2L, 200L, "txn", "PAYOS")).thenReturn(true);

        boolean applied = dispatcher.apply(2L, 200L, "txn", "PAYOS");

        assertThat(applied).isTrue();
        verify(guestOrderApplier).applyOnlinePayment(2L, 200L, "txn", "PAYOS");
        verify(registrationApplier, never()).applyOnlinePayment(any(), anyLong(), any(), any());
    }

    @Test
    void apply_intentNotFound_returnsFalse_touchesNoApplier() {
        when(intentRepository.findById(99L)).thenReturn(Optional.empty());

        boolean applied = dispatcher.apply(99L, 100L, "txn", "PAYOS");

        assertThat(applied).isFalse();
        verify(registrationApplier, never()).applyOnlinePayment(any(), anyLong(), any(), any());
        verify(guestOrderApplier, never()).applyOnlinePayment(any(), anyLong(), any(), any());
    }

    @Test
    void apply_applierReturnsFalse_recordsUnappliedPayment() {
        var intent = TuitionPaymentIntent.builder()
                .id(3L).sourceType(TuitionPaymentSourceType.REGISTRATION).build();
        when(intentRepository.findById(3L)).thenReturn(Optional.of(intent));
        when(registrationApplier.applyOnlinePayment(3L, 500L, "txn-3", "VNPAY")).thenReturn(false);

        boolean applied = dispatcher.apply(3L, 500L, "txn-3", "VNPAY");

        assertThat(applied).isFalse();
        verify(unappliedPaymentService).record(3L, 500L, "txn-3", "VNPAY");
    }

    @Test
    void apply_applierThrows_recordsUnappliedAndReturnsFalse() {
        var intent = TuitionPaymentIntent.builder()
                .id(6L).sourceType(TuitionPaymentSourceType.TUITION_CHARGE).build();
        when(intentRepository.findById(6L)).thenReturn(Optional.of(intent));
        when(registrationApplier.sourceType()).thenReturn(TuitionPaymentSourceType.TUITION_CHARGE);
        when(registrationApplier.applyOnlinePayment(6L, 500L, "txn-6", "PAYOS"))
                .thenThrow(new IllegalStateException("mixed invoice missing"));
        dispatcher = new TuitionPaymentApplyDispatcher(
                List.of(registrationApplier), intentRepository, unappliedPaymentService,
                mock(com.moovpark.moovparkbackend.services.TuitionCreditHoldService.class));

        boolean applied = dispatcher.apply(6L, 500L, "txn-6", "PAYOS");

        assertThat(applied).isFalse();
        verify(unappliedPaymentService).record(6L, 500L, "txn-6", "PAYOS");
    }

    @Test
    void apply_applierReturnsTrue_doesNotRecordUnapplied() {
        var intent = TuitionPaymentIntent.builder()
                .id(4L).sourceType(TuitionPaymentSourceType.REGISTRATION).build();
        when(intentRepository.findById(4L)).thenReturn(Optional.of(intent));
        when(registrationApplier.applyOnlinePayment(4L, 500L, "txn-4", "PAYOS")).thenReturn(true);

        dispatcher.apply(4L, 500L, "txn-4", "PAYOS");

        verifyNoInteractions(unappliedPaymentService);
    }

    @Test
    void apply_unappliedRecordingFails_stillReturnsFalseWithoutThrowing() {
        var intent = TuitionPaymentIntent.builder()
                .id(5L).sourceType(TuitionPaymentSourceType.REGISTRATION).build();
        when(intentRepository.findById(5L)).thenReturn(Optional.of(intent));
        when(registrationApplier.applyOnlinePayment(5L, 500L, "txn-5", "PAYOS")).thenReturn(false);
        doThrow(new RuntimeException("db down")).when(unappliedPaymentService)
                .record(5L, 500L, "txn-5", "PAYOS");

        // Webhook luôn phải trả 200 → ghi sổ hỏng không được ném ra ngoài.
        boolean applied = dispatcher.apply(5L, 500L, "txn-5", "PAYOS");

        assertThat(applied).isFalse();
    }

    @Test
    void classifyUnapplied_mapsMissingIntentAmountMismatchAndAlreadyProcessed() {
        var intent = TuitionPaymentIntent.builder().id(7L).sourceType(TuitionPaymentSourceType.REGISTRATION)
                .amount(java.math.BigDecimal.valueOf(400_000)).build();
        when(intentRepository.findById(7L)).thenReturn(Optional.of(intent));
        when(intentRepository.findById(8L)).thenReturn(Optional.empty());

        assertThat(dispatcher.classifyUnapplied(8L, 400_000L))
                .isEqualTo(TuitionPaymentApplyDispatcher.UnappliedReason.ORDER_NOT_FOUND);
        assertThat(dispatcher.classifyUnapplied(7L, 1_000L))
                .isEqualTo(TuitionPaymentApplyDispatcher.UnappliedReason.AMOUNT_MISMATCH);
        assertThat(dispatcher.classifyUnapplied(7L, 400_000L))
                .isEqualTo(TuitionPaymentApplyDispatcher.UnappliedReason.ALREADY_PROCESSED);
    }
}
