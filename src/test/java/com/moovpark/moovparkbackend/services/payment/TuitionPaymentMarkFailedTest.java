package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.TuitionCreditHoldService;
import com.moovpark.moovparkbackend.services.UnappliedPaymentService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TuitionPaymentMarkFailedTest {

    private final TuitionPaymentIntentRepository repo = mock(TuitionPaymentIntentRepository.class);
    private final TuitionCreditHoldService holds = mock(TuitionCreditHoldService.class);
    private final TuitionPaymentApplyDispatcher dispatcher =
            new TuitionPaymentApplyDispatcher(List.of(), repo, mock(UnappliedPaymentService.class), holds);

    private TuitionPaymentIntent intent(TuitionPaymentIntentStatus status) {
        TuitionPaymentIntent i = new TuitionPaymentIntent();
        i.setStatus(status);
        when(repo.findById(5L)).thenReturn(Optional.of(i));
        return i;
    }

    @Test
    void pendingIntentBecomesFailed() {
        var i = intent(TuitionPaymentIntentStatus.PENDING);
        dispatcher.markFailed(5L);
        assertEquals(TuitionPaymentIntentStatus.FAILED, i.getStatus());
        verify(repo).save(i);
        // the reserved credit must be free for the retry, not only after the 5-minute sweep
        verify(holds).release(5L);
    }

    @Test
    void lateFailureNeverOverwritesAPaidIntent() {
        var i = intent(TuitionPaymentIntentStatus.PAID);
        dispatcher.markFailed(5L);
        assertEquals(TuitionPaymentIntentStatus.PAID, i.getStatus());
        verify(repo, never()).save(any());
        verify(holds, never()).release(any());
    }
}
