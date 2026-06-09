package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.request.GuestOrderRequests.*;
import com.moovpark.moovparkbackend.dto.response.GuestOrderResponses.*;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.GuestOrderRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.GuestOrderService;
import com.moovpark.moovparkbackend.services.QRCodeService;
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
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GuestOrderServiceImpl implements GuestOrderService {

    private static final int MAX_KEY_RETRIES = 10;

    private final GuestOrderRepository orderRepository;
    private final PartnerRepository partnerRepository;
    private final CenterKeyConfigRepository configRepository;
    private final MoovPassKeyRepository keyRepository;
    private final QRCodeService qrCodeService;
    private final EmailService emailService;

    /**
     * Base domain để build link "View Moov Pass" trong email.
     * <p>Production: {@code moovpark.com} → URL = {@code https://hcm1.moovpark.com/passes/MOOV-1-12345}.
     * Local dev: set {@code APP_TENANT_BASE_DOMAIN=localhost:3000} → {@code http://hcm1.localhost:3000/...}
     * (cần map subdomain qua hosts file hoặc Next.js middleware).</p>
     */
    @org.springframework.beans.factory.annotation.Value("${app.tenant.base-domain}")
    private String tenantBaseDomain;

    @org.springframework.beans.factory.annotation.Value("${app.tenant.scheme:https}")
    private String tenantScheme;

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
                .bankQrUrl(activeBank != null ? activeBank.qrCodeUrl() : null)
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
            GuestOrderStatus guestStatus = GuestOrderStatus.valueOf(status);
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
    public void confirmOrder(int orderId, int partnerId, ConfirmGuestOrderRequest request) {
        GuestOrder order = findOrderForPartner(orderId, partnerId);

        switch (order.getStatus()) {
            case PENDING, PAID -> order.setStatus(GuestOrderStatus.CONFIRMED);
            case CONFIRMED -> throw new BusinessException(
                    "Order " + order.getOrderCode() + " is already confirmed. " +
                    "Use the Resend Email action if the guest didn't receive their pass.");
            default -> throw new BusinessException(
                    "Cannot confirm order with status: " + order.getStatus());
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
        orderRepository.save(order);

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
        GuestOrderStatus newStatus = GuestOrderStatus.valueOf(request.status());

        order.setStatus(newStatus);
        orderRepository.save(order);
    }

    // ==========================================
    // HELPERS
    // ==========================================

    private Partner findPartnerBySlug(String slug) {
        return partnerRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found with slug: " + slug));
    }

    private GuestOrder findOrderForPartner(int orderId, int partnerId) {
        GuestOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!order.getPartnerId().equals(partnerId)) {
            throw new BusinessException("You do not have permission to manage this order.");
        }
        return order;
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
     * <p><b>URL pattern:</b> {@code {scheme}://{slug}.{baseDomain}/passes/{orderCode}}.
     * Public route, không auth — orderCode là entropy đủ (MOOV-{partnerId}-{5-digit ts}).
     * Nếu sau này cần secure hơn, thêm {@code view_token} vào GuestOrder và include trong link.</p>
     */
    private void sendPassEmail(GuestOrder order, List<MoovPassKey> keys) {
        Partner partner = partnerRepository.findById(order.getPartnerId()).orElse(null);
        String partnerName = partner != null ? partner.getName() : "KIDSmoov";
        String partnerSlug = partner != null ? partner.getSlug() : "";
        String partnerAddress = partner != null && partner.getAddress() != null ? partner.getAddress() : "—";
        String partnerHotline = partner != null && partner.getPhone() != null ? partner.getPhone() : "—";

        String visitDateStr = order.getVisitDate() != null
                ? order.getVisitDate().toString()
                : (order.getCreatedAt() != null ? order.getCreatedAt().toLocalDate().toString() : "—");
        String passTypeName = order.getPassTypeName();

        // Build "View Pass" link. Local dev có thể gọi /passes/{orderCode} mà không cần subdomain
        // bằng cách đặt APP_TENANT_BASE_DOMAIN=localhost:3000/{slug-pass-route} — nhưng prod
        // chuẩn là subdomain.
        String passViewUrl = "%s://%s.%s/passes/%s".formatted(
                tenantScheme, partnerSlug, tenantBaseDomain, order.getOrderCode());

        String subject = "[%s] - Xác nhận đặt vé thành công / Ticket Confirmation - %s"
                .formatted(partnerName, order.getOrderCode());

        String html = """
            <div style="max-width:620px; margin:0 auto; font-family:Arial,sans-serif; color:#333; line-height:1.55;">
                <div style="background:#074694; color:white; padding:24px 32px; border-radius:16px 16px 0 0;">
                    <h1 style="margin:0; font-size:22px;">🎟️ Xác nhận đặt vé thành công</h1>
                    <p style="margin:6px 0 0; opacity:0.85; font-size:14px;">Mã đơn hàng: <strong>%s</strong></p>
                </div>

                <div style="padding:28px 32px; background:white; border:1px solid #eee; border-top:none;">
                    <p style="font-size:15px;">Chào bạn <strong>%s</strong>,</p>
                    <p style="font-size:15px;">
                        Cảm ơn bạn đã tin tưởng lựa chọn <strong>%s</strong> cho hành trình trải nghiệm của bé.
                        Đơn hàng của bạn đã được xác nhận thành công.
                    </p>

                    <h3 style="margin:22px 0 10px; font-size:15px; color:#074694;">Thông tin chi tiết:</h3>
                    <table style="width:100%%; border-collapse:collapse; font-size:14px;">
                        <tr><td style="padding:8px 0; color:#666; width:160px;">Loại vé</td><td style="padding:8px 0; font-weight:bold;">%s</td></tr>
                        <tr><td style="padding:8px 0; color:#666;">Số lượng</td><td style="padding:8px 0; font-weight:bold;">%d vé</td></tr>
                        <tr><td style="padding:8px 0; color:#666;">Ngày sử dụng</td><td style="padding:8px 0; font-weight:bold;">%s</td></tr>
                        <tr><td style="padding:8px 0; color:#666;">Tổng thanh toán</td><td style="padding:8px 0; font-weight:bold; color:#ff924e;">%s %s</td></tr>
                        <tr><td style="padding:8px 0; color:#666; vertical-align:top;">Địa điểm</td><td style="padding:8px 0;">%s</td></tr>
                    </table>

                    <h3 style="margin:24px 0 10px; font-size:15px; color:#074694;">Hướng dẫn sử dụng:</h3>
                    <ol style="font-size:14px; padding-left:20px; margin:0;">
                        <li style="margin-bottom:8px;">Vui lòng nhấn vào nút bên dưới để nhận <strong>Moov Pass (Mã QR)</strong>.</li>
                        <li style="margin-bottom:8px;">Khi đến trung tâm, bạn chỉ cần xuất trình mã QR này tại quầy <strong>Lễ tân</strong>. Đội ngũ của chúng tôi sẽ hỗ trợ check-in và hướng dẫn bé vào khu vực trải nghiệm.</li>
                        <li style="margin-bottom:8px;"><strong>Lưu ý:</strong> Bé và phụ huynh vui lòng mang theo <strong>tất (vớ) chống trượt</strong> để đảm bảo an toàn vận động.</li>
                    </ol>

                    <div style="text-align:center; margin:28px 0;">
                        <a href="%s" style="display:inline-block; background:#ff924e; color:white; font-weight:bold; font-size:15px; padding:14px 36px; border-radius:12px; text-decoration:none; box-shadow:0 4px 12px rgba(255,146,78,0.3);">
                            📱 Nhận Moov Pass (Mã QR)
                        </a>
                        <p style="margin:12px 0 0; font-size:12px; color:#999;">
                            Hoặc copy đường dẫn:<br>
                            <a href="%s" style="color:#074694; word-break:break-all;">%s</a>
                        </p>
                    </div>

                    <div style="background:#fff8f0; padding:14px 18px; border-radius:10px; border-left:4px solid #ff924e; margin:20px 0;">
                        <p style="margin:0; font-size:13px; color:#666;">
                            Nếu cần hỗ trợ gấp, vui lòng liên hệ hotline: <strong style="color:#074694;">%s</strong>.
                        </p>
                    </div>

                    <p style="font-size:14px; margin-top:20px;">Hẹn gặp lại gia đình tại <strong>%s</strong>!</p>
                </div>

                <div style="padding:16px 32px; background:#f9f9f9; border-radius:0 0 16px 16px; text-align:center; font-size:12px; color:#999;">
                    <p style="margin:0;">Powered by MoovPark • %s</p>
                </div>
            </div>
        """.formatted(
                order.getOrderCode(),
                order.getGuestName(),
                partnerName,
                passTypeName,
                order.getQuantity(),
                visitDateStr,
                order.getTotalAmount().toPlainString(),
                order.getCurrencyCode(),
                partnerAddress,
                passViewUrl,
                passViewUrl,
                passViewUrl,
                partnerHotline,
                partnerName,
                partnerName
        );

        // Không còn inline images → dùng sendEmail thông thường, body nhẹ hơn nhiều.
        emailService.sendEmail(order.getGuestEmail(), subject, html);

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
