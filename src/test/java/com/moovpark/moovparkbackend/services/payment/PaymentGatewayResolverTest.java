package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.Partner;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentGatewayResolverTest {

    private PaymentGateway gateway(PaymentProvider provider, boolean available) {
        PaymentGateway gw = mock(PaymentGateway.class);
        when(gw.provider()).thenReturn(provider);
        when(gw.isAvailable()).thenReturn(available);
        return gw;
    }

    @Test
    void vietnamGoesToVnPayAndInternationalToPayPal() {
        PaymentGateway vnpay = gateway(PaymentProvider.VNPAY, true);
        PaymentGateway paypal = gateway(PaymentProvider.PAYPAL, true);
        PaymentGatewayResolver resolver = new PaymentGatewayResolver(
                List.of(vnpay, paypal, gateway(PaymentProvider.STRIPE, true)));

        assertThat(resolver.resolveFor(Partner.builder().country("VN").build())).isSameAs(vnpay);
        assertThat(resolver.resolveFor(Partner.builder().country("US").build())).isSameAs(paypal);
        assertThat(resolver.resolveFor(Partner.builder().country("FR").build())).isSameAs(paypal);
        // Country null được niêm yết USD (CurrencyResolver) → cũng phải đi PayPal.
        assertThat(resolver.resolveForCountry(null)).isSameAs(paypal);
    }

    @Test
    void internationalFallsBackToVnPayWhenPayPalUnavailable() {
        PaymentGateway vnpay = gateway(PaymentProvider.VNPAY, true);
        PaymentGatewayResolver resolver = new PaymentGatewayResolver(
                List.of(vnpay, gateway(PaymentProvider.PAYPAL, false)));

        assertThat(resolver.resolveForCountry("US")).isSameAs(vnpay);
    }
}
