package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.utils.CurrencyResolver;

import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.ApproveRequest;
import com.moovpark.moovparkbackend.dto.request.MoovPassTopUpDecisionRequests.RejectRequest;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpRequestSummary;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.MoovPassTopUpRequest;
import com.moovpark.moovparkbackend.models.Notification;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.FinanceSettings;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.InvoicePaymentMethod;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.DelegatedCapability;
import com.moovpark.moovparkbackend.models.enums.MoovPassTopUpRequestStatus;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassTopUpRequestRepository;
import com.moovpark.moovparkbackend.repositories.NotificationRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.CallerContextService;
import com.moovpark.moovparkbackend.services.DelegationGuard;
import com.moovpark.moovparkbackend.services.FinanceSettingsService;
import com.moovpark.moovparkbackend.services.MoovPassTopUpService;
import com.moovpark.moovparkbackend.services.NotificationService;
import com.moovpark.moovparkbackend.services.TenantLanguageService;
import com.moovpark.moovparkbackend.utils.ParentNotificationI18n;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.ManualPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Phụ huynh XIN nạp thêm buổi vào thẻ Session Pass, staff DUYỆT (chốt số buổi
 * + giá, có thể giảm giá) mới mở đường trả tiền (docs/TUITION_PLAN.md Pha 3).
 *
 * <p><b>WHY bắt buộc duyệt, không cho phụ huynh tự trả ngay?</b> Chốt đổi
 * hướng của user sau khi bản đầu (tự phục vụ hoàn toàn) đã code xong nhưng
 * chưa push: trung tâm cần TƯ VẤN trước khi bán thêm buổi — có thể đổi số
 * buổi, áp giảm giá, hoặc từ chối nếu học viên không còn học. Bỏ hẳn đường tự
 * phục vụ cũ, không giữ lại làm lựa chọn song song.</p>
 *
 * <p><b>WHY service riêng thay vì thêm vào {@code MoovPassKeyServiceImpl}?</b>
 * Class đó hơn 700 dòng và mọi method đều là thao tác của STAFF, mở đầu bằng
 * {@code DelegationGuard} + {@code PlanQuotaValidator}. Luồng XIN của phụ
 * huynh không có quyền quản trị nào; luồng DUYỆT của staff thì có, nhưng gắn
 * chung với luồng thu tiền qua cổng — trộn cả ba vào 1 class sẽ phải đọc kỹ
 * từng guard để biết cái nào áp cho ai.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassTopUpServiceImpl implements MoovPassTopUpService, TuitionPaymentApplier,
        ManualPaymentApplier {

    /** passType 3 = Session Pass — hằng số đã dùng sẵn ở MoovPassKeyServiceImpl. */
    private static final int SESSION_PASS_TYPE = 3;

    /** Request đang PENDING hoặc APPROVED coi là "đang sống" — mirror partial unique index DB. */
    private static final List<MoovPassTopUpRequestStatus> ACTIVE_STATUSES =
            List.of(MoovPassTopUpRequestStatus.PENDING, MoovPassTopUpRequestStatus.APPROVED);

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final ParentRepository parentRepository;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final MoovPassTopUpRequestRepository requestRepository;
    private final TuitionPaymentIntentRepository intentRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final RevenueLedgerService revenueLedgerService;
    private final InvoiceRepository invoiceRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final TenantLanguageService tenantLanguageService;
    private final CallerContextService callerContextService;
    private final FinanceSettingsService financeSettingsService;
    private final DelegationGuard delegationGuard;
    private final com.moovpark.moovparkbackend.services.SessionLedgerService sessionLedgerService;
    private final com.moovpark.moovparkbackend.services.SessionPriceResolver sessionPriceResolver;

    @Value("${app.payos-tuition.return-url}")
    private String returnUrl;

    @Value("${app.payos-tuition.cancel-url}")
    private String cancelUrl;

    @Value("${app.tuition-payment.intent-ttl-minutes:30}")
    private int intentTtlMinutes;

    // ──────────────────────────────────────────────────────────────────────────
    // BÁO GIÁ THAM KHẢO
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * <p><b>WHY trả {@code available=false} kèm lý do thay vì ném lỗi?</b> Đây là câu
     * hỏi "có xin được không", và câu trả lời "không" là kết quả hợp lệ. Ném lỗi sẽ
     * bắt app phải bắt exception cho một luồng bình thường.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public TopUpQuote quote(Integer keyId, Integer parentId) {
        MoovPassKey key = findOwnedKey(keyId, parentId);

        if (key.getPassType() != SESSION_PASS_TYPE) {
            return new TopUpQuote(false, "Only session-based passes can be topped up.",
                    null, null, key.getRemainingSessions());
        }
        if (key.getRevokedAt() != null) {
            return new TopUpQuote(false, "The pass has been revoked.", null, null, key.getRemainingSessions());
        }

        CenterKeyConfig cfg = resolveConfig(key);
        if (cfg == null || cfg.getPricePerSession() == null || cfg.getPricePerSession().signum() <= 0) {
            return new TopUpQuote(false, "The center has not listed a per-session price.",
                    null, null, key.getRemainingSessions());
        }

        return new TopUpQuote(true, null, sessionPriceResolver.unitPriceFor(key, cfg.getPricePerSession()),
                cfg.getCurrencyCode(), key.getRemainingSessions());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PHỤ HUYNH: XIN NẠP BUỔI
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public TopUpRequestSummary requestTopUp(Integer keyId, Integer parentId, int requestedSessions) {
        MoovPassKey key = findOwnedKey(keyId, parentId);
        if (key.getPassType() != SESSION_PASS_TYPE) {
            throw new BusinessException("Only session-based passes can be topped up.");
        }
        if (key.getRevokedAt() != null) {
            throw new BusinessException("The pass has been revoked.");
        }
        // Mirror partial unique index DB — trả lỗi rõ ràng trước khi đụng constraint.
        if (requestRepository.existsByMoovPassKeyIdAndStatusIn(keyId, ACTIVE_STATUSES)) {
            throw new BusinessException(
                    "This pass already has an unprocessed top-up request — please wait for the center to respond.");
        }

        MoovPassTopUpRequest request = requestRepository.save(MoovPassTopUpRequest.builder()
                .partnerId(key.getPartnerId())
                .moovPassKeyId(keyId)
                .parentId(parentId)
                .studentId(key.getStudentId())
                .requestedSessions(requestedSessions)
                .status(MoovPassTopUpRequestStatus.PENDING)
                .requestedAt(LocalDateTime.now())
                .build());

        notifyStaffAboutRequest(key, request);

        log.info("MoovPass top-up requested: id={}, key={}, parent={}, requestedSessions={}",
                request.getId(), keyId, parentId, requestedSessions);
        return toSummary(request, key);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopUpRequestSummary> listForParent(Integer parentId) {
        var requests = requestRepository.findByParentIdOrderByRequestedAtDesc(parentId);
        return mapWithKeys(requests);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PHỤ HUYNH: TRẢ TIỀN CHO REQUEST ĐÃ DUYỆT
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * <p><b>WHY dedupe theo intent PENDING chưa hết hạn?</b> Mirror
     * {@code TuitionChargeServiceImpl.createPaymentIntentForParent}: phụ huynh bấm
     * nhiều lần không nên sinh ra một loạt link song song mà bất kỳ cái nào cũng thu
     * được tiền.</p>
     */
    @Override
    @Transactional
    public PaymentIntentResponse createPaymentIntent(Integer requestId, Integer parentId) {
        MoovPassTopUpRequest request = findOwnedRequestForParent(requestId, parentId);
        if (request.getStatus() != MoovPassTopUpRequestStatus.APPROVED) {
            throw new BusinessException("This request has not been approved or has already been completed.");
        }

        var existing = intentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.MOOVPASS_TOPUP, requestId,
                        TuitionPaymentIntentStatus.PENDING, LocalDateTime.now());
        if (existing.isPresent()) {
            var i = existing.get();
            log.info("createPaymentIntent: reuse PENDING intent={} for topup request={}", i.getId(), requestId);
            return new PaymentIntentResponse(i.getId(), i.getCheckoutUrl(), null);
        }

        var resolved = gatewayResolver.resolveFor(request.getPartnerId());
        if (!resolved.gateway().supportsCurrency(request.getCurrencyCode())) {
            throw new BusinessException("The center's payment gateway cannot collect "
                    + request.getCurrencyCode() + ".");
        }

        TuitionPaymentIntent intent = TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP)
                .sourceRefId(requestId)
                .partnerId(request.getPartnerId())
                .provider(resolved.gateway().provider())
                .gatewayPartnerId(resolved.ownerPartnerId()) // L5: merchant nhận tiền
                .amount(request.getTotalAmount())
                .currencyCode(request.getCurrencyCode())
                .sessions(request.getApprovedSessions())
                .expiresAt(LocalDateTime.now().plusMinutes(intentTtlMinutes))
                .build();
        intent = intentRepository.save(intent);

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(request.getTotalAmount())
                        .currency(request.getCurrencyCode())
                        .description("Nap buoi")
                        .returnUrl(returnUrl)
                        .cancelUrl(cancelUrl)
                        .build(),
                resolved.credentials());

        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        intentRepository.save(intent);

        log.info("MoovPass top-up payment intent created: id={}, request={}, sessions={}, amount={} {}",
                intent.getId(), requestId, request.getApprovedSessions(),
                request.getTotalAmount(), request.getCurrencyCode());
        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // STAFF: DUYỆT / TỪ CHỐI
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<TopUpRequestSummary> listPendingForPartner(Integer partnerId) {
        // Cùng phạm vi với findOwnedRequestForStaff: node của người duyệt + chi nhánh/khu con
        //   (P4.6). Trước đây root DUYỆT được yêu cầu của khu nhưng danh sách không hiện ra.
        // P4.11: bỏ đơn vị đối tác tự duyệt được — xem rootReviewsFor.
        var requests = requestRepository.findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                reviewNodeIds(partnerId), MoovPassTopUpRequestStatus.PENDING);
        return mapWithKeys(requests);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopUpRequestSummary> listApprovedForPartner(Integer partnerId) {
        var requests = requestRepository.findByPartnerIdInAndStatusOrderByRequestedAtAsc(
                reviewNodeIds(partnerId), MoovPassTopUpRequestStatus.APPROVED);
        return mapWithKeys(requests);
    }

    private List<Integer> reviewNodeIds(Integer partnerId) {
        List<Integer> nodeIds = new ArrayList<>();
        nodeIds.add(partnerId);
        partnerRepository.findByParentId(partnerId).stream()
                .filter(this::rootReviewsFor)
                .forEach(p -> nodeIds.add(p.getId()));
        return nodeIds;
    }

    /**
     * <p><b>WHY re-resolve bảng giá ngay lúc duyệt, không dùng giá đã hiện lúc phụ
     * huynh xin?</b> Đây là thời điểm CAM KẾT thật — mirror đúng cách
     * {@code TuitionChargeServiceImpl.generateForRegistration} snapshot giá lúc
     * staff bấm, không phải lúc đơn được tạo. Bảng giá có thể đã đổi giữa hai mốc.</p>
     */
    @Override
    @Transactional
    public TopUpRequestSummary approve(Integer requestId, Integer partnerId, User caller,
                                        ApproveRequest req) {
        MoovPassTopUpRequest request = findOwnedRequestForStaff(requestId, partnerId);
        if (request.getStatus() != MoovPassTopUpRequestStatus.PENDING) {
            throw new BusinessException("This request has already been processed.");
        }

        MoovPassKey key = keyRepository.findById(request.getMoovPassKeyId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "MoovPass key not found: #" + request.getMoovPassKeyId()));
        CenterKeyConfig cfg = resolveConfig(key);
        if (cfg == null || cfg.getPricePerSession() == null || cfg.getPricePerSession().signum() <= 0) {
            throw new BusinessException("The center has not listed a per-session price — cannot approve.");
        }

        // A3-02: giá/buổi của gói học phí gắn với lớp; giá thẻ chung của trung tâm chỉ là dự phòng.
        BigDecimal unitPrice = sessionPriceResolver.unitPriceFor(key, cfg.getPricePerSession());
        BigDecimal baseAmount = unitPrice.multiply(BigDecimal.valueOf(req.approvedSessions()));
        BigDecimal discount = req.discountAmount() != null ? req.discountAmount() : BigDecimal.ZERO;
        if (discount.compareTo(baseAmount) > 0) {
            throw new BusinessException("The discount cannot exceed the original price.");
        }
        if (discount.signum() > 0 && !callerContextService.resolve(caller).isOwner()) {
            assertDiscountWithinStaffCap(baseAmount, discount, req.discountReason(), partnerId);
        }
        BigDecimal total = baseAmount.subtract(discount);

        request.setApprovedSessions(req.approvedSessions());
        request.setUnitPrice(unitPrice);
        request.setCurrencyCode(cfg.getCurrencyCode());
        request.setBaseAmount(baseAmount);
        request.setDiscountAmount(discount);
        request.setDiscountReason(req.discountReason());
        request.setTotalAmount(total);
        request.setStatus(MoovPassTopUpRequestStatus.APPROVED);
        request.setApprovedAt(LocalDateTime.now());
        request.setApprovedBy(caller.getId());
        requestRepository.save(request);

        notifyParentAboutDecision(request, ParentNotificationI18n.Key.TOPUP_APPROVED_TITLE,
                (lang) -> ParentNotificationI18n.t(lang, ParentNotificationI18n.Key.TOPUP_APPROVED_BODY,
                        req.approvedSessions(),
                        ParentNotificationI18n.formatMoney(total, cfg.getCurrencyCode(), lang)));

        log.info("MoovPass top-up approved: id={}, key={}, approvedSessions={}, total={} {}",
                requestId, key.getId(), req.approvedSessions(), total, cfg.getCurrencyCode());
        return toSummary(request, key);
    }

    /**
     * ROLE-AUDIT P0-11 (Đợt D): nhân viên giảm giá lúc duyệt tối đa
     * {@link FinanceSettings#effectiveMaxDiscountPercentForStaff()}% so với giá gốc
     * ({@code baseAmount}), bắt buộc lý do. Chỉ áp cho staff — chủ trường không giới
     * hạn (đã lọc ở call site qua {@code CallerContext.isOwner()}).
     */
    private void assertDiscountWithinStaffCap(BigDecimal baseAmount, BigDecimal discount,
                                              String discountReason, Integer partnerId) {
        if (discountReason == null || discountReason.isBlank()) {
            throw new BusinessException("Please enter a reason when applying a discount.");
        }
        int maxPercent = financeSettingsService.getForTree(partnerId).effectiveMaxDiscountPercentForStaff();
        BigDecimal maxDiscount = baseAmount.multiply(BigDecimal.valueOf(maxPercent))
                .divide(BigDecimal.valueOf(100), RoundingMode.HALF_UP);
        if (discount.compareTo(maxDiscount) > 0) {
            throw new ForbiddenException(
                    ("Staff can discount at most %d%% of the original price. Larger discounts require the school owner.")
                            .formatted(maxPercent));
        }
    }

    @Override
    @Transactional
    public TopUpRequestSummary reject(Integer requestId, Integer partnerId, RejectRequest req) {
        MoovPassTopUpRequest request = findOwnedRequestForStaff(requestId, partnerId);
        if (request.getStatus() != MoovPassTopUpRequestStatus.PENDING) {
            throw new BusinessException("This request has already been processed.");
        }

        request.setStatus(MoovPassTopUpRequestStatus.REJECTED);
        request.setRejectReason(req.reason());
        requestRepository.save(request);

        // Lý do từ chối là chữ staff tự gõ — không dịch được, giữ nguyên.
        notifyParentAboutDecision(request, ParentNotificationI18n.Key.TOPUP_REJECTED_TITLE,
                (lang) -> req.reason());

        log.info("MoovPass top-up rejected: id={}, reason={}", requestId, req.reason());
        var key = keyRepository.findById(request.getMoovPassKeyId()).orElse(null);
        return toSummary(request, key);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // ÁP GIAO DỊCH ĐÃ VERIFY (webhook)
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.MOOVPASS_TOPUP;
    }

    /**
     * Cộng buổi vào thẻ sau khi cổng xác nhận đã thu tiền — mirror đúng phần "có thu
     * tiền" của {@code MoovPassKeyServiceImpl.topUpSessions} (cộng buổi + ghi ledger +
     * ghi invoice), chỉ khác bằng chứng thanh toán là mã giao dịch cổng thay vì ảnh
     * chứng từ staff tải lên.
     *
     * <p>Khoá intent TRƯỚC rồi mới khoá request — cùng thứ tự với mọi applier khác,
     * để hai webhook về cùng lúc không khoá chéo nhau.</p>
     */
    @Override
    @Transactional
    public boolean applyOnlinePayment(Long intentId, long paidAmount, String transactionId, String provider) {
        var intentOpt = intentRepository.findByIdForUpdate(intentId);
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

        long expectedVendorAmount = gatewayResolver.gatewayFor(intent.getProvider())
                .toVendorAmount(intent.getAmount(), intent.getCurrencyCode());
        if (expectedVendorAmount != paidAmount) {
            log.warn("applyOnlinePayment: amount mismatch intent={}, expected={} ({} {}), got={}",
                    intentId, expectedVendorAmount, intent.getAmount(), intent.getCurrencyCode(), paidAmount);
            return false;
        }

        var requestOpt = requestRepository.findByIdForUpdate(intent.getSourceRefId());
        if (requestOpt.isEmpty()) {
            log.warn("applyOnlinePayment: topup request {} không tồn tại (intent={})",
                    intent.getSourceRefId(), intentId);
            return false;
        }
        var request = requestOpt.get();

        if (request.getStatus() == MoovPassTopUpRequestStatus.PAID) {
            // Phòng hờ lệch trạng thái giữa intent và request — không nên xảy ra vì
            // intent.status PAID đã chặn ở trên, nhưng idempotent vẫn đúng phải là true.
            log.info("applyOnlinePayment: request {} đã PAID — idempotent no-op", request.getId());
            return true;
        }
        if (request.getStatus() != MoovPassTopUpRequestStatus.APPROVED) {
            log.error("applyOnlinePayment: request {} không ở trạng thái APPROVED (status={}) — không cộng buổi",
                    request.getId(), request.getStatus());
            return false;
        }

        var key = keyRepository.findByIdForUpdate(request.getMoovPassKeyId()).orElse(null);
        if (key == null) {
            log.warn("applyOnlinePayment: MoovPass key {} không tồn tại (request={})",
                    request.getMoovPassKeyId(), request.getId());
            return false;
        }

        // Số buổi lấy từ request (chốt lúc staff duyệt), KHÔNG chia ngược từ số
        // tiền — xem javadoc TuitionPaymentSourceType.MOOVPASS_TOPUP.
        int sessions = request.getApprovedSessions() != null ? request.getApprovedSessions() : 0;
        if (sessions <= 0) {
            log.error("applyOnlinePayment: request {} thiếu approvedSessions — không cộng gì vào thẻ {}",
                    request.getId(), key.getId());
            return false;
        }

        key.addSessions(sessions);
        keyRepository.save(key);
        sessionLedgerService.recordPurchase(key, sessions, "TOPUP_ONLINE", request.getId(), null, intent.getAmount(), request.getCurrencyCode());

        String note = "Phụ huynh nạp %d buổi qua %s (mã GD: %s) — yêu cầu #%d"
                .formatted(sessions, provider, transactionId, request.getId());
        // L5: tiền nằm ở merchant đã tạo link.
        revenueLedgerService.recordMoovPassTopUp(key, intent.getAmount(), note, intent.getGatewayPartnerId(), request.getCurrencyCode());

        invoiceRepository.save(Invoice.builder()
                .moovPassKeyId(key.getId())
                .currencyCode(CurrencyResolver.snapshotCode(request.getCurrencyCode()))
                .partnerId(key.getPartnerId())
                .custodianNodeId(intent.getGatewayPartnerId())
                .amount(intent.getAmount())
                .note(note)
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                // Bằng chứng thanh toán là cặp provider + mã giao dịch, mirror
                // RegistrationServiceImpl.PaymentEvidence.online — KHÔNG có ảnh chứng
                // từ vì không ai chuyển khoản tay ở luồng này.
                .paymentProvider(provider)
                .paymentReference(transactionId)
                .paymentMethod(InvoicePaymentMethod.fromProvider(provider))
                .invoiceRequested(false)
                .build());

        request.setStatus(MoovPassTopUpRequestStatus.PAID);
        request.setPaidAt(LocalDateTime.now());
        requestRepository.save(request);

        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        intentRepository.save(intent);

        log.info("MoovPass top-up applied: intent={}, request={}, key={}, +{} buổi (còn lại {}), amount={} {}",
                intentId, request.getId(), key.getId(), sessions, key.getRemainingSessions(),
                intent.getAmount(), intent.getCurrencyCode());
        return true;
    }

    /**
     * Mirror {@link #applyOnlinePayment} cho luồng chuyển khoản tay — staff đã tự đối
     * chiếu ảnh chứng từ với sao kê ngân hàng ({@code ManualPaymentProofServiceImpl
     * .confirm} gọi vào đây SAU KHI đã khoá proof), nên không có "amount mismatch" nào
     * để kiểm — bằng chứng chính là con mắt của staff, không phải webhook từ vendor.
     *
     * <p>Khoá request TRỰC TIẾP (không có intent nào để khoá trước) — vẫn đúng nguyên
     * tắc "khoá là lần chạm DB đầu tiên tới row trong transaction".</p>
     */
    @Override
    @Transactional
    public boolean applyManualPayment(Integer requestId, com.moovpark.moovparkbackend.models.ManualPaymentProof proof) {
        var requestOpt = requestRepository.findByIdForUpdate(requestId);
        if (requestOpt.isEmpty()) {
            log.warn("applyManualPayment: topup request {} không tồn tại", requestId);
            return false;
        }
        var request = requestOpt.get();

        if (request.getStatus() == MoovPassTopUpRequestStatus.PAID) {
            log.info("applyManualPayment: request {} đã PAID — idempotent no-op", request.getId());
            return true;
        }
        if (request.getStatus() != MoovPassTopUpRequestStatus.APPROVED) {
            log.error("applyManualPayment: request {} không ở trạng thái APPROVED (status={}) — không cộng buổi",
                    request.getId(), request.getStatus());
            return false;
        }

        var key = keyRepository.findByIdForUpdate(request.getMoovPassKeyId()).orElse(null);
        if (key == null) {
            log.warn("applyManualPayment: MoovPass key {} không tồn tại (request={})",
                    request.getMoovPassKeyId(), request.getId());
            return false;
        }

        int sessions = request.getApprovedSessions() != null ? request.getApprovedSessions() : 0;
        if (sessions <= 0) {
            log.error("applyManualPayment: request {} thiếu approvedSessions — không cộng gì vào thẻ {}",
                    request.getId(), key.getId());
            return false;
        }

        key.addSessions(sessions);
        keyRepository.save(key);
        sessionLedgerService.recordPurchase(key, sessions, "TOPUP_MANUAL", request.getId(), null, request.getTotalAmount(), request.getCurrencyCode());

        String note = "Phụ huynh chuyển khoản tay nạp %d buổi (yêu cầu #%d, staff xác nhận ảnh chứng từ)"
                .formatted(sessions, request.getId());
        // L5: chủ STK đã được chốt lúc PH nộp ảnh.
        revenueLedgerService.recordMoovPassTopUp(key, request.getTotalAmount(), note, proof.getBankOwnerPartnerId(), request.getCurrencyCode());

        invoiceRepository.save(Invoice.builder()
                .moovPassKeyId(key.getId())
                .currencyCode(CurrencyResolver.snapshotCode(request.getCurrencyCode()))
                .partnerId(key.getPartnerId())
                .custodianNodeId(proof.getBankOwnerPartnerId())
                .amount(request.getTotalAmount())
                .note(note)
                .status(InvoiceStatus.CONFIRMED)
                .confirmedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                // Bằng chứng thanh toán là ảnh chứng từ + STK snapshot — 2 nhánh loại
                // trừ nhau với provider/reference, mirror RegistrationServiceImpl
                // .PaymentEvidence.manual (KHÔNG set paymentProvider/paymentReference).
                .paymentProofUrl(proof.getProofUrl())
                .bankInfoSnapshot(proof.getBankAccountSnapshot())
                // Đợt A: method/người gửi/người duyệt — reviewedBy đã set trước khi dispatcher gọi.
                .paymentMethod(InvoicePaymentMethod.BANK_TRANSFER)
                .sender(proof.getSender())
                .confirmedBy(proof.getReviewedBy())
                .invoiceRequested(false)
                .build());

        request.setStatus(MoovPassTopUpRequestStatus.PAID);
        request.setPaidAt(LocalDateTime.now());
        requestRepository.save(request);

        log.info("MoovPass top-up applied (manual): proof={}, request={}, key={}, +{} buổi (còn lại {})",
                proof.getId(), request.getId(), key.getId(), sessions, key.getRemainingSessions());
        return true;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Thẻ phải thuộc về CHÍNH phụ huynh đang gọi. Controller đã đối chiếu parentId với
     * token; đây là lớp thứ hai chặn việc đổi keyId sang thẻ của nhà khác.
     */
    private MoovPassKey findOwnedKey(Integer keyId, Integer parentId) {
        MoovPassKey key = keyRepository.findById(keyId)
                .orElseThrow(() -> new ResourceNotFoundException("MoovPass key not found: #" + keyId));
        if (key.getParentId() == null || !key.getParentId().equals(parentId)) {
            throw new ForbiddenException("Parents may only top up their own MoovPass cards.");
        }
        return key;
    }

    private MoovPassTopUpRequest findOwnedRequestForParent(Integer requestId, Integer parentId) {
        MoovPassTopUpRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up request not found: #" + requestId));
        if (!Objects.equals(request.getParentId(), parentId)) {
            throw new ForbiddenException("Parents may only pay for their own top-up requests.");
        }
        return request;
    }

    /**
     * Staff sở hữu request khi partnerId khớp trực tiếp, HOẶC staff đang là Complex
     * cha của zone sở hữu request — mirror đúng "owned" check ở
     * {@code MoovPassKeyServiceImpl.topUpSessions}.
     *
     * <p>P4.11: node con phải là node root duyệt hộ — xem {@link #rootReviewsFor}.</p>
     */
    private MoovPassTopUpRequest findOwnedRequestForStaff(Integer requestId, Integer partnerId) {
        MoovPassTopUpRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Top-up request not found: #" + requestId));
        if (request.getPartnerId() == null) {
            throw new ForbiddenException("You are not authorized to act on this top-up request.");
        }
        if (request.getPartnerId().equals(partnerId)) {
            return request;
        }
        Partner owner = partnerRepository.findById(request.getPartnerId())
                .filter(p -> partnerId.equals(p.getParentId()))
                .orElseThrow(() -> new ForbiddenException("You are not authorized to act on this top-up request."));
        if (!rootReviewsFor(owner)) {
            throw new ForbiddenException("\"" + owner.getName() + "\" is run by a partner company — "
                    + "it reviews its own top-up requests.");
        }
        return request;
    }

    /**
     * P4.11 (docs/ROLE_FUNCTION_MAP.md §11.5): hàng chờ xếp theo ĐVVH. Root duyệt hộ chi nhánh
     * trực thuộc và khu tự vận hành; đơn vị đối tác ({@code THIRD_PARTY}) tự chốt số buổi và giảm
     * giá của mình.
     *
     * <p>WHY vẫn duyệt hộ đối tác chưa bật {@code MANAGE_MOOVPASS}: thẻ buổi học cấp kèm học phí
     * mang node của lớp kể cả khi đơn vị không có màn MoovPass. Bỏ root ra thì yêu cầu của phụ
     * huynh kẹt, không ai duyệt.</p>
     *
     * <p>Nạp tại quầy ({@code MoovPassKeyServiceImpl.topUpSessions}) không đổi: khu cho thuê mặc
     * định thu chung tại quầy tổ hợp (§11.3 luật 3).</p>
     */
    private boolean rootReviewsFor(Partner child) {
        return child.getOperatedBy() != OperatedBy.THIRD_PARTY
                || !delegationGuard.isDelegated(child, DelegatedCapability.MANAGE_MOOVPASS);
    }

    /**
     * Bảng giá MoovPass gắn với CENTER, không phải partner sở hữu thẻ — mirror đúng
     * cách {@code MoovPassKeyServiceImpl} tra cứu ({@code partner.resolveCenterId()}
     * rồi tìm config còn hiệu lực của passType đó).
     */
    private CenterKeyConfig resolveConfig(MoovPassKey key) {
        if (key.getPartnerId() == null) return null;
        Integer centerId = partnerRepository.findById(key.getPartnerId())
                .map(Partner::resolveCenterId)
                .orElse(null);
        if (centerId == null) return null;
        return keyConfigRepository
                .findByCenterIdAndPassTypeAndEffectiveToIsNull(centerId, SESSION_PASS_TYPE)
                .orElse(null);
    }

    /**
     * Thông báo cho STAFF khi có yêu cầu mới — bell trong admin, mirror đúng
     * {@code RegistrationServiceImpl.sendNotificationToPartner} (audience theo
     * partnerId + type, không nhắm 1 user cụ thể).
     */
    private void notifyStaffAboutRequest(MoovPassKey key, MoovPassTopUpRequest request) {
        notificationRepository.save(Notification.builder()
                .partnerId(key.getPartnerId())
                .title("Yêu cầu nạp buổi mới")
                .message("Thẻ #%s xin nạp thêm %d buổi".formatted(key.getKeyCode(), request.getRequestedSessions()))
                .type("moovpass_topup")
                .url("/admin/moovpass")
                .createdAt(LocalDateTime.now())
                .build());
    }

    /**
     * Thông báo TARGETED cho phụ huynh (duyệt/từ chối) — mirror
     * {@code RegistrationServiceImpl.notifyParentAboutApproval}: nhắm đúng 1 user qua
     * {@code notificationService.notifyParentUser}, khác broadcast theo audience ở
     * {@link #notifyStaffAboutRequest}. Nuốt mọi lỗi — quyết định duyệt/từ chối đã ghi
     * xong, một cái push hỏng không được phép rollback nó.
     */
    private void notifyParentAboutDecision(MoovPassTopUpRequest request,
                                           ParentNotificationI18n.Key titleKey,
                                           java.util.function.Function<String, String> bodyFor) {
        try {
            if (request.getParentId() == null) return;
            var parent = parentRepository.findById(request.getParentId()).orElse(null);
            if (parent == null || parent.getUserId() == null) return;

            Integer rootTenantId = partnerRepository.findById(request.getPartnerId())
                    .map(Partner::resolveTenantRootId)
                    .orElse(null);
            if (rootTenantId == null) return;

            // Ngôn ngữ chỉ biết được sau khi có rootTenantId, mà nội dung lại thuộc về
            // call-site — nên call-site đưa vào một hàm dựng chuỗi theo lang.
            String lang = tenantLanguageService.uiLangFor(rootTenantId);
            notificationService.notifyParentUser(rootTenantId, parent.getUserId(),
                    ParentNotificationI18n.t(lang, titleKey), bodyFor.apply(lang), null);
        } catch (Exception ex) {
            log.warn("Không gửi được thông báo top-up cho request {}: {}", request.getId(), ex.getMessage());
        }
    }


    private List<TopUpRequestSummary> mapWithKeys(List<MoovPassTopUpRequest> requests) {
        if (requests.isEmpty()) return List.of();
        var keyIds = requests.stream().map(MoovPassTopUpRequest::getMoovPassKeyId).distinct().toList();
        Map<Integer, MoovPassKey> keysById = new HashMap<>();
        keyRepository.findAllById(keyIds).forEach(k -> keysById.put(k.getId(), k));
        return requests.stream().map(r -> toSummary(r, keysById.get(r.getMoovPassKeyId()))).toList();
    }

    private TopUpRequestSummary toSummary(MoovPassTopUpRequest r, MoovPassKey key) {
        return new TopUpRequestSummary(
                r.getId(),
                r.getMoovPassKeyId(),
                key != null ? key.getKeyCode() : null,
                key != null && key.getStudent() != null ? key.getStudent().getFullName() : null,
                r.getRequestedSessions(),
                r.getApprovedSessions(),
                r.getUnitPrice(),
                r.getCurrencyCode(),
                r.getBaseAmount(),
                r.getDiscountAmount(),
                r.getDiscountReason(),
                r.getTotalAmount(),
                r.getStatus() != null ? r.getStatus().name() : null,
                r.getRejectReason(),
                r.getRequestedAt(),
                r.getApprovedAt(),
                key != null && key.getStudent() != null ? key.getStudent().getId() : null);
    }
}
