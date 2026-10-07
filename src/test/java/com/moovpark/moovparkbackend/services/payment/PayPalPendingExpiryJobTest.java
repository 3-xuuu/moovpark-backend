package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PayPalPendingExpiryJobTest {

    @Test
    void checksEveryStalePayPalInvoiceAndSurvivesOneFailure() {
        InvoiceSubscriptionRepository repo = mock(InvoiceSubscriptionRepository.class);
        PaymentService paymentService = mock(PaymentService.class);
        when(repo.findPendingByProviderCreatedBefore(eq("PAYPAL"), any())).thenReturn(List.of(
                InvoiceSubscription.builder().orderId("A").build(),
                InvoiceSubscription.builder().orderId("B").build()));
        when(paymentService.expireIfAbandoned(eq("A"), anyString())).thenThrow(new RuntimeException("PayPal down"));
        when(paymentService.expireIfAbandoned(eq("B"), anyString())).thenReturn(true);

        PayPalPendingExpiryJob job = new PayPalPendingExpiryJob(repo, paymentService);
        ReflectionTestUtils.setField(job, "enabled", true);
        ReflectionTestUtils.setField(job, "expiryHours", 24L);
        job.expireAbandoned();

        verify(paymentService).expireIfAbandoned(eq("A"), anyString());
        verify(paymentService).expireIfAbandoned(eq("B"), anyString());
    }

    @Test
    void disabledJobDoesNothing() {
        InvoiceSubscriptionRepository repo = mock(InvoiceSubscriptionRepository.class);
        PayPalPendingExpiryJob job = new PayPalPendingExpiryJob(repo, mock(PaymentService.class));
        ReflectionTestUtils.setField(job, "enabled", false);

        job.expireAbandoned();

        verifyNoInteractions(repo);
    }
}
