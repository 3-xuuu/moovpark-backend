package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionCharge;
import com.moovpark.moovparkbackend.models.enums.TuitionChargeStatus;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionChargeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** TC-E-04: the same charge is not reminded twice inside the cooldown window. */
class TuitionReminderServiceTest {
    private final TuitionChargeRepository charges = mock(TuitionChargeRepository.class);
    private final ParentRepository parents = mock(ParentRepository.class);
    private final PartnerRepository partners = mock(PartnerRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final TenantLanguageService language = mock(TenantLanguageService.class);
    private final TuitionReminderService service = new TuitionReminderService(charges, parents, partners, notifications, language);

    @BeforeEach void fixtures() {
        var charge = TuitionCharge.builder().id(7).partnerId(1).parentId(3).status(TuitionChargeStatus.DUE)
                .totalAmount(new BigDecimal("100000")).currencyCode("VND").build();
        when(charges.findAllById(any())).thenReturn(List.of(charge));
        when(parents.findById(3)).thenReturn(Optional.of(Parent.builder().userId(11).build()));
        when(partners.findById(1)).thenReturn(Optional.of(Partner.builder().id(1).build()));
        when(language.uiLangFor(anyInt())).thenReturn("vi");
    }

    @Test void firstReminderIsDeliveredAndStamped() {
        when(charges.markReminded(eq(7), any(), any())).thenReturn(1);

        var result = service.remind(Set.of(1), List.of(7));

        assertThat(result.sent()).isEqualTo(1);
        assertThat(result.skippedRecent()).isZero();
        verify(notifications).notifyParentUser(eq(1), eq(11), any(), any(), any());
    }

    @Test void secondReminderInsideTheWindowIsSkipped() {
        when(charges.markReminded(eq(7), any(), any())).thenReturn(0);

        var result = service.remind(Set.of(1), List.of(7));

        assertThat(result.sent()).isZero();
        assertThat(result.skippedRecent()).isEqualTo(1);
        verify(notifications, never()).notifyParentUser(any(), any(), any(), any(), any());
    }

    @Test void windowIsAboutADay() {
        when(charges.markReminded(eq(7), any(), any())).thenReturn(1);
        LocalDateTime before = LocalDateTime.now();

        service.remind(Set.of(1), List.of(7));

        var threshold = org.mockito.ArgumentCaptor.forClass(LocalDateTime.class);
        verify(charges).markReminded(eq(7), any(), threshold.capture());
        assertThat(threshold.getValue()).isBetween(before.minusHours(24).minusSeconds(5), LocalDateTime.now().minusHours(24).plusSeconds(5));
    }
}
