package com.moovpark.moovparkbackend.services.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.services.AiServiceClient;
import com.moovpark.moovparkbackend.services.TranslationItem;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Hợp đồng POST /api/content/translate của moovpark-ai-service, chạy với server giả. */
class AiTranslationServiceTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpServer server;
    private final AtomicReference<String> seenRequest = new AtomicReference<>();
    private final AtomicReference<String> seenKey = new AtomicReference<>();
    private final AtomicReference<String> response = new AtomicReference<>("{}");
    private final AtomicInteger status = new AtomicInteger(200);
    private AiTranslationService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seenRequest.set(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " "
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            seenKey.set(exchange.getRequestHeaders().getFirst("X-AI-Service-Key"));
            byte[] out = response.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        service = new AiTranslationService(new AiServiceClient("http://127.0.0.1:" + server.getAddress().getPort(), "secret-key"));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sendsLanguagesKeysAndFormatsAndReturnsTranslationsByKey() throws Exception {
        response.set("{\"translations\":[{\"key\":\"u0\",\"text\":\"Bonjour\"},{\"key\":\"u1\",\"text\":\"<p>Salut</p>\"}],\"skipped\":[],\"meta\":{\"model\":\"m\"}}");

        Map<String, String> out = service.translateBatch("vi", "fr", List.of(
                new TranslationItem("u0", "Xin chào", false),
                new TranslationItem("u1", "<p>Chào</p>", true)));

        assertThat(out).containsOnly(Map.entry("u0", "Bonjour"), Map.entry("u1", "<p>Salut</p>"));
        assertThat(seenKey.get()).isEqualTo("secret-key");
        assertThat(seenRequest.get()).startsWith("POST /api/content/translate ");
        JsonNode body = JSON.readTree(seenRequest.get().substring(seenRequest.get().indexOf('{')));
        assertThat(body.get("source_language").asText()).isEqualTo("vi");
        assertThat(body.get("target_language").asText()).isEqualTo("fr");
        assertThat(body.get("texts")).hasSize(2);
        assertThat(body.get("texts").get(0).get("format").asText()).isEqualTo("text");
        assertThat(body.get("texts").get(1).get("format").asText()).isEqualTo("html");
        assertThat(body.get("texts").get(1).get("text").asText()).isEqualTo("<p>Chào</p>");
    }

    @Test
    void skippedItemsAreAbsentFromTheResult() {
        response.set("{\"translations\":[{\"key\":\"u0\",\"text\":\"Bonjour\"}],\"skipped\":[\"u1\"],\"meta\":{}}");

        Map<String, String> out = service.translateBatch("vi", "fr", List.of(
                new TranslationItem("u0", "a", false), new TranslationItem("u1", "b", false)));

        assertThat(out).containsOnlyKeys("u0");
    }

    @Test
    void ignoresUnknownKeysAndBlankTextSoNoGarbageReachesTheI18nColumn() {
        response.set("{\"translations\":[{\"key\":\"u0\",\"text\":\"  \"},{\"key\":\"zzz\",\"text\":\"Extra\"},{\"key\":\"u1\",\"text\":\"OK\"}]}");

        Map<String, String> out = service.translateBatch("vi", "fr", List.of(
                new TranslationItem("u0", "a", false), new TranslationItem("u1", "b", false)));

        assertThat(out).containsOnly(Map.entry("u1", "OK"));
    }

    @Test
    void providerFailureIsSurfacedInsteadOfReturningTheSourceText() {
        // Azure cũ nuốt lỗi và trả chữ gốc → job ghi chữ gốc làm "bản dịch". Giờ phải ném.
        status.set(503);
        response.set("{\"error\":\"down\"}");

        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(new TranslationItem("u0", "a", false))))
                .isInstanceOf(AiServiceException.class);
    }

    @Test
    void allItemsFailedIs422AndSurfacesAsAnError() {
        status.set(422);
        response.set("{\"error\":\"TRANSLATION_INVALID\"}");

        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(new TranslationItem("u0", "a", false))))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectsBatchesThatBreakTheAiServiceLimitsBeforeCallingIt() {
        List<TranslationItem> tooMany = java.util.stream.IntStream.range(0, 41)
                .mapToObj(i -> new TranslationItem("u" + i, "x", false)).toList();
        assertThatThrownBy(() -> service.translateBatch("vi", "fr", tooMany)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.translateBatch("vi", "vi", List.of(new TranslationItem("u0", "x", false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(new TranslationItem("u0", "x".repeat(20_001), false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(
                new TranslationItem("u0", "x".repeat(12_000), false), new TranslationItem("u1", "y".repeat(12_000), false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(
                new TranslationItem("u0", "x", false), new TranslationItem("u0", "y", false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.translateBatch("vi", "fr", List.of(new TranslationItem("u0", " ", false))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(seenRequest.get()).isNull();
    }
}
