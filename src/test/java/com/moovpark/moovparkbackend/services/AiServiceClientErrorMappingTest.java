package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.exceptions.AiServiceException;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.exceptions.GlobalExceptionHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ai-service failure mapping: 402 credits, 502 provider failure / invalid output, 503 unreachable, other 4xx stay 400. */
class AiServiceClientErrorMappingTest {

    private HttpServer server;
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> body = new AtomicReference<>("{}");
    private AiServiceClient client;
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] out = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status.get(), out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
        client = new AiServiceClient("http://127.0.0.1:" + server.getAddress().getPort(), "k");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ProblemDetail problemFor(AiServiceException ex) {
        return handler.handleAiServiceException(ex);
    }

    @Test
    void creditsExhaustedMapsTo402KeepingErrorCode() {
        status.set(402);
        assertThatThrownBy(() -> client.reportDraft(Map.of())).isInstanceOfSatisfying(AiServiceException.class, e -> {
            ProblemDetail pd = problemFor(e);
            assertThat(pd.getStatus()).isEqualTo(402);
            assertThat(pd.getProperties()).containsEntry("errorCode", "AI_CREDITS_EXHAUSTED");
            // still a BusinessException so batch workflows that stop on AI_CREDITS_EXHAUSTED keep working
            assertThat(e).isInstanceOf(BusinessException.class);
        });
    }

    @Test
    void providerFailureAndRateLimitMapTo502WithoutLeakingUpstreamBody() {
        body.set("{\"detail\":\"Traceback secret-internal\"}");
        for (int code : new int[]{500, 502, 503, 504, 429}) {
            status.set(code);
            assertThatThrownBy(() -> client.reportDraft(Map.of())).isInstanceOfSatisfying(AiServiceException.class, e -> {
                ProblemDetail pd = problemFor(e);
                assertThat(pd.getStatus()).isEqualTo(502);
                assertThat(pd.getProperties()).containsEntry("errorCode", "AI_PROVIDER_FAILED");
                assertThat(pd.getDetail()).doesNotContain("secret-internal").doesNotContain("Traceback");
            });
        }
    }

    @Test
    void unparseableSuccessBodyMapsTo502() {
        status.set(200);
        body.set("not json {");
        assertThatThrownBy(() -> client.reportDraft(Map.of())).isInstanceOfSatisfying(AiServiceException.class,
                e -> assertThat(problemFor(e).getStatus()).isEqualTo(502));
    }

    @Test
    void unreachableMapsTo503() throws Exception {
        int freePort;
        try (ServerSocket s = new ServerSocket(0)) {
            freePort = s.getLocalPort();
        }
        AiServiceClient dead = new AiServiceClient("http://127.0.0.1:" + freePort, "k");
        assertThatThrownBy(() -> dead.reportDraft(Map.of())).isInstanceOfSatisfying(AiServiceException.class, e -> {
            ProblemDetail pd = problemFor(e);
            assertThat(pd.getStatus()).isEqualTo(503);
            assertThat(pd.getProperties()).containsEntry("errorCode", "AI_SERVICE_UNAVAILABLE");
        });
    }

    @Test
    void otherClientErrorsStayPlainBusinessException() {
        status.set(404);
        assertThatThrownBy(() -> client.reportDraft(Map.of()))
                .isInstanceOf(BusinessException.class).isNotInstanceOf(AiServiceException.class)
                .hasMessageContaining("404");
    }
}
