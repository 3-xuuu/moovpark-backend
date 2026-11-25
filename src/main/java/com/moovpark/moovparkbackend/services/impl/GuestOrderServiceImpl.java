package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.*;
import com.moovpark.moovparkbackend.dto.response.GuestOrderResponses.*;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.VietQrService;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import com.moovpark.moovparkbackend.services.GuestOrderService;
import com.moovpark.moovparkbackend.services.QRCodeService;
import com.moovpark.moovparkbackend.services.TenantPublicUrlResolver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * GuestOrderServiceImpl — Xử lý đặt vé khách vãng lai.
 *
 * WHY tách service riêng thay vì nhét vào RegistrationService?
 * → Guest order = public workflow (no auth).
 *   Registration = admin/internal workflow (has auth + studentId).
 *   Mixing → violates SRP, gây confusion khi scale.
 *
 * WHY implements TuitionPaymentApplier?
 * → Online payment (PayOS) dùng chung 1 webhook cho mọi nguồn, xem
 *   TuitionPaymentApplyDispatcher javadoc. sourceType()=GUEST_ORDER đăng ký
 *   applyOnlinePayment vào dispatcher tự động qua Spring component scan.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GuestOrderServiceImpl implements GuestOrderService, TuitionPaymentApplier {

    private static final int MAX_KEY_RETRIES = 10;

    private final GuestOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final PartnerRepository partnerRepository;
    private final CenterKeyConfigRepository configRepository;
    private final MoovPassKeyRepository keyRepository;
    private final QRCodeService qrCodeService;
    private final EmailService emailService;
    private final TuitionPaymentIntentRepository tuitionPaymentIntentRepository;
    private final TuitionPaymentGatewayResolver tuitionGatewayResolver;
    private final VietQrService vietQrService;
    private final TenantPublicUrlResolver tenantPublicUrlResolver;
    private final RevenueLedgerService revenueLedgerService;
    // Luật "trang public còn mở" — dùng chung với trang tenant và claim JWT hasWebsite,
    // không tự suy lại (bài học L13).
    private final com.moovpark.moovparkbackend.services.PublicWebsitePolicy publicWebsitePolicy;
    private final com.moovpark.moovparkbackend.services.PassTypePolicy passTypePolicy;

    // ==========================================
    // PUBLIC: Ticket info + create order
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public PublicTicketInfo getPublicTicketInfo(String slug) {
        Partner partner = findPartnerBySlug(slug);

        // Lấy active ticket configs (giá vé)
        List<CenterKeyConfig> configs = configRepository.findByPartnerIdAndEffectiveToIsNull(partner.getId());

        List<TicketOption> tickets = configs.stream()
                // §11.8 + chốt 2026-10-01: website trung tâm không bán vé nào.
                .filter(c -> passTypePolicy.sellsOnWebsite(partner, c.getPassType()))
                .map(c -> TicketOption.builder()
                        .passType(c.getPassType())
                        .passTypeName(c.getPassTypeName())
                        .price(c.getPrice())
                        .currencyCode(c.getCurrencyCode())
                        .marketingName(c.getMarketingName())
                        .marketingFeatures(c.getMarketingFeatures())
                        .build())
                .toList();

        // Lấy bank accounts (active only)
        List<BankDisplay> banks = partner.getBankAccounts().stream()
                .filter(BankAccount::active)
                .map(b -> BankDisplay.builder()
                        .bankName(b.bankName())
                        .accountHolder(b.accountHolder())
                        .bankAccountNumber(b.bankAccountNumber())
                        .qrCodeUrl(b.qrCodeUrl())
                        .build())
                .toList();

        return PublicTicketInfo.builder()
                .tickets(tickets)
                .banks(banks)
                .build();
    }

    @Override
    @Transactional
    public GuestOrderCreatedResponse createOrder(String slug, CreateGuestOrderRequest request) {
        Partner partner = findPartnerBySlug(slug);

        // 1. Validate pass type exists + get price
        passTypePolicy.assertSellsOnWebsite(partner, request.passType());
        CenterKeyConfig config = configRepository
                .findByPartnerIdAndEffectiveToIsNull(partner.getId())
                .stream()
                .filter(c -> c.getPassType() == request.passType())
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        "Pass type " + request.passType() + " is not available for this venue."));

        // 2. Calculate total
        BigDecimal unitPrice = config.getPrice();
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(request.quantity()));

        // 3. Snapshot first active bank account
        BankAccount activeBank = partner.getBankAccounts().stream()
                .filter(BankAccount::active)
                .findFirst()
                .orElse(null);

        // 4. Generate order code: MOOV-{partnerId}-{timestamp5}
        String orderCode = generateOrderCode(partner.getId());

        // 4b. QR ĐỘNG (VietQR) — khoá sẵn SỐ TIỀN + NỘI DUNG chuyển khoản vào mã.
        //     Đây là chỗ DUY NHẤT trong luồng khách vãng lai biết đủ 2 thứ đó, nên
        //     cũng là chỗ QR có giá trị thật: khách quét là xong, không tự gõ sai
        //     số tiền hay quên ghi orderCode (2 lỗi khiến admin phải đối soát tay).
        //     Chỉ dùng được khi STK đã khai bankBin; chưa có → giữ nguyên ảnh QR
        //     tĩnh admin tự upload (không đoán ngân hàng từ bankName free-text,
        //     xem VietQrService javadoc — đoán sai = QR trỏ sai nơi nhận tiền).
        String bankQrUrl = resolveBankQrUrl(activeBank, totalAmount, orderCode, config.getCurrencyCode());

        // 5. Build entity
        GuestOrder order = GuestOrder.builder()
                .orderCode(orderCode)
                .partnerId(partner.getId())
                .guestName(request.guestName())
                .guestPhone(request.guestPhone())
                .guestEmail(request.guestEmail())
                .passType(request.passType())
                .quantity(request.quantity())
                .visitDate(request.visitDate())
                .unitPrice(unitPrice)
                .totalAmount(totalAmount)
                .currencyCode(config.getCurrencyCode())
                .bankName(activeBank != null ? activeBank.bankName() : null)
                .bankAccountNumber(activeBank != null ? activeBank.bankAccountNumber() : null)
                .accountHolder(activeBank != null ? activeBank.accountHolder() : null)
                .bankQrUrl(bankQrUrl)
                .status(GuestOrderStatus.PENDING)
                .note(request.note())
                .source(request.source())
                .build();

        orderRepository.save(order);

        // 6. Return response with bank info for client to display QR
        return GuestOrderCreatedResponse.builder()
                .orderId(order.getId())
                .orderCode(orderCode)
                .passTypeName(config.getPassTypeName())
                .quantity(request.quantity())
                .visitDate(request.visitDate())
                .totalAmount(totalAmount)
                .currencyCode(config.getCurrencyCode())
                .bankName(order.getBankName())
                .bankAccountNumber(order.getBankAccountNumber())
                .accountHolder(order.getAccountHolder())
                .bankQrUrl(order.getBankQrUrl())
                .transferContent(orderCode)
                .build();
    }

    // ==========================================
    // ADMIN: Manage orders
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public Page<GuestOrderSummary> getOrders(int partnerId, String status, int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<GuestOrder> pageResult;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            GuestOrderStatus guestStatus = parseStatus(status);
            pageResult = orderRepository.findAllByPartnerIdAndStatus(partnerId, guestStatus, pageable);
        } else {
            pageResult = orderRepository.findAllByPartnerId(partnerId, pageable);
        }

        return pageResult.map(this::toSummary);
    }

    /**
     * Admin xác nhận đã nhận chuyển khoản thủ công (không có payment gateway).
     *
     * <p><b>State machine (manual bank transfer flow):</b></p>
     * <pre>
     *   PENDING ──[admin click Confirm]──▶ CONFIRMED  (generate keys + send email)
     *   PAID    ──[admin click Confirm]──▶ CONFIRMED  (legacy path, nếu sau này có gateway)
     *   CONFIRMED ──▶ throw (idempotent guard, dùng resend-email thay vì confirm lại)
     * </pre>
     *
     * <p><b>WHY skip PAID step?</b> — Hiện chưa tích payment gateway, không có sự kiện
     * "đã thanh toán" tự động. Admin verify chuyển khoản qua app banking → click confirm
     * = vừa "đã nhận tiền" vừa "duyệt phát pass". Một step thay vì hai.</p>
     *
     * <p><b>WHY @Transactional bao quanh save + generateKeys?</b> — Atomic: nếu generate
     * key fail (DB conflict), order rollback về PENDING, admin có thể retry. Email gửi
     * qua {@code @Async} trong EmailService → không tham gia transaction này, fail âm thầm
     * sẽ được log + admin có thể click "Resend Email" thủ công.</p>
     */
    @Override
    @Transactional
    public void confirmOrder(int orderId, int partnerId, ConfirmGuestOrderRequest request, Integer staffUserId) {
        GuestOrder order = findOrderForPartner(orderId, partnerId);

        // Đợt A: staff chỉ ghi nhận đường TAY (chuyển khoản vào STK freeze trên order /
        // tiền mặt tại quầy). Cổng online đi qua webhook → applyOnlinePayment.
        InvoicePaymentMethod method = request.effectiveMethod();
        if (!method.isManual()) {
            throw new BusinessException("Payment method " + method + " can only be recorded through the payment gateway.");
        }

        if (request.note() != null) {
            order.setNote(request.note());
        }
        if (Boolean.TRUE.equals(request.invoiceRequested())) {
            order.setInvoiceRequested(true);
            order.setCompanyName(request.companyName());
            order.setTaxCode(request.taxCode());
            order.setInvoiceAddress(request.invoiceAddress());
            order.setInvoiceEmail(request.invoiceEmail());
        }

        applyConfirmedOrder(order, GuestPaymentEvidence.manual(order, method, request, staffUserId));
    }

    /**
     * Chứng cứ thanh toán guest order — mirror {@code RegistrationServiceImpl.PaymentEvidence}.
     * STK nhận cho BANK_TRANSFER = snapshot đã freeze trên order lúc khách đặt (khách quét
     * đúng QR đó), KHÔNG chọn lại — CASH thì null.
     */
    private record GuestPaymentEvidence(String paymentProvider, String paymentReference,
                                        InvoicePaymentMethod method, BankAccount bankSnapshot,
                                        PaymentSenderInfo sender, Integer confirmedBy,
                                        Integer custodianNodeId) {
        static GuestPaymentEvidence manual(GuestOrder order, InvoicePaymentMethod method,
                                           ConfirmGuestOrderRequest req, Integer staffUserId) {
            BankAccount bank = method == InvoicePaymentMethod.BANK_TRANSFER && order.getBankAccountNumber() != null
                    ? new BankAccount(order.getBankAccountNumber(), order.getBankName(), order.getAccountHolder(),
                            order.getBankQrUrl(), true, null)
                    : null;
            // L5: STK trên đơn là STK của root (đơn thuộc root) và tiền mặt thu ở quầy root
            // → người giữ = chính node sở hữu đơn.
            return new GuestPaymentEvidence(null, null, method, bank,
                    PaymentSenderInfo.of(req.senderName(), req.senderBank(), req.senderAccountLast4(),
                            req.transferredAt(), req.transferRef()),
                    staffUserId, order.getPartnerId());
        }

        /** Người giữ tiền = merchant đã tạo link ({@code intent.gatewayPartnerId}, L5). */
        static GuestPaymentEvidence online(String provider, String transactionId, Integer custodianNodeId) {
            return new GuestPaymentEvidence(provider, transactionId,
                    InvoicePaymentMethod.fromProvider(provider), null, null, null, custodianNodeId);
        }
    }

    /**
     * Lõi dùng chung cho CẢ 2 luồng xác nhận (admin xác nhận tay + webhook
     * PayOS tự động qua {@link #applyOnlinePayment}): transition
     * PENDING/PAID→CONFIRMED, generate MoovPass keys, gửi email — mirror
     * RegistrationServiceImpl.applyConfirmedPayment.
     */
    private void applyConfirmedOrder(GuestOrder order, GuestPaymentEvidence evidence) {
        switch (order.getStatus()) {
            case PENDING, PAID -> order.setStatus(GuestOrderStatus.CONFIRMED);
            case CONFIRMED -> throw new BusinessException(
                    "Order " + order.getOrderCode() + " is already confirmed. " +
                    "Use the Resend Email action if the guest didn't receive their pass.");
            default -> throw new BusinessException(
                    "Cannot confirm order with status: " + order.getStatus());
        }
        orderRepository.save(order);

        createConfirmedInvoice(order, evidence);

        // Generate keys (in-transaction → atomic với status change)
        List<MoovPassKey> generatedKeys = generateMoovPassForOrder(order);

        // Email = side-effect, KHÔNG block transaction. Nếu fail → log warning,
        // admin có thể resend qua endpoint /resend-email.
        if (order.getGuestEmail() != null && !order.getGuestEmail().isBlank()) {
            sendPassEmail(order, generatedKeys);
        } else {
            log.info("Order {} has no guest email — skip email step", order.getOrderCode());
        }

        log.info("Confirmed guest order {} — generated {} MoovPass keys",
                order.getOrderCode(), generatedKeys.size());
    }

    /**
     * Public: tạo link thanh toán online (PayOS) cho order PENDING — id vừa
     * tạo dùng thẳng làm orderCode gửi cổng, mirror
     * RegistrationServiceImpl.createPaymentIntent.
     */
    @Override
    @Transactional
    public PaymentIntentResponse createPaymentIntent(int orderId) {
        GuestOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (order.getStatus() != GuestOrderStatus.PENDING) {
            throw new BusinessException("Payment links can only be created for pending (PENDING) orders.");
        }
        // WHY resolve gateway TRƯỚC khi dựng intent?
        // -> Cột provider của intent phải ghi ĐÚNG vendor sẽ thu tiền. Trước đây nó
        //    hardcode PAYOS vì chỉ có một vendor; từ khi center chọn được VNPAY, ghi
        //    cứng sẽ khiến audit trail và màn đối soát nói sai nguồn tiền.
        var resolved = tuitionGatewayResolver.resolveFor(order.getPartnerId());

        // GuestOrder vốn đa currency (mặc định SGD). Hỏi chính vendor đang kết nối thay
        // vì so chuỗi "VND" cứng: center nối Stripe thì bán vé bằng ngoại tệ được, còn
        // center dùng PayOS/VNPAY vẫn bị chặn đúng như trước.
        if (!resolved.gateway().supportsCurrency(order.getCurrencyCode())) {
            throw new BusinessException("The center's payment gateway cannot collect "
                    + order.getCurrencyCode() + ".");
        }

        TuitionPaymentIntent intent = TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.GUEST_ORDER)
                .sourceRefId(orderId)
                .partnerId(order.getPartnerId())
                .provider(resolved.gateway().provider())
                .gatewayPartnerId(resolved.ownerPartnerId()) // L5: merchant nhận tiền
                .amount(order.getTotalAmount())
                .currencyCode(order.getCurrencyCode())
                .build();
        intent = tuitionPaymentIntentRepository.save(intent); // flush id để dùng làm orderCode

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(order.getTotalAmount())
                        .currency(order.getCurrencyCode())
                        .description("Ve MoovPark")
                        .returnUrl(buildPassViewUrl(order))
                        .cancelUrl(buildTicketsUrl(order))
                        .build(),
                resolved.credentials());

        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        tuitionPaymentIntentRepository.save(intent);

        log.info("Guest order payment intent created: id={}, order={}, amount={}",
                intent.getId(), orderId, order.getTotalAmount());

        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.GUEST_ORDER;
    }

    /**
     * Áp 1 giao dịch cổng ĐÃ VERIFY chữ ký vào đúng order — mirror
     * RegistrationServiceImpl.applyOnlinePayment (idempotent, amount mismatch
     * → không áp dụng, khoá order TRƯỚC khi confirm chống race với admin xác
     * nhận tay cùng lúc).
     */
    @Override
    @Transactional
    public boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider) {
        var intentOpt = tuitionPaymentIntentRepository.findByIdForUpdate(intentId);
        if (intentOpt.isEmpty()) {
            log.warn("applyOnlinePayment: intent not found id={}", intentId);
            return false;
        }
        var intent = intentOpt.get();

        if (intent.getStatus() == TuitionPaymentIntentStatus.PAID) {
            log.info("applyOnlinePayment: intent {} đã PAID — idempotent no-op (webhook retry)", intentId);
            return true;
        }
        if (intent.getStatus() == TuitionPaymentIntentStatus.CANCELLED) {
            log.warn("applyOnlinePayment: intent {} đã CANCELLED — bỏ qua", intentId);
            return false;
        }
        // So khớp bằng ĐÚNG quy tắc quy đổi của vendor đã tạo đơn (gatewayFor đọc
        // intent.provider, không resolve lại theo center — xem javadoc gatewayFor).
        // longValueExact() cũ ném ArithmeticException với mọi số tiền có phần lẻ.
        long expectedVendorAmount = tuitionGatewayResolver.gatewayFor(intent.getProvider())
                .toVendorAmount(intent.getAmount(), intent.getCurrencyCode());
        if (expectedVendorAmount != paidAmount) {
            log.warn("applyOnlinePayment: amount mismatch intent={}, expected={} ({} {}), got={}",
                    intentId, expectedVendorAmount, intent.getAmount(), intent.getCurrencyCode(), paidAmount);
            return false;
        }

        var order = orderRepository.findByIdForUpdate(intent.getSourceRefId()).orElse(null);
        if (order == null) {
            log.warn("applyOnlinePayment: guest order {} không tồn tại (intent={})",
                    intent.getSourceRefId(), intentId);
            return false;
        }
        if (order.getStatus() != GuestOrderStatus.PENDING) {
            // Đã CONFIRMED qua luồng khác (admin xác nhận tay trước) hoặc đã
            // CANCELLED — không áp lại, tránh cấp MoovPass 2 lần.
            log.info("applyOnlinePayment: guest order {} status={} != PENDING — bỏ qua",
                    order.getId(), order.getStatus());
            return false;
        }

        applyConfirmedOrder(order, GuestPaymentEvidence.online(provider, transactionId, intent.getGatewayPartnerId()));

        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        tuitionPaymentIntentRepository.save(intent);

        log.info("applyOnlinePayment applied: intent={}, guestOrder={}", intentId, order.getId());
        return true;
    }

    private void createConfirmedInvoice(GuestOrder order, GuestPaymentEvidence evidence) {
        if (invoiceRepository.findByGuestOrderId(order.getId()).isPresent()) {
            return;
        }
        LocalDateTime confirmedAt = LocalDateTime.now();
        Invoice invoice = Invoice.builder()
                .guestOrderId(order.getId())
                .partnerId(order.getPartnerId())
                .custodianNodeId(evidence.custodianNodeId())
                .createdAt(confirmedAt)
                .amount(order.getTotalAmount())
                .currencyCode(CurrencyResolver.snapshotCode(order.getCurrencyCode()))
                .note("Guest order " + order.getOrderCode())
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(confirmedAt)
                .paymentProvider(evidence.paymentProvider())
                .paymentReference(evidence.paymentReference())
                .paymentMethod(evidence.method())
                .bankInfoSnapshot(evidence.bankSnapshot())
                .sender(evidence.sender())
                .confirmedBy(evidence.confirmedBy())
                .invoiceRequested(Boolean.TRUE.equals(order.getInvoiceRequested()))
                .companyName(order.getCompanyName())
                .taxCode(order.getTaxCode())
                .invoiceAddress(order.getInvoiceAddress())
                .invoiceEmail(order.getInvoiceEmail())
                .build();
        invoiceRepository.save(invoice);
        // L3: cùng transaction với invoice — trang Doanh thu đọc ledger phải thấy vé website.
        revenueLedgerService.recordGuestOrderRevenue(invoice);
    }

    /**
     * Resend email cho đơn đã CONFIRMED.
     *
     * <p><b>WHY không tạo key mới?</b> — Key đã được lưu DB từ lần confirm đầu, đã có
     * QR code và có thể đã được khách screenshot. Tạo key mới = invalidate key cũ
     * (gây nhầm lẫn nếu khách show key cũ tại quầy). Resend = re-render HTML + re-send.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public void resendPassEmail(int orderId, int partnerId) {
        GuestOrder order = findOrderForPartner(orderId, partnerId);

        if (order.getStatus() != GuestOrderStatus.CONFIRMED) {
            throw new BusinessException(
                    "Can only resend email for CONFIRMED orders. Current status: " + order.getStatus());
        }
        if (order.getGuestEmail() == null || order.getGuestEmail().isBlank()) {
            throw new BusinessException("Order " + order.getOrderCode() + " has no guest email.");
        }

        List<MoovPassKey> keys = keyRepository.findAllByGuestOrderIdOrderByIdAsc(order.getId());
        if (keys.isEmpty()) {
            // Edge case: order CONFIRMED nhưng không có key (legacy data trước khi thêm guestOrderId).
            throw new BusinessException(
                    "No MoovPass keys found for order " + order.getOrderCode() +
                    ". Please contact support to regenerate.");
        }

        sendPassEmail(order, keys);
        log.info("Resent MoovPass email for order {} to {}", order.getOrderCode(), order.getGuestEmail());
    }

    @Override
    @Transactional
    public void updateOrderStatus(int orderId, int partnerId, UpdateGuestOrderStatusRequest request) {
        GuestOrder order = findOrderForPartner(orderId, partnerId);
        GuestOrderStatus newStatus = parseStatus(request.status());

        // Endpoint này chỉ để đóng đơn CHƯA thu tiền. Xác nhận phải qua confirmOrder
        // (tạo invoice + ledger + vé); đơn đã CONFIRMED có invoice và vé đang dùng được,
        // đổi trạng thái ở đây sẽ làm sổ sách lệch với tiền thật (L3).
        boolean closingUnpaid = (order.getStatus() == GuestOrderStatus.PENDING
                || order.getStatus() == GuestOrderStatus.PAID)
                && (newStatus == GuestOrderStatus.CANCELLED || newStatus == GuestOrderStatus.EXPIRED);
        if (!closingUnpaid) {
            throw new BusinessException("Cannot change order " + order.getOrderCode()
                    + " from " + order.getStatus() + " to " + newStatus + ".");
        }

        order.setStatus(newStatus);
        orderRepository.save(order);
    }

    // ==========================================
    // HELPERS
    // ==========================================

    /**
     * Bán vé là tính năng của website (§1.3, Q6): add-on hết hạn thì ngừng bán, không chỉ
     * ẩn trang. Trước đây hàm này chỉ tra slug nên gọi thẳng API vẫn đặt được vé cho tenant
     * đã ngừng trả tiền.
     */
    private Partner findPartnerBySlug(String slug) {
        return publicWebsitePolicy.requireOpenPublicSite(slug);
    }

    private GuestOrder findOrderForPartner(int orderId, int partnerId) {
        GuestOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!order.getPartnerId().equals(partnerId)) {
            // 404, not 403/400: do not confirm to another tenant that this order id exists.
            throw new ResourceNotFoundException("Order not found: " + orderId);
        }
        return order;
    }

    /** Parses a status; an unknown value is a clean 400 that does not leak the Java enum class name. */
    static GuestOrderStatus parseStatus(String raw) {
        try {
            return GuestOrderStatus.valueOf(raw == null ? "" : raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Invalid status. Allowed values: "
                    + java.util.Arrays.toString(GuestOrderStatus.values()));
        }
    }

    private GuestOrderSummary toSummary(GuestOrder o) {
        return GuestOrderSummary.builder()
                .id(o.getId())
                .orderCode(o.getOrderCode())
                .guestName(o.getGuestName())
                .guestPhone(o.getGuestPhone())
                .guestEmail(o.getGuestEmail())
                .passTypeName(o.getPassTypeName())
                .passType(o.getPassType())
                .quantity(o.getQuantity())
                .visitDate(o.getVisitDate())
                .unitPrice(o.getUnitPrice())
                .totalAmount(o.getTotalAmount())
                .currencyCode(o.getCurrencyCode())
                .bankName(o.getBankName())
                .status(o.getStatus().name())
                .note(o.getNote())
                .source(o.getSource())
                .createdAt(o.getCreatedAt() != null ? o.getCreatedAt().toString() : null)
                .build();
    }

    private String generateOrderCode(int partnerId) {
        // MOOV-{partnerId}-{last5digits of timestamp}
        long ts = System.currentTimeMillis() % 100000;
        return String.format("MOOV-%d-%05d", partnerId, ts);
    }

    /**
     * Nơi PayOS trả khách về SAU KHI trả xong — trang xem vé của CHÍNH tenant đó.
     *
     * <p>WHY KHÔNG dùng {@code app.payos-tuition.*} (family.moovpark.com) như luồng
     * học phí? — Khách vãng lai xuất phát từ trang public của tenant
     * ({slug}.moovpark.com/tickets), KHÔNG có tài khoản family-web và không liên
     * quan gì app phụ huynh. Quăng họ sang domain đó là mất luôn ngữ cảnh venue
     * vừa mua vé. Đây cũng chính là URL đang gửi trong email xác nhận
     * (sendPassEmail) — khách về đúng chỗ thấy QR vé.</p>
     *
     * <p>{@code ?from=payment} để trang vé phân biệt "vừa trả tiền xong, webhook
     * có thể chưa kịp confirm" với "link hỏng/đơn không tồn tại" — xem
     * passes/[orderCode]/page.tsx. Redirect trình duyệt và webhook PayOS chạy
     * SONG SONG nên khách hoàn toàn có thể tới trước khi đơn kịp CONFIRMED.</p>
     *
     * <p>Domain riêng của tenant (nếu đã ACTIVE) hay subdomain đều do
     * {@link TenantPublicUrlResolver} quyết — xem javadoc class đó.</p>
     */
    private String buildPassViewUrl(GuestOrder order) {
        return tenantBaseUrl(order) + "/passes/" + order.getOrderCode() + "?from=payment";
    }

    /** Khách bấm huỷ giữa chừng → về lại trang vé của tenant, không phải app khác. */
    private String buildTicketsUrl(GuestOrder order) {
        return tenantBaseUrl(order) + "/tickets";
    }

    private String tenantBaseUrl(GuestOrder order) {
        Partner partner = partnerRepository.findById(order.getPartnerId()).orElse(null);
        String base = tenantPublicUrlResolver.baseUrl(partner);
        if (base == null) {
            // Không dựng được URL hợp lệ (thiếu slug/base-domain) → chặn ngay thay
            // vì gửi PayOS 1 returnUrl rác rồi khách trả tiền xong lạc vào hư không.
            throw new BusinessException("The public page domain is not configured for this center.");
        }
        return base;
    }

    /**
     * QR động (số tiền + nội dung khoá sẵn) nếu đủ điều kiện, ngược lại rơi về
     * ảnh QR tĩnh admin đã upload.
     *
     * <p>WHY chặn currency != VND: VietQR là chuẩn NAPAS trong nước, sinh QR cho
     * đơn SGD/USD là tạo mã ngân hàng VN không thanh toán được — tệ hơn hẳn việc
     * chỉ hiện QR tĩnh cũ.</p>
     */
    private String resolveBankQrUrl(BankAccount bank, BigDecimal amount, String orderCode, String currencyCode) {
        if (bank == null) return null;
        if (!"VND".equalsIgnoreCase(currencyCode)) return bank.qrCodeUrl();

        String dynamicQr = vietQrService.buildQuickLinkUrl(
                bank.bankBin(), bank.bankAccountNumber(), amount, orderCode);
        return dynamicQr != null ? dynamicQr : bank.qrCodeUrl();
    }

    // ==========================================
    // MoovPass Generation + Email
    // ==========================================

    /**
     * WHY: Generate 1 MoovPassKey per ticket in the order.
     * Reuses the same key-generation logic as MoovPassKeyServiceImpl.
     * Guest keys have no studentId/parentId/classId — they're anonymous passes.
     */
    private List<MoovPassKey> generateMoovPassForOrder(GuestOrder order) {
        var keys = new ArrayList<MoovPassKey>();

        int duration = (order.getPassType() == 3) ? 180 : 30;
        int sessions = (order.getPassType() == 1) ? 1 : order.getQuantity();
        int dbPassCategory = (order.getPassType() == 1) ? 1 : 2;

        for (int i = 0; i < order.getQuantity(); i++) {
            String keyCode = generateUniqueKeyCode();
            String qrData = qrCodeService.generateQrCode(keyCode);

            var key = MoovPassKey.builder()
                    .partnerId(order.getPartnerId())
                    .guestOrderId(order.getId()) // WHY: link để resend email lấy lại đúng key cũ
                    .passCategory(dbPassCategory)
                    .passType(order.getPassType())
                    .durationDays(duration)
                    .totalSessions(sessions)
                    .remainingSessions(sessions)
                    .keyCode(keyCode)
                    .qrCodeData(qrData)
                    .generatedAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusHours(7))
                    .build();

            keys.add(keyRepository.save(key));
        }

        return keys;
    }

    private String generateUniqueKeyCode() {
        for (int i = 0; i < MAX_KEY_RETRIES; i++) {
            String candidate = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
            if (!keyRepository.existsByKeyCode(candidate)) {
                return candidate;
            }
        }
        throw new BusinessException("Failed to generate a unique key after " + MAX_KEY_RETRIES + " retries.");
    }

    /**
     * Email xác nhận — phiên bản LINK-BASED (không inline QR).
     *
     * <p><b>WHY bỏ inline image, dùng link?</b> — Gmail/Outlook scan inline images cho mục
     * đích anti-virus → render thành "broken icon" + push xuống section attachment, làm
     * email trông xấu và confused khách. Strategy chuẩn industry (Booking, Klook, Galaxy Cinema):
     * email nhỏ gọn → 1 button "View Pass" → web page hiển thị QR responsive, in được.</p>
     *
     * <p><b>URL pattern:</b> {@code {tenant-base}/passes/{orderCode}} — domain riêng
     * hay subdomain do {@link TenantPublicUrlResolver} quyết. Public route, không
     * auth — orderCode là entropy đủ (MOOV-{partnerId}-{5-digit ts}). Nếu sau này
     * cần secure hơn, thêm {@code view_token} vào GuestOrder và include trong link.</p>
     */
    private void sendPassEmail(GuestOrder order, List<MoovPassKey> keys) {
        Partner partner = partnerRepository.findById(order.getPartnerId()).orElse(null);
        String partnerName = partner != null ? partner.getName() : "KIDSmoov";
        String partnerAddress = partner != null && partner.getAddress() != null ? partner.getAddress() : "—";
        String partnerHotline = partner != null && partner.getPhone() != null ? partner.getPhone() : "—";

        String visitDateStr = order.getVisitDate() != null
                ? order.getVisitDate().toString()
                : (order.getCreatedAt() != null ? order.getCreatedAt().toLocalDate().toString() : "—");
        String passTypeName = order.getPassTypeName();

        // CÙNG URL với chỗ PayOS redirect khách về (buildPassViewUrl) — phải đi
        // chung resolver, nếu không khách được trả về domain riêng nhưng email lại
        // trỏ subdomain cho đúng cùng 1 cái vé.
        String passViewUrl = tenantPublicUrlResolver.baseUrl(partner) + "/passes/" + order.getOrderCode();

        String subject = "[%s] - Ticket confirmation - %s"
                .formatted(partnerName, order.getOrderCode());

        String body = EmailLayout.p("Hi <strong>" + EmailLayout.esc(order.getGuestName()) + "</strong>,")
                + EmailLayout.p("Thank you for choosing <strong>" + EmailLayout.esc(partnerName)
                        + "</strong> for your child's play experience. Your order is confirmed.")
                + EmailLayout.table(
                        "Order code", EmailLayout.esc(order.getOrderCode()),
                        "Pass type", EmailLayout.esc(passTypeName),
                        "Quantity", order.getQuantity() + " pass(es)",
                        "Visit date", visitDateStr,
                        "Total paid", order.getTotalAmount().toPlainString() + " "
                                + EmailLayout.esc(order.getCurrencyCode()),
                        "Location", EmailLayout.esc(partnerAddress))
                + EmailLayout.h2("How to use your pass")
                + EmailLayout.ol(
                        "Tap the button below to open your Moov Pass (QR code).",
                        "On arrival, show the QR code at the reception desk. Our team will check you in "
                                + "and guide your child to the play area.",
                        "Children and parents should bring non-slip socks for safe play.")
                + EmailLayout.button(passViewUrl, "Get your Moov Pass")
                + EmailLayout.small("Or copy this link:<br><a href=\"" + passViewUrl
                        + "\" style=\"color:#127BF9;word-break:break-all\">" + passViewUrl + "</a>")
                + EmailLayout.callout("Need urgent help? Call our hotline: <strong>"
                        + EmailLayout.esc(partnerHotline) + "</strong>.")
                + EmailLayout.p("See you and your family at <strong>" + EmailLayout.esc(partnerName) + "</strong>.")
                + EmailLayout.signature();

        // Không còn inline images → dùng sendEmail thông thường, body nhẹ hơn nhiều.
        emailService.sendEmail(order.getGuestEmail(), subject,
                EmailLayout.wrap("Your booking is confirmed", body));

        log.info("Sent MoovPass confirmation email to {} for order {} (link: {})",
                order.getGuestEmail(), order.getOrderCode(), passViewUrl);
    }

    /**
     * Public endpoint: load pass + QR cho khách xem trên web sau khi click link email.
     */
    @Override
    @Transactional(readOnly = true)
    public GuestOrderPassView getPassesByOrderCode(String orderCode) {
        GuestOrder order = orderRepository.findByOrderCode(orderCode)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderCode));

        // WHY: chỉ cho xem khi đã CONFIRMED — tránh khách xem trước lúc admin verify.
        if (order.getStatus() != GuestOrderStatus.CONFIRMED) {
            throw new ResourceNotFoundException(
                    "Pass not yet available for order " + orderCode + ". Please wait for confirmation.");
        }

        List<MoovPassKey> keys = keyRepository.findAllByGuestOrderIdOrderByIdAsc(order.getId());
        Partner partner = partnerRepository.findById(order.getPartnerId()).orElse(null);

        List<PassQrItem> passes = keys.stream()
                .map(k -> PassQrItem.builder()
                        .keyCode(k.getKeyCode())
                        .qrCodeData(k.getQrCodeData())
                        .passType(k.getPassType())
                        .passTypeName(switch (k.getPassType()) {
                            case 1 -> "Entry Pass";
                            case 2 -> "Day Pass";
                            case 3 -> "Session Pass";
                            default -> "Pass";
                        })
                        .build())
                .toList();

        return GuestOrderPassView.builder()
                .orderCode(order.getOrderCode())
                .guestName(order.getGuestName())
                .passTypeName(order.getPassTypeName())
                .quantity(order.getQuantity())
                .visitDate(order.getVisitDate())
                .partnerName(partner != null ? partner.getName() : "MoovPark")
                .partnerAddress(partner != null ? partner.getAddress() : null)
                .partnerHotline(partner != null ? partner.getPhone() : null)
                .passes(passes)
                .build();
    }
}
