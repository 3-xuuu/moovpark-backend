package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * PaymentAdminAlertService — cảnh báo vận hành cho SYSTEM_ADMIN khi có sự kiện
 * thanh toán cần chú ý nhưng KHÔNG tự động mutate invoice/plan.
 *
 * WHY tách riêng khỏi PaymentAuditLogger?
 * -> PaymentAuditLogger ghi DB (bằng chứng go-live VNPAY, câm lặng). Class này
 *    CHỦ ĐỘNG báo người — 2 mối quan tâm khác nhau (audit trail vs cần người xử lý).
 *
 * WHY @Async trên method thay vì qua ApplicationEventPublisher + @EventListener?
 * -> Không có transaction nào bao quanh lệnh gọi (stripeWebhook không mutate DB
 *    cho case dispute) nên @TransactionalEventListener(AFTER_COMMIT) — pattern
 *    dùng ở SubscriptionPaidEmailListener/AffiliateEmailListener — sẽ KHÔNG BAO
 *    GIỜ fire (không có transaction nào commit để trigger). @Async method gọi
 *    trực tiếp là đủ và đúng: trả về ngay cho webhook thread, việc gửi mail chạy
 *    nền, không thêm 1 tầng event cho use-case chỉ có 1 caller.
 *
 * WHY nuốt mọi exception?
 * -> Đây là ALERT, không phải business logic. Webhook đã trả 200 cho Stripe
 *    (hoặc sắp trả) — lỗi gửi mail (SMTP down, thiếu config) TUYỆT ĐỐI không
 *    được lan ngược làm hỏng response webhook hay retry-loop phía Stripe.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentAdminAlertService {

    private final UserRepository userRepository;
    private final EmailService emailService;

    /** Hộp thư nội bộ nhận cảnh báo thanh toán. Bỏ trống → mọi user SYSTEM_ADMIN
     *  (mirror PortalRecipientResolver.fallbackAdminRecipients). */
    @Value("${app.payment.admin-notification-email:}")
    private String configuredAdminEmail;

    /**
     * Stripe/PayPal báo chargeback/dispute — người mua/ngân hàng đòi tiền về, KHÔNG
     * phải quyết định của MoovPark (khác hẳn "hoàn tiền chủ động", hệ thống
     * không có luồng đó). Đây CHỈ là cảnh báo để admin biết mà xử lý thủ công
     * (vd liên hệ center, chuẩn bị bằng chứng phản hồi trên dashboard của cổng) — KHÔNG tự động
     * hạ gói hay đổi trạng thái invoice, tránh 1 dispute (có thể sai/gian lận
     * từ phía khách) tự ý cắt dịch vụ của center đang dùng hợp lệ.
     */
    @Async
    public void notifyDisputeCreated(String provider, String orderId, String chargeId, Long amount,
                                     String currency, String reason) {
        String vendor = provider != null ? provider : "Payment";
        try {
            List<String> recipients = adminRecipients();
            if (recipients.isEmpty()) {
                log.warn("{} dispute alert: không có admin recipient nào để gửi, chargeId={}", vendor, chargeId);
                return;
            }
            // amount ở đơn vị nhỏ nhất (cents) — quy về đơn vị chính cho dễ đọc.
            String amountText = amount != null
                    ? "%s %s".formatted(CurrencyResolver.minorToMajor(amount, currency).toPlainString(),
                            currency != null ? currency.toUpperCase() : "")
                    : "—";
            String html = EmailLayout.wrap(vendor + " dispute / chargeback mới",
                    EmailLayout.badge("CẦN XỬ LÝ THỦ CÔNG")
                            + EmailLayout.p(vendor + " vừa ghi nhận 1 dispute (chargeback) — người mua hoặc "
                                    + "ngân hàng chủ thẻ đòi lại tiền, hệ thống KHÔNG tự động đổi trạng thái "
                                    + "invoice hay hạ gói.")
                            + EmailLayout.table(
                                    "Order ID", EmailLayout.esc(orderId != null ? orderId : "—"),
                                    "Transaction ID", EmailLayout.esc(chargeId),
                                    "Số tiền", EmailLayout.esc(amountText),
                                    "Lý do (" + vendor + ")", EmailLayout.esc(reason != null ? reason : "—"))
                            + EmailLayout.callout("Vào " + vendor + " Dashboard → Disputes / Resolution Center "
                                    + "để phản hồi bằng chứng trước hạn " + vendor + " quy định.")
                            + EmailLayout.signature());
            for (String to : recipients) {
                emailService.sendEmail(to, "[MoovPark] " + vendor + " dispute: " + chargeId, html);
            }
            log.warn("{} dispute alert đã gửi: chargeId={}, orderId={}, reason={}", vendor, chargeId, orderId, reason);
        } catch (Exception ex) {
            log.error("Gửi {} dispute alert thất bại: chargeId={}", vendor, chargeId, ex);
        }
    }

    /**
     * Cổng báo 1 đơn subscription bị hoàn tiền (admin hoàn trên dashboard, hoặc chargeback
     * ngân hàng thắng). Hệ thống đã tự: đánh dấu invoice REFUNDED (nếu hoàn toàn bộ) và
     * huỷ/thu hồi hoa hồng affiliate. Phần còn lại — gói/hạn/slot của center — admin chỉnh
     * tay, vì không đảo ngược tự động an toàn được (xem SubscriptionServiceImpl.applyRefund).
     *
     * @param full true = hoàn toàn bộ (invoice đã chuyển REFUNDED); false = hoàn một phần
     */
    @Async
    public void notifyRefund(String provider, String orderId, Integer partnerId, String planName,
                             String captureStatus, boolean full) {
        String vendor = provider != null ? provider : "Payment";
        try {
            List<String> recipients = adminRecipients();
            if (recipients.isEmpty()) {
                log.warn("{} refund alert: không có admin recipient nào để gửi, orderId={}", vendor, orderId);
                return;
            }
            String action = full
                    ? "Invoice đã tự chuyển REFUNDED và hoa hồng affiliate (nếu có) đã bị huỷ/thu hồi. "
                      + "Gói, hạn dùng và slot của center CHƯA bị đổi — vào trang quản trị center để hạ gói "
                      + "hoặc rút ngắn hạn tương ứng với đơn này."
                    : "Đây là hoàn tiền MỘT PHẦN — invoice vẫn PAID, hoa hồng giữ nguyên. Kiểm tra lý do và "
                      + "điều chỉnh gói/hoa hồng bằng tay nếu cần.";
            String html = EmailLayout.wrap(vendor + " hoàn tiền đơn subscription",
                    EmailLayout.badge("CẦN XỬ LÝ THỦ CÔNG")
                            + EmailLayout.p(EmailLayout.esc(action))
                            + EmailLayout.table(
                                    "Order ID", EmailLayout.esc(orderId),
                                    "Partner ID", EmailLayout.esc(partnerId != null ? partnerId.toString() : "—"),
                                    "Gói", EmailLayout.esc(planName != null ? planName : "—"),
                                    "Trạng thái capture (" + vendor + ")", EmailLayout.esc(captureStatus))
                            + EmailLayout.signature());
            for (String to : recipients) {
                emailService.sendEmail(to, "[MoovPark] " + vendor + " refund: " + orderId, html);
            }
            log.warn("{} refund alert đã gửi: orderId={}, full={}", vendor, orderId, full);
        } catch (Exception ex) {
            log.error("Gửi {} refund alert thất bại: orderId={}", vendor, orderId, ex);
        }
    }

    /** Mirror PortalRecipientResolver/AffiliateEmailListener: property nếu có, fallback mọi SYSTEM_ADMIN. */
    private List<String> adminRecipients() {
        if (configuredAdminEmail != null && !configuredAdminEmail.isBlank()) {
            return List.of(configuredAdminEmail.trim());
        }
        return userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .toList();
    }
}
