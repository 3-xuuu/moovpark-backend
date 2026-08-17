package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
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
    private TuitionPaymentApplyDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        intentRepository = mock(TuitionPaymentIntentRepository.class);
        registrationApplier = mock(TuitionPaymentApplier.class);
        when(registrationApplier.sourceType()).thenReturn(TuitionPaymentSourceType.REGISTRATION);
        guestOrderApplier = mock(TuitionPaymentApplier.class);
        when(guestOrderApplier.sourceType()).thenReturn(TuitionPaymentSourceType.GUEST_ORDER);

        dispatcher = new TuitionPaymentApplyDispatcher(
                List.of(registrationApplier, guestOrderApplier), intentRepository);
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
}
