package com.moovpark.moovparkbackend.integration.whatsapp;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Cổng giả mặc định: chỉ ghi log, không gửi gì. Thiếu cấu hình WhatsApp thì không thể vô tình nhắn tin cho khách.
 * Nội dung tin và số người nhận không được ghi log.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.whatsapp.provider", havingValue = "log", matchIfMissing = true)
public class LogWhatsAppGateway implements WhatsAppGateway {

    @Override
    public SendResult sendText(String waUserId, String text) {
        log.info("[CRM-WHATSAPP][log] giả lập gửi tin ({} ký tự), không gửi thật", text == null ? 0 : text.length());
        return new SendResult("log-" + UUID.randomUUID());
    }
}
