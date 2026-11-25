package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.payment.TransactionQueryable;
import com.moovpark.moovparkbackend.services.payment.dto.CheckoutPreparation;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Định tuyến cổng của PaymentServiceImpl: đơn USD đi PayPal thì KHÔNG quy đổi VND,
 * và đối soát luôn hỏi đúng cổng đã tạo đơn.
 */
class PaymentServiceImplRoutingTest {

    private SubscriptionService subscriptionService;
    private PaymentGatewayResolver gatewayResolver;
    private InvoiceSubscriptionRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private SettlementConverter settlementConverter;
    private PaymentServiceImpl service;

    private final Partner usPartner = Partner.builder().id(42).country("US").build();

    @BeforeEach
    void setUp() {
        subscriptionService = mock(SubscriptionService.class);
        gatewayResolver = mock(PaymentGatewayResolver.class);
        invoiceRepository = mock(InvoiceSubscriptionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        settlementConverter = mock(SettlementConverter.class);
        service = new PaymentServiceImpl(subscriptionService, gatewayResolver, invoiceRepository,
                partnerRepository, mock(PaymentAuditLogger.class), settlementConverter);
        when(partnerRepository.findById(42)).thenReturn(Optional.of(usPartner));
    }

    private CheckoutPreparation usdPrep() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("AIP000042abcd1234").currency("USD").totalAmount(BigDecimal.valueOf(9900)).build();
        return new CheckoutPreparation(invoice, 9900, "USD", "AI credits", Map.of());
    }

    @Test
    void usdOrderThroughPayPalIsChargedInUsdWithoutConversion() {
        PaymentGateway paypal = mock(PaymentGateway.class);
        when(paypal.provider()).thenReturn(PaymentProvider.PAYPAL);
        when(paypal.acceptsCurrency("USD")).thenReturn(true);
        when(paypal.createCheckout(any())).thenReturn(
                PaymentInitResult.of(PaymentProvider.PAYPAL, "https://paypal.test/approve", "PP1"));
        when(gatewayResolver.resolveFor(usPartner)).thenReturn(paypal);
        CheckoutPreparation prep = usdPrep();
        when(subscriptionService.prepareAiCreditCheckout(eq(usPartner), eq(5000), anyString())).thenReturn(prep);

        var result = service.initAiCreditCheckout(42, 5000, null, "1.2.3.4");

        verifyNoInteractions(settlementConverter);
        ArgumentCaptor<PaymentInitRequest> req = ArgumentCaptor.forClass(PaymentInitRequest.class);
        verify(paypal).createCheckout(req.capture());
        assertThat(req.getValue().currency()).isEqualTo("USD");
        assertThat(req.getValue().amount()).isEqualTo(9900L);
        assertThat(prep.invoice().getPaymentProvider()).isEqualTo("PAYPAL");
        assertThat(prep.invoice().getStripeSessionId()).isEqualTo("PP1");
        assertThat(result.provider()).isEqualTo("paypal");
        assertThat(result.checkoutUrl()).isEqualTo("https://paypal.test/approve");
    }

    @Test
    void usdOrderFallingBackToVnPayIsConverted() {
        PaymentGateway vnpay = mock(PaymentGateway.class);
        when(vnpay.provider()).thenReturn(PaymentProvider.VNPAY);
        when(vnpay.acceptsCurrency("USD")).thenReturn(false);
        when(vnpay.createCheckout(any())).thenReturn(PaymentInitResult.of(PaymentProvider.VNPAY, "https://vnpay.test"));
        when(gatewayResolver.resolveFor(usPartner)).thenReturn(vnpay);
        CheckoutPreparation prep = usdPrep();
        CheckoutPreparation converted = new CheckoutPreparation(prep.invoice(), 2_574_000, "VND", "AI credits", Map.of());
        when(subscriptionService.prepareAiCreditCheckout(eq(usPartner), eq(5000), anyString())).thenReturn(prep);
        when(settlementConverter.toSettlement(prep, new BigDecimal("26000"))).thenReturn(converted);

        service.initAiCreditCheckout(42, 5000, new BigDecimal("26000"), "1.2.3.4");

        ArgumentCaptor<PaymentInitRequest> req = ArgumentCaptor.forClass(PaymentInitRequest.class);
        verify(vnpay).createCheckout(req.capture());
        assertThat(req.getValue().currency()).isEqualTo("VND");
        assertThat(prep.invoice().getPaymentProvider()).isEqualTo("VNPAY");
    }

    @Test
    void usdTalentWalletTopUpFallingBackToVnPayIsRefusedBeforeAnyOrderExists() {
        // TALENT_PLAN B3: ví USD chỉ ghi có đơn USD. Quy đổi sang VND qua VNPAY thì tới lúc ghi có mới lỗi, khi khách đã trả tiền.
        PaymentGateway vnpay = mock(PaymentGateway.class);
        when(vnpay.provider()).thenReturn(PaymentProvider.VNPAY);
        when(vnpay.acceptsCurrency("USD")).thenReturn(false);
        when(gatewayResolver.resolveFor(usPartner)).thenReturn(vnpay);
        when(subscriptionService.prepareTalentWalletCheckout(eq(usPartner), eq(5000L), anyString(), any()))
                .thenReturn(usdPrep());

        var error = org.assertj.core.api.Assertions.catchThrowableOfType(
                () -> service.initTalentWalletCheckout(42, 5000, null, new BigDecimal("26000"), "1.2.3.4"),
                com.moovpark.moovparkbackend.exceptions.BusinessException.class);

        assertThat(error.getErrorCode()).isEqualTo("TALENT_WALLET_GATEWAY_UNAVAILABLE");
        verify(invoiceRepository, never()).save(any());
        verify(vnpay, never()).createCheckout(any());
        verifyNoInteractions(settlementConverter);
    }

    @Test
    void reconcileUsesProviderStoredOnInvoice() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("SUB000042abcd1234").partnerId(42).paymentProvider("PAYPAL")
                .stripeSessionId("PP1").createdAt(LocalDateTime.now()).build();
        when(invoiceRepository.findByOrderId("SUB000042abcd1234")).thenReturn(Optional.of(invoice));
        PaymentGateway paypal = mock(PaymentGateway.class, withSettings().extraInterfaces(TransactionQueryable.class));
        when(gatewayResolver.resolve(PaymentProvider.PAYPAL)).thenReturn(paypal);
        when(((TransactionQueryable) paypal).queryTransaction(eq("SUB000042abcd1234"), any(), any(), eq("PP1")))
                .thenReturn(PaymentVerification.invalid("not approved yet"));

        var result = service.reconcileOrder("SUB000042abcd1234", null);

        assertThat(result.status()).isEqualTo("INVALID");
        verify(gatewayResolver, never()).resolveFor(any());
    }

    @Test
    void legacyInvoiceWithoutProviderReconcilesThroughVnPay() {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("SUB000042abcd1234").partnerId(42).createdAt(LocalDateTime.now()).build();
        when(invoiceRepository.findByOrderId("SUB000042abcd1234")).thenReturn(Optional.of(invoice));
        PaymentGateway vnpay = mock(PaymentGateway.class, withSettings().extraInterfaces(TransactionQueryable.class));
        when(gatewayResolver.resolve(PaymentProvider.VNPAY)).thenReturn(vnpay);
        when(((TransactionQueryable) vnpay).queryTransaction(any(), any(), any(), any()))
                .thenReturn(PaymentVerification.invalid("pending"));

        service.reconcileOrder("SUB000042abcd1234", null);

        verify(gatewayResolver).resolve(PaymentProvider.VNPAY);
    }

    private PaymentGateway callbackGateway(PaymentProvider provider, PaymentVerification result) {
        PaymentGateway gateway = mock(PaymentGateway.class);
        when(gateway.provider()).thenReturn(provider);
        when(gateway.verifyCallback(any())).thenReturn(result);
        when(gatewayResolver.resolve(provider)).thenReturn(gateway);
        return gateway;
    }

    private InvoiceSubscription pendingInvoice(String provider, long totalAmount, String currency) {
        InvoiceSubscription invoice = InvoiceSubscription.builder()
                .orderId("SUB000042abcd1234").partnerId(42).paymentProvider(provider)
                .totalAmount(BigDecimal.valueOf(totalAmount)).currency(currency).build();
        when(invoiceRepository.findByOrderIdForUpdate("SUB000042abcd1234")).thenReturn(Optional.of(invoice));
        when(invoiceRepository.findByOrderId("SUB000042abcd1234")).thenReturn(Optional.of(invoice));
        return invoice;
    }

    @Test
    void vnPayResultCannotPayPayPalInvoice() {
        // 9.900 ₫ từ VNPAY trùng con số với $99.00 = 9900 cents → phải chặn theo provider.
        pendingInvoice("PAYPAL", 9900, "USD");
        callbackGateway(PaymentProvider.VNPAY,
                PaymentVerification.success("SUB000042abcd1234", "VNP1", 9900L, "00"));

        var result = service.handleCallback(PaymentProvider.VNPAY, Map.of());

        assertThat(result.status()).isEqualTo("INVALID");
        verify(subscriptionService, never()).applyPaidInvoice(any(), any());
        verify(subscriptionService, never()).markInvoiceTerminal(any(), any(), any(), any());
    }

    @Test
    void payPalResultCannotFailVnPayInvoice() {
        pendingInvoice("VNPAY", 2_574_000, "VND");
        callbackGateway(PaymentProvider.PAYPAL,
                PaymentVerification.failed("SUB000042abcd1234", "VOIDED", "voided"));

        assertThat(service.handleCallback(PaymentProvider.PAYPAL, Map.of()).status()).isEqualTo("INVALID");
        verify(subscriptionService, never()).markInvoiceTerminal(any(), any(), any(), any());
    }

    @Test
    void payPalSuccessWithMatchingUsdAmountUpgrades() {
        pendingInvoice("PAYPAL", 9900, "USD");
        callbackGateway(PaymentProvider.PAYPAL,
                PaymentVerification.success("SUB000042abcd1234", "CAP1", 9900L, "COMPLETED"));
        when(subscriptionService.applyPaidInvoice("SUB000042abcd1234", "CAP1"))
                .thenReturn(com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult
                        .upgraded("SUB000042abcd1234", "Professional"));

        assertThat(service.handleCallback(PaymentProvider.PAYPAL, Map.of()).status()).isEqualTo("UPGRADED");
    }

    @Test
    void payPalUnderpaymentIsAmountInvalid() {
        pendingInvoice("PAYPAL", 9900, "USD");
        callbackGateway(PaymentProvider.PAYPAL,
                PaymentVerification.success("SUB000042abcd1234", "CAP1", 990L, "COMPLETED"));

        var result = service.handleCallback(PaymentProvider.PAYPAL, Map.of());

        assertThat(result.status()).isEqualTo("AMOUNT_INVALID");
        verify(subscriptionService, never()).applyPaidInvoice(any(), any());
        // wrong amount must not permanently fail the invoice (stays PENDING)
        verify(subscriptionService, never()).markInvoiceTerminal(any(), any(), any(), any());
    }

    @Test
    void legacyInvoiceWithoutProviderStillAcceptsVnPayCallback() {
        // Invoice do instance cũ tạo trong lúc deploy (payment_provider NULL) — VNPAY phải
        // vẫn trả tiền được, không bị coi là sai cổng.
        pendingInvoice(null, 2_574_000, "VND");
        callbackGateway(PaymentProvider.VNPAY,
                PaymentVerification.success("SUB000042abcd1234", "VNP1", 2_574_000L, "00"));
        when(subscriptionService.applyPaidInvoice("SUB000042abcd1234", "VNP1"))
                .thenReturn(com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult
                        .upgraded("SUB000042abcd1234", "Professional"));

        assertThat(service.handleCallback(PaymentProvider.VNPAY, Map.of()).status()).isEqualTo("UPGRADED");
    }
}
