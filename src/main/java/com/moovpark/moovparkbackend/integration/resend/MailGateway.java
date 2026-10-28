package com.moovpark.moovparkbackend.integration.resend;

import java.util.Map;

/**
 * Cổng gửi thư của CRM email. Mọi lời gọi tới nhà cung cấp (hiện là Resend) đi qua interface này.
 *
 * <p>WHY có interface: đổi sang Amazon SES / Postmark sau này chỉ viết lại một lớp, CRM không đổi.
 * Cùng ý với {@code OtpSender} bên moov-app. Bản mặc định là {@link LogMailGateway} (không gửi thật),
 * bản gửi thật phải bật chủ động bằng {@code app.crm.mail.provider=resend}.</p>
 */
public interface MailGateway {

    /**
     * Gửi một thư.
     *
     * @throws MailGatewayException khi gửi lỗi; {@link MailGatewayException#isRetryable()} cho biết có nên thử lại
     */
    SendResult send(OutboundMail mail);

    /**
     * Lấy nội dung đầy đủ của một thư ĐẾN theo id nhà cung cấp. Webhook "đã nhận thư" chỉ báo metadata, không kèm
     * nội dung, nên phải gọi thêm.
     *
     * @throws MailGatewayException khi không lấy được; {@link MailGatewayException#isRetryable()} cho biết có nên thử lại
     */
    ReceivedMail fetchReceived(String providerEmailId);

    /** @param headers tên header viết thường (theo nhà cung cấp); có thể rỗng */
    record ReceivedMail(String html, String text, String messageId, Map<String, String> headers) {}

    /**
     * @param idempotencyKey khoá chống gửi trùng (id thư trong CRM): gọi lại cùng khoá thì nhà cung cấp
     *                       trả kết quả cũ thay vì gửi thêm một thư
     * @param headers        header tuỳ chỉnh, ví dụ {@code List-Unsubscribe}
     * @param tags           nhãn gắn vào thư, trả lại trong webhook để ghép sự kiện
     */
    record OutboundMail(String idempotencyKey, String from, String to, String replyTo, String subject,
                        String html, String text, Map<String, String> headers, Map<String, String> tags) {}

    /** @param providerId id do nhà cung cấp cấp, dùng để ghép webhook về đúng thư */
    record SendResult(String providerId) {}
}
