package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.TuitionPaymentIntent;
import com.moovpark.moovparkbackend.repositories.TuitionPaymentIntentRepository;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * TuitionReconciliationJob — tự chữa các đơn HỌC PHÍ bị treo PENDING vì webhook/IPN
 * không tới.
 *
 * <h3>Vì sao cần, dù đã có webhook?</h3>
 * Webhook không đảm bảo tới 100%: mạng lỗi, server restart đúng lúc vendor gọi, hoặc
 * center dán sai URL vào dashboard vendor rồi sửa sau. Khi đó phụ huynh ĐÃ TRẢ TIỀN
 * nhưng đơn nằm PENDING vĩnh viễn — học phí không được ghi nhận, MoovPass không cấp.
 * Đây là lỗ hổng có thật: luồng subscription đã có {@link VnPayReconciliationJob} từ
 * lâu, còn luồng học phí thì chưa có gì tương đương cho tới nay.
 *
 * <h3>Vì sao KHÔNG đặt {@code @Transactional} ở đây?</h3>
 * Mỗi đơn được áp qua {@link TuitionPaymentApplyDispatcher}, và applier tự mở
 * transaction riêng có khoá row. Để job non-transactional thì một đơn lỗi KHÔNG kéo
 * cả batch rollback — mirror đúng cách {@link VnPayReconciliationJob} làm.
 *
 * <h3>Vì sao chỉ áp khi SUCCESS, không đụng gì với CANCELLED/FAILED?</h3>
 * Đối soát chỉ nên CHỮA, không nên khoá. Một đơn vendor báo "chưa thanh toán" hôm nay
 * vẫn có thể được trả sau (link PayOS sống nhiều giờ). Tự đánh CANCELLED sẽ chặn
 * chính lần thanh toán hợp lệ sau đó — đúng loại lỗi đã từng xảy ra ở Stripe khi
 * status "open" bị coi là thất bại.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TuitionReconciliationJob {

    private final TuitionPaymentIntentRepository intentRepository;
    private final TuitionPaymentGatewayResolver gatewayResolver;
    private final TuitionPaymentApplyDispatcher applyDispatcher;
    private final PaymentAuditLogger auditLogger;

    @Value("${app.tuition-reconcile.enabled:true}")
    private boolean enabled;

    /**
     * Cận trên: bỏ qua đơn mới hơn ngần này phút (phụ huynh có thể đang trả dở).
     * Đặt 20 phút cho khớp link PayOS/VNPAY vốn sống ~15 phút, mirror
     * {@link VnPayReconciliationJob}.
     */
    @Value("${app.tuition-reconcile.min-age-minutes:20}")
    private int minAgeMinutes;

    /** Cận dưới: không đụng đơn cũ hơn ngần này giờ — xem javadoc findStalePending. */
    @Value("${app.tuition-reconcile.max-age-hours:24}")
    private int maxAgeHours;

    @Scheduled(cron = "${app.tuition-reconcile.cron:0 5/10 * * * *}")
    public void reconcileStalePending() {
        if (!enabled) return;

        LocalDateTime now = LocalDateTime.now();
        List<TuitionPaymentIntent> stale = intentRepository.findStalePending(
                now.minusHours(maxAgeHours), now.minusMinutes(minAgeMinutes));
        if (stale.isEmpty()) return;

        log.info("Tuition reconcile: quét {} đơn PENDING quá hạn", stale.size());
        int recovered = 0;
        for (TuitionPaymentIntent intent : stale) {
            if (reconcileOne(intent)) recovered++;
        }
        if (recovered > 0) {
            log.info("Tuition reconcile: đã chữa {} đơn bị webhook miss", recovered);
        }
    }

    /**
     * @return true nếu đơn thực sự được chuyển sang đã-thu-tiền nhờ lần đối soát này.
     */
    private boolean reconcileOne(TuitionPaymentIntent intent) {
        String orderCode = String.valueOf(intent.getId());
        try {
            // L5: đơn ghi sẵn merchant đã tạo link (gatewayPartnerId) → tra ĐÚNG merchant đó,
            // kể cả khi root đổi uỷ quyền của chi nhánh giữa lúc tạo link và lúc đối soát
            // (cùng cách tra credential với webhook). Đơn tạo trước V7 chưa có cột này thì
            // dùng lại luật lúc tạo link (resolveFor). Center đổi vendor → credential mới
            // không tra được đơn cũ, vendor trả "không tìm thấy" → INVALID → giữ nguyên, an toàn.
            // TC-E-12: a disconnected gateway keeps credentials for in-flight intents;
            // reconciliation must use the webhook/verification path, not the new-link path.
            var resolved = intent.getGatewayPartnerId() != null
                    ? gatewayResolver.resolveForWebhook(intent.getGatewayPartnerId())
                    : gatewayResolver.resolveForWebhook(intent.getPartnerId());
            PaymentVerification v = resolved.gateway()
                    .queryPaymentLink(orderCode, intent.getPaymentLinkId(), intent.getCreatedAt(),
                            resolved.credentials());

            String providerTag = resolved.gateway().provider().name();
            auditLogger.logIpnInbound(providerTag + "_RECONCILE", orderCode, null, true,
                    java.util.Map.of("partnerId", String.valueOf(intent.getPartnerId())),
                    v.outcome().name(), v.message());

            if (!v.isSuccess()) {
                // INVALID/CANCELLED/FAILED đều KHÔNG đổi trạng thái — xem javadoc class.
                log.debug("Tuition reconcile: đơn {} chưa có kết quả ({})", orderCode, v.outcome());
                return false;
            }

            long paidAmount = v.paidAmount() != null ? v.paidAmount() : 0L;
            boolean applied = applyDispatcher.apply(intent.getId(), paidAmount, v.transactionId(), providerTag);
            if (applied) {
                log.info("Tuition reconcile ĐÃ CHỮA: intentId={}, provider={}, amount={}",
                        intent.getId(), providerTag, paidAmount);
            }
            return applied;
        } catch (Exception ex) {
            // Center chưa cấu hình cổng, credential hỏng, mạng lỗi... — một đơn lỗi
            // không được làm gãy cả batch.
            log.warn("Tuition reconcile lỗi ở intentId={}: {}", intent.getId(), ex.getMessage());
            return false;
        }
    }
}
