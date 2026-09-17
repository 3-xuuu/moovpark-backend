package com.moovpark.moovparkbackend.services.quota;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.models.AiCreditTopUpGrant;
import com.moovpark.moovparkbackend.models.AiCreditTopUpReservation;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpGrantRepository;
import com.moovpark.moovparkbackend.repositories.AiCreditTopUpReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiCreditTopUpWalletServiceTest {
    private AiCreditTopUpGrantRepository grants;
    private AiCreditTopUpReservationRepository reservations;
    private AiCreditTopUpWalletService service;

    @BeforeEach void setUp() {
        grants = mock(AiCreditTopUpGrantRepository.class);
        reservations = mock(AiCreditTopUpReservationRepository.class);
        service = new AiCreditTopUpWalletService(grants, reservations, new ObjectMapper());
        when(reservations.findByReferenceKey(anyString())).thenReturn(Optional.empty());
        when(reservations.lockExpired(anyInt(), any())).thenReturn(List.of());
        when(reservations.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test void reservesOldestExpiryFirstAndRejectsWhenTotalIsShort() {
        AiCreditTopUpGrant first = grant(1, 3, 1);
        AiCreditTopUpGrant second = grant(2, 5, 2);
        when(grants.lockSpendableFifo(eq(7), any())).thenReturn(List.of(first, second));

        var result = service.reserve(7, "turn-1", 6, 300);

        assertThat(result.allowed()).isTrue();
        assertThat(first.getRemainingCredits()).isZero();
        assertThat(second.getRemainingCredits()).isEqualTo(2);

        when(grants.lockSpendableFifo(eq(7), any())).thenReturn(List.of(second));
        var denied = service.reserve(7, "turn-2", 3, 300);
        assertThat(denied.allowed()).isFalse();
        assertThat(second.getRemainingCredits()).isEqualTo(2);
    }

    @Test void settleReturnsUnusedCreditsToLaterAllocation() {
        AiCreditTopUpGrant first = grant(1, 3, 1);
        AiCreditTopUpGrant second = grant(2, 5, 2);
        when(grants.lockSpendableFifo(eq(7), any())).thenReturn(List.of(first, second));
        final AiCreditTopUpReservation[] saved = new AiCreditTopUpReservation[1];
        when(reservations.save(any())).thenAnswer(i -> saved[0] = i.getArgument(0));
        service.reserve(7, "turn-1", 6, 300);
        when(reservations.lockByReferenceKey("turn-1")).thenReturn(Optional.of(saved[0]));
        when(grants.lockById(1)).thenReturn(Optional.of(first));
        when(grants.lockById(2)).thenReturn(Optional.of(second));

        service.settle("turn-1", 4);

        assertThat(first.getRemainingCredits()).isZero();
        assertThat(second.getRemainingCredits()).isEqualTo(4);
        assertThat(saved[0].getStatus()).isEqualTo(AiCreditTopUpReservation.Status.SETTLED);
        assertThat(saved[0].getUsedCredits()).isEqualTo(4);
    }

    private AiCreditTopUpGrant grant(int id, int remaining, int expiryMonths) {
        return AiCreditTopUpGrant.builder().id(id).rootPartnerId(7).invoiceId(100 + id)
                .packCode("AI_PACK_1K").grantedCredits(remaining).remainingCredits(remaining)
                .expiresAt(LocalDateTime.now().plusMonths(expiryMonths)).build();
    }
}
