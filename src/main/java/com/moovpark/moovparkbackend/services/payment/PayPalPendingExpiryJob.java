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
 * Đóng các invoice PayPal bỏ dở (khách tạo order rồi không trả) thành EXPIRED.
 *
 * <p><b>WHY cần?</b> VnPayReconciliationJob chỉ quét đơn 20 phút → 24 giờ. Đơn PayPal
 * khách bỏ ngang (order CREATED, không bao giờ approve) nằm PENDING mãi: lịch sử mua gói
 * hiện "Đang xử lý" vô thời hạn, admin không phân biệt được với đơn đang chờ thật.</p>
 *
 * <p><b>Thứ tự an toàn</b> (PaymentServiceImpl.expireIfAbandoned):</p>
 * <ol>
 *   <li>Hỏi PayPal lần cuối: khách đã approve thì capture luôn → PAID. Chỉ đóng khi
 *       PayPal xác nhận khách CHƯA TỪNG đồng ý (CREATED/PAYER_ACTION_REQUIRED). Lỗi
 *       mạng hay capture đang chờ duyệt → giữ nguyên.</li>
 *   <li>Đóng EXPIRED (khoá row).</li>
 *   <li>Sau đó PaymentServiceImpl.payPalPrecheck KHÔNG capture đơn EXPIRED nữa — khách
 *       approve link cũ thì tiền không bị trừ. Nếu một capture đã chạy đúng lúc job đóng
 *       đơn, applyPaidInvoice vẫn nhận EXPIRED → giao gói, không nuốt tiền khách.</li>
 * </ol>
 *
 * <p>WHY 24 giờ? Trùng biên của VnPayReconciliationJob — 24 giờ đầu đơn đã được đối soát
 * nhiều lần; quá mốc đó mà khách vẫn chưa approve thì coi như bỏ.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PayPalPendingExpiryJob {

    private final InvoiceSubscriptionRepository invoiceRepository;
    private final PaymentService paymentService;

    @Value("${app.paypal.pending-expiry-enabled:true}")
    private boolean enabled;

    @Value("${app.paypal.pending-expiry-hours:24}")
    private long expiryHours;

    @Scheduled(cron = "${app.paypal.pending-expiry-cron:0 30 * * * *}")
    public void expireAbandoned() {
        if (!enabled) return;
        LocalDateTime before = LocalDateTime.now().minusHours(expiryHours);
        List<InvoiceSubscription> stale = invoiceRepository.findPendingByProviderCreatedBefore(
                PaymentProvider.PAYPAL.name(), before);
        if (stale.isEmpty()) return;

        int expired = 0;
        for (InvoiceSubscription inv : stale) {
            try {
                if (paymentService.expireIfAbandoned(inv.getOrderId(),
                        "PayPal order not completed within " + expiryHours + "h")) {
                    expired++;
                }
            } catch (Exception ex) {
                // 1 đơn lỗi không được làm gãy cả batch.
                log.warn("PayPal expiry failed for orderId={}: {}", inv.getOrderId(), ex.getMessage());
            }
        }
        if (expired > 0) {
            log.info("PayPal expiry job: closed {} abandoned invoice(s)", expired);
        }
    }
}
