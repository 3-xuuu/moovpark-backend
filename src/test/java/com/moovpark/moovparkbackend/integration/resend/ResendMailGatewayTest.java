package com.moovpark.moovparkbackend.integration.resend;

import com.moovpark.moovparkbackend.integration.resend.MailGateway.OutboundMail;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cổng gửi thư nói chuyện với một máy chủ HTTP thật trên localhost: timeout, phân loại lỗi tạm/vĩnh viễn và header
 * gửi đi. Không dùng mock RestClient để test đúng cơ chế timeout của HTTP client.
 */
class ResendMailGatewayTest {

    private HttpServer server;
    private final AtomicReference<com.sun.net.httpserver.Headers> lastHeaders = new AtomicReference<>();
    private HttpContext context;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Đặt (hoặc thay) câu trả lời của máy chủ giả; gọi lại để đổi sang mã khác. */
    private void respond(int status, String body, long delayMs) {
        if (context != null) server.removeContext(context);
        context = server.createContext("/emails", exchange -> {
            lastHeaders.set(exchange.getRequestHeaders());
            exchange.getRequestBody().readAllBytes();
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (IOException clientGaveUp) {
                // Client đã bỏ vì timeout: đúng điều test muốn thấy.
            } finally {
                exchange.close();
            }
        });
    }

    private ResendMailGateway gateway(long readTimeoutMs) {
        return new ResendMailGateway(baseUrl(), "re_test_key", 1000, readTimeoutMs);
    }

    private static OutboundMail mail() {
        return new OutboundMail("crm-msg-42", "A <a@example.com>", "to@example.com", "r+x@reply.example.com", "Chào",
                "<p>Hi</p>", "Hi", Map.of(), Map.of("crm_message_id", "42"));
    }

    @Test
    @DisplayName("Resend treo quá hạn đọc: ném lỗi TẠM (thử lại được) thay vì giữ luồng gửi mãi")
    void readTimeoutIsRetryable() {
        respond(200, "{\"id\":\"re_1\"}", 1500);

        long start = System.nanoTime();
        MailGatewayException ex = assertThrows(MailGatewayException.class, () -> gateway(200).send(mail()));

        assertTrue(ex.isRetryable());
        assertTrue((System.nanoTime() - start) / 1_000_000 < 1200, "phải trả lỗi sớm, không đợi hết 1,5 giây của máy chủ");
    }

    @Test
    @DisplayName("Không kết nối được (cổng đóng): lỗi tạm")
    void connectionRefusedIsRetryable() {
        server.stop(0);

        MailGatewayException ex = assertThrows(MailGatewayException.class, () -> gateway(200).send(mail()));

        assertTrue(ex.isRetryable());
    }

    @Test
    @DisplayName("200 có id: trả providerId; gửi kèm Bearer và Idempotency-Key")
    void successSendsAuthAndIdempotencyKey() {
        respond(200, "{\"id\":\"re_abc\"}", 0);

        var result = gateway(2000).send(mail());

        assertEquals("re_abc", result.providerId());
        assertEquals("Bearer re_test_key", lastHeaders.get().getFirst("Authorization"));
        assertEquals("crm-msg-42", lastHeaders.get().getFirst("Idempotency-Key"));
    }

    @Test
    @DisplayName("429 và 5xx là lỗi tạm; 4xx khác là lỗi vĩnh viễn")
    void statusClassification() {
        for (int status : new int[]{429, 500, 503}) {
            respond(status, "{}", 0);
            assertTrue(assertThrows(MailGatewayException.class, () -> gateway(2000).send(mail())).isRetryable(), "HTTP " + status);
        }
        for (int status : new int[]{401, 403, 422}) {
            respond(status, "{}", 0);
            assertFalse(assertThrows(MailGatewayException.class, () -> gateway(2000).send(mail())).isRetryable(), "HTTP " + status);
        }
    }

    @Test
    @DisplayName("200 nhưng không có id: lỗi vĩnh viễn, không coi là đã gửi")
    void missingIdIsPermanent() {
        respond(200, "{}", 0);

        assertFalse(assertThrows(MailGatewayException.class, () -> gateway(2000).send(mail())).isRetryable());
    }

    @Test
    @DisplayName("200 nhưng phản hồi không phải JSON: lỗi tạm (thư có thể đã đi, Idempotency-Key lo chuyện trùng)")
    void unreadableBodyIsRetryable() {
        server.createContext("/emails", exchange -> {
            byte[] bytes = "<html>oops</html>".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });

        assertTrue(assertThrows(MailGatewayException.class, () -> gateway(2000).send(mail())).isRetryable());
    }
}
