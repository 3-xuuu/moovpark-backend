package com.moovpark.moovparkbackend.services.impl;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Canh giữ: KHÔNG email nào được phép log mật khẩu/OTP/link reset ra plaintext.
 *
 * <p>Trước sửa (21-22/09/2026, phát hiện khi kiểm prod đợt V1): {@code sendNewAccountEmail}
 * có block "Fallback log in case email sending fails" in nguyên Role/Email/Password ra
 * log.info — bất kỳ ai đọc được log container (kể cả log aggregator) thấy mật khẩu ban
 * đầu của MỌI tài khoản mới tạo (Staff/Partner/Center qua 6 nơi gọi {@code createUser}
 * tương đương). Xác nhận thật trên prod: tạo 1 tài khoản test qua
 * {@code POST /api/partners/register}, đọc được mật khẩu nguyên văn từ
 * {@code docker logs moovpark-backend}.
 *
 * <p>Test này KHÔNG gọi qua Spring (bean thật là {@code @Async}, chạy khác thread) — new
 * trực tiếp {@link EmailServiceImpl}, gọi thẳng method → đồng bộ, bắt log bằng
 * {@link ListAppender} gắn vào chính logger của class. Assert: trong TOÀN BỘ log event
 * phát sinh khi tạo tài khoản, không event nào chứa chuỗi mật khẩu gốc — bất kể sau này
 * còn log dòng nào khác hay không (canh giữ hồi quy, không phải canh giữ đúng 0 dòng).
 */
class EmailServiceImplPasswordLogTest {

    private static final String SECRET_PASSWORD = "S3cr3t-P@ssw0rd-DoNotLog-9f3a";

    private ListAppender<ILoggingEvent> appender;
    private Logger emailServiceLogger;

    @BeforeEach
    void attachAppender() {
        emailServiceLogger = (Logger) LoggerFactory.getLogger(EmailServiceImpl.class);
        appender = new ListAppender<>();
        appender.start();
        emailServiceLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        emailServiceLogger.detachAppender(appender);
    }

    @Test
    void sendNewAccountEmail_neverLogsThePlaintextPassword() throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        // MimeMessageHelper can mot MimeMessage that (khong phai mock) de setFrom/setText
        // khong nem NPE tren cac API JavaMail noi bo.
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        EmailServiceImpl emailService = new EmailServiceImpl(mailSender);
        ReflectionTestUtils.setField(emailService, "fromAddress", "noreply@moovpark.com");
        ReflectionTestUtils.setField(emailService, "replyToAddress", "contact@moovpark.com");

        // Goi truc tiep (khong qua Spring proxy) -> @Async vo hieu luc, chay dong bo tren
        // thread test -> ListAppender bat duoc toan bo log ngay khi method return.
        emailService.sendNewAccountEmail(
                "guard-" + System.nanoTime() + "@schema-guard.test",
                "guard-" + System.nanoTime() + "@schema-guard.test",
                SECRET_PASSWORD,
                "PARTNER");

        List<String> loggedMessages = appender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(loggedMessages)
                .as("EmailServiceImpl không được log mật khẩu gốc dưới bất kỳ hình thức nào. "
                        + "Các dòng đã log: " + loggedMessages)
                .noneMatch(msg -> msg.contains(SECRET_PASSWORD));
    }
}
