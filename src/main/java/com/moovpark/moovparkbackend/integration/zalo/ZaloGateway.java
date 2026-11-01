package com.moovpark.moovparkbackend.integration.zalo;

/**
 * Cổng gửi tin Zalo OA. Tách khỏi {@code MailGateway} vì Zalo gửi theo id người dùng (không phải địa chỉ email), không có
 * tiêu đề/HTML và có cửa sổ trả lời riêng.
 *
 * <p>CHƯA kiểm với Zalo thật: đường dẫn và định dạng dựa trên mã nguồn cộng đồng, không phải tài liệu chính thức. Xem
 * {@code docs/CRM_EMAIL_PLAN.md}, mục Phase Z.</p>
 */
public interface ZaloGateway {

    /** @param messageId id tin do Zalo cấp (nếu có), để ghép sự kiện về sau */
    record SendResult(String messageId) {}

    /**
     * Gửi một tin chữ tới người dùng Zalo (tin tư vấn: chỉ trong cửa sổ trả lời sau tin cuối của người dùng).
     *
     * @throws ZaloGatewayException lỗi; {@code isRetryable()} cho biết có nên thử lại
     */
    SendResult sendText(String zaloUserId, String text);
}
