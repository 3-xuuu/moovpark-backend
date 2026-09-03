package com.moovpark.moovparkbackend.services.payment.impl;

import com.moovpark.moovparkbackend.dto.response.SubscriptionResponses.CallbackResult;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.SubscriptionService;
import com.moovpark.moovparkbackend.services.payment.PaymentAuditLogger;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.SettlementConverter;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Bao ve thu tu goi: findByOrderIdForUpdate (lock) PHAI chay TRUOC
 * applyPaidInvoice/markInvoiceTerminal — day la co che chan race 2 transaction
 * (IPN VNPAY x FE fallback callback, hoac IPN x reconcile job) cung xu ly 1
 * orderId. Xem PaymentServiceImpl.applyVerification javadoc.
 *
 * LUU Y PHAM VI: day la unit test bang Mockito, KHONG dung Postgres that. No
 * chi chung minh WIRING dung (dung method lock, dung thu tu goi) — bao dam
 * "2 transaction that khong the cung mutate 1 row" den tu ban than co che
 * PESSIMISTIC_WRITE (SELECT ... FOR UPDATE) cua Postgres, nam ngoai kha nang
 * mock unit test co the exercise (can Testcontainers/integration test that,
 * repo hien chua co ha tang do).
 */
class PaymentServiceImplLockingTest {

    private SubscriptionService subscriptionService;
    private PaymentGatewayResolver gatewayResolver;
    private InvoiceSubscriptionRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private PaymentAuditLogger auditLogger;
    private SettlementConverter settlementConverter;

    private PaymentServiceImpl service;

    @BeforeEach
    void setUp() {
        subscriptionService = mock(SubscriptionService.class);
        gatewayResolver = mock(PaymentGatewayResolver.class);
        invoiceRepository = mock(InvoiceSubscriptionRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        auditLogger = mock(PaymentAuditLogger.class);
        // Test nay chi exercise duong CALLBACK (khong di qua checkout) nen converter
        // khong bao gio duoc goi — mock rong la du, khong can stub.
        settlementConverter = mock(SettlementConverter.class);
        service = new PaymentServiceImpl(subscriptionService, gatewayResolver, invoiceRepository,
                partnerRepository, auditLogger, settlementConverter);
    }

    @Test
    void success_locksRowBeforeApplyingPaidInvoice() {
        String orderId = "SUB00002400c88e546";
        PaymentGateway gateway = mock(PaymentGateway.class);
        when(gatewayResolver.resolve(PaymentProvider.VNPAY)).thenReturn(gateway);
        when(gateway.verifyCallback(any())).thenReturn(
                PaymentVerification.success(orderId, "txn1", 100L, "00"));
        when(invoiceRepository.findByOrderIdForUpdate(orderId)).thenReturn(Optional.empty());
        when(invoiceRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(subscriptionService.applyPaidInvoice(anyString(), anyString()))
                .thenReturn(CallbackResult.upgraded(orderId, "Professional"));

        service.handleCallback(PaymentProvider.VNPAY, Map.of());

        InOrder order = inOrder(invoiceRepository, subscriptionService);
        order.verify(invoiceRepository).findByOrderIdForUpdate(orderId);
        order.verify(subscriptionService).applyPaidInvoice(eq(orderId), eq("txn1"));
    }

    @Test
    void cancelled_locksRowBeforeMarkingTerminal() {
        String orderId = "SUB00002400c88e546";
        PaymentGateway gateway = mock(PaymentGateway.class);
        when(gatewayResolver.resolve(PaymentProvider.VNPAY)).thenReturn(gateway);
        when(gateway.verifyCallback(any())).thenReturn(PaymentVerification.cancelled(orderId, "24"));
        when(invoiceRepository.findByOrderIdForUpdate(orderId)).thenReturn(Optional.empty());
        when(subscriptionService.markInvoiceTerminal(anyString(), anyString(), any(), any()))
                .thenReturn(CallbackResult.cancelled(orderId));

        service.handleCallback(PaymentProvider.VNPAY, Map.of());

        InOrder order = inOrder(invoiceRepository, subscriptionService);
        order.verify(invoiceRepository).findByOrderIdForUpdate(orderId);
        order.verify(subscriptionService).markInvoiceTerminal(eq(orderId), eq("CANCELLED"), any(), any());
    }

    @Test
    void invalid_neverLocks_orderIdIsNull() {
        // Stripe session con "open" (sau fix StripeGateway.resolveOutcome) la 1
        // nguon INVALID pho bien — orderId=null nen KHONG duoc goi lock (se
        // truyen null vao query WHERE orderId = :orderId, vo nghia + lang phi).
        PaymentGateway gateway = mock(PaymentGateway.class);
        when(gatewayResolver.resolve(PaymentProvider.STRIPE)).thenReturn(gateway);
        when(gateway.verifyCallback(any())).thenReturn(
                PaymentVerification.invalid("Stripe session not completed: status=open"));

        service.handleCallback(PaymentProvider.STRIPE, Map.of());

        verify(invoiceRepository, never()).findByOrderIdForUpdate(any());
        verifyNoInteractions(subscriptionService);
    }
}
