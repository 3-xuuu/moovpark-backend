package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.CreateGuestOrderRequest;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.models.BankAccount;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.GuestOrder;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.CustomDomainStatus;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.*;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.TenantPublicUrlResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGateway;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver.Resolved;
import com.moovpark.moovparkbackend.services.payment.VietQrService;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Online payment (PayOS) cho GuestOrder — mirror
 * RegistrationServiceImplPaymentIntentTest. Trọng tâm: guard PENDING-only +
 * VND-only, idempotency + amount-mismatch trong applyOnlinePayment, thứ tự
 * lock (intent trước, order sau).
 */
class GuestOrderServiceImplPaymentIntentTest {

    private GuestOrderRepository orderRepository;
    private InvoiceRepository invoiceRepository;
    private PartnerRepository partnerRepository;
    private CenterKeyConfigRepository configRepository;
    private MoovPassKeyRepository keyRepository;
    private QRCodeService qrCodeService;
    private EmailService emailService;
    private TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private TuitionPaymentGatewayResolver tuitionGatewayResolver;

    private GuestOrderServiceImpl service;
    /**
     * §9.1: bán vé đi qua luật "trang public còn mở" — tenant ngừng trả add-on Website thì
     * không bán được nữa. Test này lo QR/tiền nên stub luật là "đang mở".
     */
    private com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    /** Thật (không mock) — chính logic chọn domain riêng vs subdomain là thứ cần test. */
    private final TenantPublicUrlResolver urlResolver = new TenantPublicUrlResolver();

    @BeforeEach
    void setUp() {
        orderRepository = mock(GuestOrderRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        partnerRepository = mock(PartnerRepository.class);
        configRepository = mock(CenterKeyConfigRepository.class);
        keyRepository = mock(MoovPassKeyRepository.class);
        qrCodeService = mock(QRCodeService.class);
        emailService = mock(EmailService.class);
        tuitionPaymentIntentRepository = mock(TuitionPaymentIntentRepository.class);
        tuitionGatewayResolver = mock(TuitionPaymentGatewayResolver.class);
        publicWebsitePolicy = mock(com.moovpark.moovparkbackend.services.PublicWebsitePolicy.class);
        // applyOnlinePayment quy đổi số tiền qua gateway của CHÍNH đơn (intent.provider).
        // GOTCHA: phải dựng gateway TRƯỚC rồi mới thenReturn — vndGateway() có when()
        // bên trong, gọi lồng trong thenReturn là Mockito ném UnfinishedStubbingException.
        TuitionPaymentGateway defaultGateway = vndGateway();
        when(tuitionGatewayResolver.gatewayFor(any())).thenReturn(defaultGateway);

        service = new GuestOrderServiceImpl(
                orderRepository,
                invoiceRepository,
                partnerRepository,
                configRepository,
                keyRepository,
                qrCodeService,
                emailService,
                tuitionPaymentIntentRepository,
                tuitionGatewayResolver,
                new VietQrService(),
                urlResolver,
                mock(com.moovpark.moovparkbackend.services.RevenueLedgerService.class),
                publicWebsitePolicy,
                // Thật: luật loại vé theo cây (P4.6) là một phần của việc tạo đơn.
                new com.moovpark.moovparkbackend.services.PassTypePolicy(partnerRepository));

        when(invoiceRepository.findByGuestOrderId(anyInt())).thenReturn(Optional.empty());

        when(qrCodeService.generateQrCode(anyString())).thenReturn("qr-data");

        // @Value fields — Mockito không chạy Spring context nên phải set tay.
        ReflectionTestUtils.setField(urlResolver, "tenantScheme", "https");
        ReflectionTestUtils.setField(urlResolver, "tenantBaseDomain", "moovpark.test");
    }

    private GuestOrder pendingOrder(Integer id, String currency) {
        return GuestOrder.builder()
                .id(id).orderCode("MOOV-1-00001").partnerId(1)
                .guestName("Guest").guestPhone("0900000000").guestEmail("guest@example.com")
                .passType(1).quantity(1)
                .unitPrice(BigDecimal.valueOf(200_000)).totalAmount(BigDecimal.valueOf(200_000))
                .currencyCode(currency)
                .status(GuestOrderStatus.PENDING)
                .build();
    }

    // ── createPaymentIntent ─────────────────────────────────────────────

    @Test
    void createPaymentIntent_rejectsWhenOrderNotPending() {
        var order = pendingOrder(1, "VND");
        order.setStatus(GuestOrderStatus.CONFIRMED);
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.createPaymentIntent(1)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(tuitionGatewayResolver);
    }

    @Test
    void createPaymentIntent_rejectsCurrencyGatewayCannotCollect() {
        // ĐỔI 2026-09-07: guard chuyển từ so chuỗi "VND" cứng sang hỏi chính vendor
        // (center nối Stripe thì SGD hợp lệ). Vì vậy resolver GIỜ ĐƯỢC gọi trước guard —
        // không còn verifyNoInteractions, và thông báo nêu đích danh đồng tiền bị từ chối.
        var order = pendingOrder(1, "SGD");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));
        TuitionPaymentGateway gateway = vndGateway();
        when(tuitionGatewayResolver.resolveFor(1)).thenReturn(new Resolved(gateway, Map.of()));

        assertThatThrownBy(() -> service.createPaymentIntent(1))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("SGD");
        verify(tuitionPaymentIntentRepository, never()).save(any());
    }

    @Test
    void createPaymentIntent_savesIntentThenUsesItsIdAsOrderCode() {
        var order = pendingOrder(1, "VND");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));
        Partner partner = new Partner();
        partner.setId(1);
        partner.setSlug("hcm1");
        when(partnerRepository.findById(1)).thenReturn(Optional.of(partner));
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(555L);
                    return i;
                });

        TuitionPaymentGateway gateway = vndGateway();
        Map<String, String> creds = Map.of("clientId", "c");
        when(tuitionGatewayResolver.resolveFor(1)).thenReturn(new Resolved(gateway, creds, 1));
        when(gateway.createCheckout(any(), eq(creds)))
                .thenReturn(new TuitionCheckoutResult("https://payos/checkout/555", "qr-data", 555L, "link-1"));

        var result = service.createPaymentIntent(1);

        assertThat(result.intentId()).isEqualTo(555L);
        assertThat(result.checkoutUrl()).isEqualTo("https://payos/checkout/555");
        // L5: intent ghi merchant đã tạo link → hoá đơn + đối soát biết tiền nằm ở đâu.
        var intentCaptor = org.mockito.ArgumentCaptor.forClass(TuitionPaymentIntent.class);
        verify(tuitionPaymentIntentRepository, org.mockito.Mockito.atLeastOnce()).save(intentCaptor.capture());
        assertThat(intentCaptor.getValue().getGatewayPartnerId()).isEqualTo(1);

        var captor = org.mockito.ArgumentCaptor.forClass(
                com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest.class);
        verify(gateway).createCheckout(captor.capture(), eq(creds));
        assertThat(captor.getValue().orderCode()).isEqualTo(555L);
        // amount ĐỔI Long -> BigDecimal (2026-09-07): gateway tự quy đổi sang đơn vị
        // vendor, caller không nhân/chia nữa. currency phải đi kèm, nếu không Stripe
        // không biết 200000 là VND hay cent.
        assertThat(captor.getValue().amount()).isEqualByComparingTo("200000");
        assertThat(captor.getValue().currency()).isEqualTo("VND");
    }

    /**
     * Khách vãng lai xuất phát từ trang public CỦA TENANT, không có tài khoản
     * family-web — trả họ về family.moovpark.com (URL của luồng học phí) là mất
     * ngữ cảnh venue vừa mua vé.
     */
    @Test
    void createPaymentIntent_returnsGuestToTenantPassPage_notTuitionFamilyWebUrl() {
        var order = pendingOrder(1, "VND");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(555L);
                    return i;
                });

        Partner partner = new Partner();
        partner.setId(1);
        partner.setSlug("hcm1");
        when(partnerRepository.findById(1)).thenReturn(Optional.of(partner));

        TuitionPaymentGateway gateway = vndGateway();
        when(tuitionGatewayResolver.resolveFor(1)).thenReturn(new Resolved(gateway, Map.of()));
        when(gateway.createCheckout(any(), any()))
                .thenReturn(new TuitionCheckoutResult("https://payos/x", "qr", 555L, "link-1"));

        service.createPaymentIntent(1);

        var captor = org.mockito.ArgumentCaptor.forClass(
                com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest.class);
        verify(gateway).createCheckout(captor.capture(), any());

        // ?from=payment để trang vé biết chờ webhook thay vì ném 404 vào mặt
        // người vừa trả tiền (redirect và webhook chạy song song).
        assertThat(captor.getValue().returnUrl())
                .isEqualTo("https://hcm1.moovpark.test/passes/MOOV-1-00001?from=payment");
        assertThat(captor.getValue().cancelUrl())
                .isEqualTo("https://hcm1.moovpark.test/tickets");
    }

    /**
     * Tenant đã gắn domain riêng ACTIVE → khách phải về CHÍNH domain đó, không
     * phải subdomain moovpark. Trả về subdomain là lộ hạ tầng platform cho khách
     * của 1 thương hiệu đang chạy domain riêng.
     */
    @Test
    void createPaymentIntent_usesCustomDomain_whenActive() {
        Partner partner = new Partner();
        partner.setId(1);
        partner.setSlug("hcm1");
        partner.setCustomDomain("kidsacademy.com");
        partner.setCustomDomainStatus(CustomDomainStatus.ACTIVE);

        var checkoutReq = captureCheckoutRequestFor(partner);

        assertThat(checkoutReq.returnUrl())
                .isEqualTo("https://kidsacademy.com/passes/MOOV-1-00001?from=payment");
        assertThat(checkoutReq.cancelUrl()).isEqualTo("https://kidsacademy.com/tickets");
    }

    /**
     * Domain chưa ACTIVE = DNS chưa trỏ / Vercel chưa cấp SSL → trang chết. Trả
     * khách vừa trả tiền về đó là mất luôn cái vé họ vừa mua.
     */
    @Test
    void createPaymentIntent_fallsBackToSubdomain_whenCustomDomainNotYetActive() {
        Partner partner = new Partner();
        partner.setId(1);
        partner.setSlug("hcm1");
        partner.setCustomDomain("kidsacademy.com");
        partner.setCustomDomainStatus(CustomDomainStatus.VERIFYING_DNS);

        var checkoutReq = captureCheckoutRequestFor(partner);

        assertThat(checkoutReq.returnUrl())
                .isEqualTo("https://hcm1.moovpark.test/passes/MOOV-1-00001?from=payment");
    }

    private com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest
            captureCheckoutRequestFor(Partner partner) {
        var order = pendingOrder(1, "VND");
        when(orderRepository.findById(1)).thenReturn(Optional.of(order));
        when(tuitionPaymentIntentRepository.save(any(TuitionPaymentIntent.class)))
                .thenAnswer(inv -> {
                    TuitionPaymentIntent i = inv.getArgument(0);
                    if (i.getId() == null) i.setId(555L);
                    return i;
                });
        when(partnerRepository.findById(1)).thenReturn(Optional.of(partner));

        TuitionPaymentGateway gateway = vndGateway();
        when(tuitionGatewayResolver.resolveFor(1)).thenReturn(new Resolved(gateway, Map.of()));
        when(gateway.createCheckout(any(), any()))
                .thenReturn(new TuitionCheckoutResult("https://payos/x", "qr", 555L, "link-1"));

        service.createPaymentIntent(1);

        var captor = org.mockito.ArgumentCaptor.forClass(
                com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest.class);
        verify(gateway).createCheckout(captor.capture(), any());
        return captor.getValue();
    }

    // ── QR động (VietQR) khi tạo đơn ────────────────────────────────────

    private void stubVenue(BankAccount bank, String currency) {
        Partner partner = new Partner();
        partner.setId(1);
        partner.setSlug("hcm1");
        // Vé vào cổng (passType 1) chỉ bán ở tổ hợp (P4.6, PassTypePolicy).
        partner.setType(com.moovpark.moovparkbackend.models.enums.PartnerType.COMPLEX);
        partner.setBankAccounts(bank == null ? List.of() : List.of(bank));
        when(publicWebsitePolicy.requireOpenPublicSite("hcm1")).thenReturn(partner);

        CenterKeyConfig cfg = new CenterKeyConfig();
        cfg.setPassType(1);
        cfg.setPrice(BigDecimal.valueOf(200_000));
        cfg.setCurrencyCode(currency);
        when(configRepository.findByPartnerIdAndEffectiveToIsNull(1)).thenReturn(List.of(cfg));
        when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private CreateGuestOrderRequest orderReq() {
        return new CreateGuestOrderRequest("Guest", "0900000000", "guest@example.com",
                1, 1, LocalDate.now(), null, "Ticket Page");
    }

    @Test
    void createOrder_withBankBin_generatesDynamicQrLockingAmountAndOrderCode() {
        stubVenue(new BankAccount("0011001234567", "Vietcombank", "MOOVPARK",
                "https://cdn/uploaded-static-qr.png", true, "970436"), "VND");

        var res = service.createOrder("hcm1", orderReq());

        // QR động PHẢI khoá sẵn số tiền + orderCode — đó là toàn bộ lý do sinh nó
        // thay vì dùng ảnh tĩnh admin upload.
        assertThat(res.bankQrUrl())
                .startsWith("https://img.vietqr.io/image/970436-0011001234567-compact2.png")
                .contains("amount=200000")
                .contains("addInfo=" + res.orderCode());
    }

    @Test
    void createOrder_withoutBankBin_fallsBackToUploadedStaticQr() {
        stubVenue(new BankAccount("0011001234567", "Vietcombank", "MOOVPARK",
                "https://cdn/uploaded-static-qr.png", true, null), "VND");

        var res = service.createOrder("hcm1", orderReq());

        // KHÔNG đoán ngân hàng từ bankName free-text — đoán sai = QR trỏ sai nơi nhận tiền.
        assertThat(res.bankQrUrl()).isEqualTo("https://cdn/uploaded-static-qr.png");
    }

    @Test
    void createOrder_nonVndCurrency_keepsStaticQr_neverGeneratesVietQr() {
        stubVenue(new BankAccount("0011001234567", "DBS", "MOOVPARK",
                "https://cdn/uploaded-static-qr.png", true, "970436"), "SGD");

        var res = service.createOrder("hcm1", orderReq());

        // VietQR là chuẩn NAPAS trong nước — sinh cho đơn SGD là mã không trả được.
        assertThat(res.bankQrUrl()).isEqualTo("https://cdn/uploaded-static-qr.png");
    }

    // ── applyOnlinePayment ──────────────────────────────────────────────

    @Test
    void applyOnlinePayment_alreadyPaid_isIdempotent_returnsTrue_noDoubleApply() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PAID)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "txn1", "PAYOS");

        assertThat(applied).isTrue();
        verifyNoInteractions(orderRepository);
    }

    @Test
    void applyOnlinePayment_amountMismatch_returnsFalse() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        boolean applied = service.applyOnlinePayment(555L, 199_999L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(orderRepository);
    }

    @Test
    void applyOnlinePayment_orderAlreadyConfirmed_returnsFalse_skipsDoubleIssue() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        var order = pendingOrder(1, "VND");
        order.setStatus(GuestOrderStatus.CONFIRMED); // admin đã confirm tay trước
        when(orderRepository.findByIdForUpdate(1)).thenReturn(Optional.of(order));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "txn1", "PAYOS");

        assertThat(applied).isFalse();
        verifyNoInteractions(keyRepository);
    }

    @Test
    void applyOnlinePayment_success_locksIntentBeforeOrder_thenConfirmsAndIssuesKeys() {
        var intent = TuitionPaymentIntent.builder()
                .id(555L).sourceType(TuitionPaymentSourceType.GUEST_ORDER).sourceRefId(1).partnerId(1)
                .amount(BigDecimal.valueOf(200_000))
                .status(TuitionPaymentIntentStatus.PENDING)
                .build();
        when(tuitionPaymentIntentRepository.findByIdForUpdate(555L)).thenReturn(Optional.of(intent));

        var order = pendingOrder(1, "VND");
        when(orderRepository.findByIdForUpdate(1)).thenReturn(Optional.of(order));
        when(keyRepository.existsByKeyCode(anyString())).thenReturn(false);
        when(keyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        boolean applied = service.applyOnlinePayment(555L, 200_000L, "FT001", "PAYOS");

        assertThat(applied).isTrue();
        assertThat(order.getStatus()).isEqualTo(GuestOrderStatus.CONFIRMED);
        assertThat(intent.getStatus()).isEqualTo(TuitionPaymentIntentStatus.PAID);
        assertThat(intent.getPaidTransactionId()).isEqualTo("FT001");

        InOrder inOrder = inOrder(tuitionPaymentIntentRepository, orderRepository);
        inOrder.verify(tuitionPaymentIntentRepository).findByIdForUpdate(555L);
        inOrder.verify(orderRepository).findByIdForUpdate(1);

        verify(keyRepository, times(1)).save(any());
        verify(emailService).sendEmail(eq("guest@example.com"), anyString(), anyString());
        verify(tuitionPaymentIntentRepository).save(intent);
        verify(invoiceRepository).save(argThat(invoice ->
                invoice.getGuestOrderId().equals(1)
                        && invoice.getAmount().compareTo(BigDecimal.valueOf(200_000)) == 0
                        && "VND".equals(invoice.getCurrencyCode())
                        && "PAYOS".equals(invoice.getPaymentProvider())
                        && "FT001".equals(invoice.getPaymentReference())));
    }

    /**
     * Mock gateway GIỮ NGUYÊN luật mặc định của interface: chỉ thu VND, quy đổi nguyên
     * đồng. Cố ý {@code thenCallRealMethod} thay vì stub cứng true/giá trị — hai hàm đó
     * chính là luật tiền đang test, stub cứng thì test chỉ còn kiểm tra chính cái stub.
     */
    private static TuitionPaymentGateway vndGateway() {
        TuitionPaymentGateway g = mock(TuitionPaymentGateway.class);
        when(g.supportsCurrency(any())).thenCallRealMethod();
        when(g.toVendorAmount(any(), any())).thenCallRealMethod();
        return g;
    }

}
