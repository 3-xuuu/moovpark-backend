package com.moovpark.moovparkbackend.services.quota;

import com.moovpark.moovparkbackend.dto.response.AiCreditResponses.CreditBalance;
import com.moovpark.moovparkbackend.models.AiCreditAlertDelivery;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.AiCreditAlertDeliveryRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AiCreditAlertJobTest {

    private AiCreditBalanceService balanceService;
    private AiCreditAlertDeliveryRepository deliveries;
    private EmailService emailService;
    private AiCreditAlertJob job;

    @BeforeEach
    void setUp() {
        balanceService = mock(AiCreditBalanceService.class);
        deliveries = mock(AiCreditAlertDeliveryRepository.class);
        emailService = mock(EmailService.class);
        job = new AiCreditAlertJob(mock(PartnerRepository.class), balanceService, deliveries, emailService);
    }

    @Test
    void sendsAndPersistsThe80PercentWarning() {
        Partner root = root();
        when(balanceService.forRoot(7)).thenReturn(balance(80, 800));

        job.checkRoot(root);

        ArgumentCaptor<AiCreditAlertDelivery> marker = ArgumentCaptor.forClass(AiCreditAlertDelivery.class);
        verify(deliveries).saveAndFlush(marker.capture());
        assertThat(marker.getValue().getPeriodStart()).isEqualTo(LocalDate.of(2026, 9, 1));
        assertThat(marker.getValue().getThresholdPercent()).isEqualTo(80);
        verify(emailService).sendEmail(eq("admin@example.com"), contains("80%"), contains("800 / 1000"));
    }

    @Test
    void doesNotSendAnAlreadyDeliveredWarning() {
        Partner root = root();
        when(balanceService.forRoot(7)).thenReturn(balance(100, 1000));
        when(deliveries.existsByRootPartnerIdAndPeriodStartAndThresholdPercent(
                7, LocalDate.of(2026, 9, 1), 100)).thenReturn(true);

        job.checkRoot(root);

        verify(deliveries, never()).saveAndFlush(any());
        verifyNoInteractions(emailService);
    }

    @Test
    void skipsStaleBalances() {
        Partner root = root();
        CreditBalance stale = new CreditBalance(7, "2026-09-01", 1000, 900, 0, 900,
                100, 90, false, true, 0, List.of(), List.of(), true, 0, 100);
        when(balanceService.forRoot(7)).thenReturn(stale);

        job.checkRoot(root);

        verifyNoInteractions(deliveries, emailService);
    }

    @Test
    void topUpBufferPreventsFalseExhaustedEmail() {
        Partner root = root();
        CreditBalance buffered = new CreditBalance(7, "2026-09-01", 1000, 1000, 0, 1000,
                0, 100, false, true, 0, List.of(), List.of(), false, 500, 500);
        when(balanceService.forRoot(7)).thenReturn(buffered);

        job.checkRoot(root);

        verify(emailService).sendEmail(eq("admin@example.com"), contains("80%"), anyString());
        verify(emailService, never()).sendEmail(anyString(), contains("used up"), anyString());
    }

    private Partner root() {
        Partner root = Partner.builder().name("Kids & Co").email("admin@example.com").build();
        root.setId(7);
        return root;
    }

    private CreditBalance balance(int percent, int used) {
        return new CreditBalance(7, "2026-09-01", 1000, used, 0, used,
                Math.max(0, 1000 - used), percent, false, true, 0,
                List.of(), List.of(), false, 0, Math.max(0, 1000 - used));
    }
}
