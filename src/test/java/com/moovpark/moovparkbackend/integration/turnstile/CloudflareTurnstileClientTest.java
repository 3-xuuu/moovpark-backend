package com.moovpark.moovparkbackend.integration.turnstile;

import com.moovpark.moovparkbackend.config.BotProtectionProperties;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CloudflareTurnstileClientTest {

    private HttpServer server;
    private HttpContext context;
    private final AtomicReference<String> body = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void postsSecretTokenAndIpAndParsesResult() {
        respond(200, """
                {"success":true,"action":"main_contact","hostname":"moovpark.com","error-codes":[]}
                """, 0);

        TurnstileClient.VerificationResult result = client(1000).verify("token-123", "203.0.113.7");

        assertTrue(result.success());
        assertEquals("main_contact", result.action());
        assertEquals("moovpark.com", result.hostname());
        String decoded = URLDecoder.decode(body.get(), StandardCharsets.UTF_8);
        assertTrue(decoded.contains("secret=test-secret"));
        assertTrue(decoded.contains("response=token-123"));
        assertTrue(decoded.contains("remoteip=203.0.113.7"));
    }

    @Test
    void parsesProviderRejectionCodes() {
        respond(200, """
                {"success":false,"error-codes":["timeout-or-duplicate"]}
                """, 0);

        TurnstileClient.VerificationResult result = client(1000).verify("old-token", null);

        assertFalse(result.success());
        assertEquals("timeout-or-duplicate", result.errorCodes().getFirst());
    }

    @Test
    void mapsHttpErrorWithoutLeakingTokenOrSecret() {
        respond(500, "provider exploded", 0);

        TurnstileProviderException error = assertThrows(TurnstileProviderException.class,
                () -> client(1000).verify("sensitive-token", "203.0.113.7"));

        assertFalse(error.getMessage().contains("sensitive-token"));
        assertFalse(error.getMessage().contains("test-secret"));
    }

    @Test
    void readTimeoutReturnsProviderErrorPromptly() {
        respond(200, "{\"success\":true}", 1000);
        long started = System.nanoTime();

        assertThrows(TurnstileProviderException.class, () -> client(100).verify("token", null));

        assertTrue((System.nanoTime() - started) / 1_000_000 < 800);
    }

    private CloudflareTurnstileClient client(long readTimeoutMs) {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/siteverify";
        return new CloudflareTurnstileClient(
                new BotProtectionProperties("ENFORCE", "test-secret", url, 1000, readTimeoutMs));
    }

    private void respond(int status, String response, long delayMs) {
        if (context != null) server.removeContext(context);
        context = server.createContext("/siteverify", exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (IOException clientTimedOut) {
                // Expected in timeout tests.
            } finally {
                exchange.close();
            }
        });
    }
}
