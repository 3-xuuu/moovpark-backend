package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.InvoiceSubscription;
import com.moovpark.moovparkbackend.repositories.InvoiceSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * VnPayReconciliationJob — đối soát tự động các đơn PENDING quá hạn (bắt IPN miss).
 *
 * <p>Tên giữ nguyên vì lịch sử, nhưng job quét MỌI invoice subscription PENDING:
 * reconcileOrder hỏi đúng cổng đã tạo đơn (invoice.paymentProvider) — VNPAY querydr,
 * PayPal GET order + capture nếu khách đã approve mà callback/webhook đều miss.</p>
 *
 * WHY cần job này dù đã có IPN?
 * -> IPN không đảm bảo 100% tới (mạng lỗi, server restart đúng lúc callback). Nếu
 *    user đã trả tiền mà IPN miss → invoice treo PENDING vĩnh viễn, plan không nâng
 *    cấp dù đã thu tiền. Job chủ động hỏi VNPAY (querydr) để tự chữa.
 *
 * WHY KHÔNG @Transactional ở method này?
 * -> Mỗi reconcileOrder() đã tự mở transaction riêng. Để job non-transactional thì
 *    1 đơn lỗi KHÔNG rollback cả batch — các đơn còn lại vẫn được xử lý độc lập.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VnPayReconciliationJob {

    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PaymentService paymentService;

    @Value("${app.vnpay.reconcile-enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.vnpay.reconcile-cron:0 */10 * * * *}")
    public void reconcileStalePending() {
        if (!enabled) return;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime to = now.minusMinutes(20);  // đã qua timeout 15' của payment URL
        LocalDateTime from = now.minusHours(24);   // không đụng đơn quá cũ

        List<InvoiceSubscription> stale = invoiceRepository.findStalePending(from, to);
        if (stale.isEmpty()) return;

        log.info("Reconcile job: scanning {} stale PENDING invoices", stale.size());
        int recovered = 0;
        for (InvoiceSubscription inv : stale) {
            try {
                // clientIp=null → gateway fallback loopback (đây là tác vụ nền, không có request).
                var result = paymentService.reconcileOrder(inv.getOrderId(), null);
                if ("UPGRADED".equals(result.status())) {
                    recovered++;
                    log.info("Reconcile RECOVERED orderId={} (IPN had been missed)", inv.getOrderId());
                }
            } catch (Exception ex) {
                // 1 đơn lỗi không được làm gãy cả batch.
                log.warn("Reconcile failed for orderId={}: {}", inv.getOrderId(), ex.getMessage());
            }
        }
        if (recovered > 0) {
            log.info("Reconcile job: recovered {} invoice(s) that missed IPN", recovered);
        }
    }
}
