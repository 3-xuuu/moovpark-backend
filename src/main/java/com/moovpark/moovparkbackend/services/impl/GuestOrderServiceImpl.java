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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    @Override
    @Transactional
    public void confirmOrder(int orderId, int partnerId, ConfirmGuestOrderRequest request) {
        GuestOrder order = findOrderForPartner(orderId, partnerId);

        // Only PENDING → CONFIRMED (skip PAID step for manual confirm)
        if (order.getStatus() == GuestOrderStatus.PENDING) {
            order.setStatus(GuestOrderStatus.CONFIRMED);
        } else if (order.getStatus() == GuestOrderStatus.PAID) {
            order.confirm();
        } else {
            throw new BusinessException("Cannot confirm order with status: " + order.getStatus());
        }

        if (request.note() != null) {
            order.setNote(request.note());
        }

        orderRepository.save(order);

        // Auto-generate MoovPass keys + send email to guest
        List<MoovPassKey> generatedKeys = generateMoovPassForOrder(order);
        if (order.getGuestEmail() != null && !order.getGuestEmail().isBlank()) {
            sendPassEmail(order, generatedKeys);
        }

        log.info("Confirmed guest order {} — generated {} MoovPass keys", order.getOrderCode(), generatedKeys.size());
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
     * WHY: Email HTML contains pass codes + inline QR image (base64 data URI).
     * Guest chỉ cần show email tại quầy → staff scan QR từ điện thoại.
     */
    private void sendPassEmail(GuestOrder order, List<MoovPassKey> keys) {
        String partnerName = partnerRepository.findById(order.getPartnerId())
                .map(Partner::getName).orElse("MoovPark");

        StringBuilder passRows = new StringBuilder();
        for (int i = 0; i < keys.size(); i++) {
            MoovPassKey k = keys.get(i);
            passRows.append("""
                <tr>
                    <td style="padding:12px 16px; border-bottom:1px solid #eee; font-weight:bold; color:#074694;">
                        Pass %d
                    </td>
                    <td style="padding:12px 16px; border-bottom:1px solid #eee;">
                        <code style="font-size:16px; font-weight:bold; background:#f5faff; padding:4px 10px; border-radius:6px;">%s</code>
                    </td>
                    <td style="padding:12px 16px; border-bottom:1px solid #eee;">
                        %s
                    </td>
                </tr>
            """.formatted(
                    i + 1,
                    k.getKeyCode(),
                    k.getPassType() == 1 ? "Entry Pass" : k.getPassType() == 2 ? "Day Pass" : "Session Pass"
            ));
        }

        // Build QR images section and prepare inline attachments
        StringBuilder qrSection = new StringBuilder();
        Map<String, String> inlineImages = new HashMap<>();
        
        for (int i = 0; i < keys.size(); i++) {
            MoovPassKey k = keys.get(i);
            if (k.getQrCodeData() != null && !k.getQrCodeData().isBlank()) {
                String cid = "qr_" + k.getKeyCode();
                inlineImages.put(cid, k.getQrCodeData());
                
                qrSection.append("""
                    <div style="display:inline-block; text-align:center; margin:10px 15px;">
                        <img src="cid:%s" width="180" height="180" alt="QR Code" style="border:1px solid #eee; border-radius:12px;" />
                        <p style="margin:6px 0 0; font-size:13px; font-weight:bold; color:#074694;">%s</p>
                    </div>
                """.formatted(cid, k.getKeyCode()));
            }
        }

        String html = """
            <div style="max-width:600px; margin:0 auto; font-family:Arial,sans-serif; color:#333;">
                <div style="background:#074694; color:white; padding:24px 32px; border-radius:16px 16px 0 0;">
                    <h1 style="margin:0; font-size:24px;">🎟️ Your MoovPass is Ready!</h1>
                    <p style="margin:8px 0 0; opacity:0.8; font-size:14px;">Order: %s</p>
                </div>
                <div style="padding:28px 32px; background:white; border:1px solid #eee; border-top:none;">
                    <p style="font-size:15px;">Hi <strong>%s</strong>,</p>
                    <p style="font-size:15px;">Thank you for your purchase at <strong>%s</strong>! Your MoovPass has been confirmed and is ready to use.</p>
                    
                    <table style="width:100%%; border-collapse:collapse; margin:20px 0;">
                        <thead>
                            <tr style="background:#f5faff;">
                                <th style="padding:10px 16px; text-align:left; font-size:12px; color:#074694; text-transform:uppercase;">#</th>
                                <th style="padding:10px 16px; text-align:left; font-size:12px; color:#074694; text-transform:uppercase;">Code</th>
                                <th style="padding:10px 16px; text-align:left; font-size:12px; color:#074694; text-transform:uppercase;">Type</th>
                            </tr>
                        </thead>
                        <tbody>%s</tbody>
                    </table>
                    
                    <div style="text-align:center; margin:24px 0; padding:20px; background:#f5faff; border-radius:12px;">
                        <p style="margin:0 0 12px; font-size:13px; color:#074694; font-weight:bold;">📱 Show these QR codes at the entrance</p>
                        %s
                    </div>
                    
                    <div style="background:#fff8f0; padding:16px 20px; border-radius:10px; border-left:4px solid #ff924e; margin:20px 0;">
                        <p style="margin:0; font-size:13px; color:#666;">💡 <strong>Tip:</strong> Save this email or take a screenshot of the QR codes. Just show them at the entrance for quick access!</p>
                    </div>
                </div>
                <div style="padding:16px 32px; background:#f9f9f9; border-radius:0 0 16px 16px; text-align:center; font-size:12px; color:#999;">
                    <p style="margin:0;">Powered by MoovPark • %s</p>
                </div>
            </div>
        """.formatted(
                order.getOrderCode(),
                order.getGuestName(),
                partnerName,
                passRows.toString(),
                qrSection.toString(),
                partnerName
        );

        emailService.sendEmailWithInlineImages(
                order.getGuestEmail(),
                "🎟️ Your MoovPass is Ready — " + order.getOrderCode(),
                html,
                inlineImages
        );

        log.info("Sent MoovPass email to {} for order {}", order.getGuestEmail(), order.getOrderCode());
    }
}
