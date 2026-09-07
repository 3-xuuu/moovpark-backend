package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.MoovPassTopUpResponses.TopUpQuote;
import com.moovpark.moovparkbackend.dto.response.PaymentIntentResponse;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.ForbiddenException;
import com.moovpark.moovparkbackend.exceptions.ResourceNotFoundException;
import com.moovpark.moovparkbackend.models.CenterKeyConfig;
import com.moovpark.moovparkbackend.models.Invoice;
import com.moovpark.moovparkbackend.models.MoovPassKey;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.models.enums.InvoiceStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentIntentStatus;
import com.moovpark.moovparkbackend.models.enums.TuitionPaymentSourceType;
import com.moovpark.moovparkbackend.repositories.CenterKeyConfigRepository;
import com.moovpark.moovparkbackend.repositories.InvoiceRepository;
import com.moovpark.moovparkbackend.repositories.MoovPassKeyRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.MoovPassTopUpService;
import com.moovpark.moovparkbackend.services.RevenueLedgerService;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentApplier;
import com.moovpark.moovparkbackend.services.payment.TuitionPaymentGatewayResolver;
import com.moovpark.moovparkbackend.services.payment.dto.TuitionCheckoutRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Phụ huynh tự nạp thêm buổi vào thẻ Session Pass (docs/TUITION_PLAN.md Pha 3).
 *
 * <p><b>WHY service riêng thay vì thêm method vào {@code MoovPassKeyServiceImpl}?</b>
 * Class đó đã hơn 700 dòng và mọi thứ trong nó đều là thao tác của STAFF, có
 * {@code DelegationGuard} + {@code PlanQuotaValidator} ở đầu mỗi method. Luồng này
 * ngược lại: người bấm là phụ huynh, không có quyền quản trị nào, và tiền đi qua
 * cổng thanh toán chứ không phải staff xác nhận tay. Trộn vào sẽ phải đọc kỹ từng
 * guard để biết cái nào áp cho ai.</p>
 *
 * <p><b>Vì sao đây là món rẻ nhất của Pha 3:</b> giá đã có sẵn ở
 * {@code center_key_configs.price_per_session} — không cần bảng giá mới, không cần
 * migration. Chỉ thiếu đúng một đường cho phụ huynh bấm.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MoovPassTopUpServiceImpl implements MoovPassTopUpService, TuitionPaymentApplier {

    /** passType 3 = Session Pass — hằng số này đã dùng sẵn ở MoovPassKeyServiceImpl. */
    private static final int SESSION_PASS_TYPE = 3;

    private final MoovPassKeyRepository keyRepository;
    private final PartnerRepository partnerRepository;
    private final CenterKeyConfigRepository keyConfigRepository;
    private final TuitionPaymentIntentRepository intentRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final RevenueLedgerService revenueLedgerService;
    private final InvoiceRepository invoiceRepository;

    @Value("${app.payos-tuition.return-url}")
    private String returnUrl;

    @Value("${app.payos-tuition.cancel-url}")
    private String cancelUrl;

    @Value("${app.tuition-payment.intent-ttl-minutes:30}")
    private int intentTtlMinutes;

    // ──────────────────────────────────────────────────────────────────────────
    // BÁO GIÁ
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * <p><b>WHY trả {@code available=false} kèm lý do thay vì ném lỗi?</b> Đây là câu
     * hỏi "có mua được không", và câu trả lời "không" là kết quả hợp lệ. Ném lỗi sẽ
     * bắt app phải bắt exception cho một luồng bình thường, và thường dẫn tới việc ẩn
     * nút mà không nói vì sao.</p>
     */
    @Override
    @Transactional(readOnly = true)
    public TopUpQuote quote(Integer keyId, Integer parentId) {
        MoovPassKey key = findOwnedKey(keyId, parentId);

        if (key.getPassType() != SESSION_PASS_TYPE) {
            return new TopUpQuote(false, "Chỉ thẻ theo buổi mới nạp thêm được.",
                    null, null, key.getRemainingSessions());
        }
        if (key.getRevokedAt() != null) {
            return new TopUpQuote(false, "Thẻ đã bị thu hồi.", null, null, key.getRemainingSessions());
        }

        CenterKeyConfig cfg = resolveConfig(key);
        if (cfg == null || cfg.getPricePerSession() == null || cfg.getPricePerSession().signum() <= 0) {
            return new TopUpQuote(false, "Trung tâm chưa niêm yết giá mỗi buổi.",
                    null, null, key.getRemainingSessions());
        }

        return new TopUpQuote(true, null, cfg.getPricePerSession(),
                cfg.getCurrencyCode(), key.getRemainingSessions());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // TẠO LINK THANH TOÁN
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * <p><b>WHY lưu {@code sessions} lên intent thay vì suy lại từ số tiền lúc webhook
     * về?</b> Giá mỗi buổi có thể đổi giữa lúc phụ huynh mở link và lúc tiền về. Chia
     * ngược số tiền cho đơn giá MỚI sẽ ra số buổi khác thứ họ đã mua. Số buổi là thứ
     * cần chốt tại thời điểm giao dịch, giống cách charge chốt totalAmount.</p>
     *
     * <p><b>WHY dedupe theo intent PENDING chưa hết hạn?</b> Mirror
     * {@code TuitionChargeServiceImpl.createPaymentIntentForParent}: phụ huynh bấm
     * nhiều lần không nên sinh ra một loạt link song song mà bất kỳ cái nào cũng thu
     * được tiền. Ở đây dedupe phải tính CẢ số buổi — mua 5 buổi rồi đổi ý mua 10 là
     * hai đơn khác nhau, trả lại link cũ sẽ thu sai.</p>
     */
    @Override
    @Transactional
    public PaymentIntentResponse createTopUpIntent(Integer keyId, Integer parentId, int additionalSessions) {
        MoovPassKey key = findOwnedKey(keyId, parentId);

        TopUpQuote q = quote(keyId, parentId);
        if (!q.available()) {
            throw new BusinessException(q.reason());
        }

        var existing = intentRepository
                .findFirstBySourceTypeAndSourceRefIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        TuitionPaymentSourceType.MOOVPASS_TOPUP, keyId,
                        TuitionPaymentIntentStatus.PENDING, LocalDateTime.now());
        if (existing.isPresent() && existing.get().getSessions() != null
                && existing.get().getSessions() == additionalSessions) {
            var i = existing.get();
            log.info("createTopUpIntent: reuse PENDING intent={} for key={} ({} buổi)",
                    i.getId(), keyId, additionalSessions);
            return new PaymentIntentResponse(i.getId(), i.getCheckoutUrl(), null);
        }

        BigDecimal total = q.pricePerSession().multiply(BigDecimal.valueOf(additionalSessions));

        var resolved = gatewayResolver.resolveFor(key.getPartnerId());
        if (!resolved.gateway().supportsCurrency(q.currencyCode())) {
            throw new BusinessException("Cổng thanh toán của trung tâm không thu được "
                    + q.currencyCode() + ".");
        }

        TuitionPaymentIntent intent = TuitionPaymentIntent.builder()
                .sourceType(TuitionPaymentSourceType.MOOVPASS_TOPUP)
                .sourceRefId(keyId)
                .partnerId(key.getPartnerId())
                .provider(resolved.gateway().provider())
                .amount(total)
                .currencyCode(q.currencyCode())
                .sessions(additionalSessions)
                .expiresAt(LocalDateTime.now().plusMinutes(intentTtlMinutes))
                .build();
        intent = intentRepository.save(intent);

        var checkout = resolved.gateway().createCheckout(
                TuitionCheckoutRequest.builder()
                        .orderCode(intent.getId())
                        .amount(total)
                        .currency(q.currencyCode())
                        .description("Nap buoi")
                        .returnUrl(returnUrl)
                        .cancelUrl(cancelUrl)
                        .build(),
                resolved.credentials());

        intent.setCheckoutUrl(checkout.checkoutUrl());
        intent.setPaymentLinkId(checkout.paymentLinkId());
        intentRepository.save(intent);

        log.info("MoovPass top-up intent created: id={}, key={}, sessions={}, amount={} {}",
                intent.getId(), keyId, additionalSessions, total, q.currencyCode());
        return new PaymentIntentResponse(intent.getId(), checkout.checkoutUrl(), checkout.qrCode());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // ÁP GIAO DỊCH ĐÃ VERIFY
    // ──────────────────────────────────────────────────────────────────────────

    @Override
    public TuitionPaymentSourceType sourceType() {
        return TuitionPaymentSourceType.MOOVPASS_TOPUP;
    }

    /**
     * Cộng buổi vào thẻ sau khi cổng xác nhận đã thu tiền — mirror đúng phần "có thu
     * tiền" của {@code MoovPassKeyServiceImpl.topUpSessions} (cộng buổi + ghi ledger +
     * ghi invoice), chỉ khác bằng chứng thanh toán là mã giao dịch cổng thay vì ảnh
     * chứng từ do staff tải lên.
     *
     * <p>Khoá intent TRƯỚC rồi mới khoá thẻ — cùng thứ tự với mọi applier khác, để
     * hai webhook về cùng lúc không khoá chéo nhau.</p>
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

        var key = keyRepository.findById(intent.getSourceRefId()).orElse(null);
        if (key == null) {
            log.warn("applyOnlinePayment: MoovPass key {} không tồn tại (intent={})",
                    intent.getSourceRefId(), intentId);
            return false;
        }

        // Số buổi lấy từ intent (chốt lúc tạo link), KHÔNG chia ngược từ số tiền —
        // xem javadoc createTopUpIntent.
        int sessions = intent.getSessions() != null ? intent.getSessions() : 0;
        if (sessions <= 0) {
            log.error("applyOnlinePayment: intent {} thiếu số buổi — không cộng gì vào thẻ {}",
                    intentId, key.getId());
            return false;
        }

        key.addSessions(sessions);
        keyRepository.save(key);

        String note = "Phụ huynh tự nạp %d buổi qua %s (mã GD: %s)"
                .formatted(sessions, provider, transactionId);
        revenueLedgerService.recordMoovPassTopUp(key, intent.getAmount(), note);

        invoiceRepository.save(Invoice.builder()
                .moovPassKeyId(key.getId())
                .partnerId(key.getPartnerId())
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
                .invoiceRequested(false)
                .build());

        intent.setStatus(TuitionPaymentIntentStatus.PAID);
        intent.setPaidAt(LocalDateTime.now());
        intent.setPaidTransactionId(transactionId);
        intentRepository.save(intent);

        log.info("MoovPass top-up applied: intent={}, key={}, +{} buổi (còn lại {}), amount={} {}",
                intentId, key.getId(), sessions, key.getRemainingSessions(),
                intent.getAmount(), intent.getCurrencyCode());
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
}
