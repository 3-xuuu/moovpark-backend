package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.EmailService;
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
     * Stripe báo chargeback/dispute — ngân hàng chủ thẻ tự rút tiền về, KHÔNG
     * phải quyết định của MoovPark (khác hẳn "hoàn tiền chủ động", hệ thống
     * không có luồng đó). Đây CHỈ là cảnh báo để admin biết mà xử lý thủ công
     * (vd liên hệ center, chuẩn bị bằng chứng phản hồi Stripe) — KHÔNG tự động
     * hạ gói hay đổi trạng thái invoice, tránh 1 dispute (có thể sai/gian lận
     * từ phía khách) tự ý cắt dịch vụ của center đang dùng hợp lệ.
     */
    @Async
    public void notifyDisputeCreated(String orderId, String chargeId, Long amount, String currency, String reason) {
        try {
            List<String> recipients = adminRecipients();
            if (recipients.isEmpty()) {
                log.warn("Stripe dispute alert: không có admin recipient nào để gửi, chargeId={}", chargeId);
                return;
            }
            String amountText = amount != null
                    ? "%,d %s".formatted(amount, currency != null ? currency.toUpperCase() : "")
                    : "—";
            String html = EmailLayout.wrap("Stripe dispute / chargeback mới",
                    EmailLayout.badge("CẦN XỬ LÝ THỦ CÔNG")
                            + EmailLayout.p("Stripe vừa ghi nhận 1 dispute (chargeback) — ngân hàng chủ thẻ "
                                    + "tự rút tiền về, hệ thống KHÔNG tự động đổi trạng thái invoice hay hạ gói.")
                            + EmailLayout.table(
                                    "Order ID", EmailLayout.esc(orderId != null ? orderId : "—"),
                                    "Charge ID", EmailLayout.esc(chargeId),
                                    "Số tiền", EmailLayout.esc(amountText),
                                    "Lý do (Stripe)", EmailLayout.esc(reason != null ? reason : "—"))
                            + EmailLayout.callout("Vào Stripe Dashboard → Payments → Disputes để phản hồi "
                                    + "bằng chứng trước hạn Stripe quy định.")
                            + EmailLayout.signature());
            for (String to : recipients) {
                emailService.sendEmail(to, "[MoovPark] Stripe dispute: " + chargeId, html);
            }
            log.warn("Stripe dispute alert đã gửi: chargeId={}, orderId={}, reason={}", chargeId, orderId, reason);
        } catch (Exception ex) {
            log.error("Gửi Stripe dispute alert thất bại: chargeId={}", chargeId, ex);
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
