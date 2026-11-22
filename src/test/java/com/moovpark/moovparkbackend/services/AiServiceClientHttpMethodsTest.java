package com.moovpark.moovparkbackend.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TC-G-08: renaming a chat is a PATCH, which the JDK HttpURLConnection behind SimpleClientHttpRequestFactory cannot send
 * (it throws "Invalid HTTP method: PATCH"), so the client reported "AI service unavailable". Runs against a local stub.
 */
class AiServiceClientHttpMethodsTest {

    private HttpServer server;
    private final AtomicReference<String> seen = new AtomicReference<>();
    private AiServiceClient client;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " key="
                    + exchange.getRequestHeaders().getFirst("X-AI-Service-Key") + " " + body);
            byte[] out = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        client = new AiServiceClient("http://127.0.0.1:" + server.getAddress().getPort(), "secret-key");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void renameChatSendsAPatchWithTheJsonBody() {
        JsonNode result = client.renameChat(56, "chat-1", "Lịch tuần này");

        assertThat(result.get("ok").asBoolean()).isTrue();
        assertThat(seen.get()).startsWith("PATCH /api/conversation/partner/56/chats/chat-1 key=secret-key")
                .contains("\"title\":\"Lịch tuần này\"");
    }

    @Test
    void otherMethodsStillWork() {
        client.listChats(56, false);
        assertThat(seen.get()).startsWith("GET /api/conversation/partner/56/chats?sandbox=false");

        client.deleteChat(56, "chat-1");
        assertThat(seen.get()).startsWith("DELETE /api/conversation/partner/56/chats/chat-1");

        client.putSettings(56, java.util.Map.of("a", 1));
        assertThat(seen.get()).startsWith("PUT /api/settings/56").contains("\"a\":1");

        client.uploadKbDocument(56, "T", "u", new org.springframework.mock.web.MockMultipartFile(
                "file", "a.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8)));
        assertThat(seen.get()).startsWith("POST /api/kb/documents").contains("filename=\"a.txt\"").contains("hello");

        client.mapColumns(java.util.Map.of("cols", "x"));
        assertThat(seen.get()).startsWith("POST /api/migration/map-columns").contains("\"cols\":\"x\"");
    }
}
