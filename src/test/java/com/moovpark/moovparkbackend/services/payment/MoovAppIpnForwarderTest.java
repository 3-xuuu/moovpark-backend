package com.moovpark.moovparkbackend.services.payment;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Chuyển IPN VNPAY của đơn moov-app: nhận diện đúng mã đơn, giữ nguyên query đã ký, lỗi thì trả 99 để VNPAY gọi lại. */
class MoovAppIpnForwarderTest {

    private static final String MOOV_APP_REF = "0f8fad5bd9cb469fa16570867728950e";

    private HttpServer server;
    private final AtomicReference<String> receivedQuery = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String reply = "{\"RspCode\":\"00\",\"Message\":\"Confirm Success\"}";

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/public/payments/vnpay/ipn", exchange -> {
            receivedQuery.set(exchange.getRequestURI().getRawQuery());
            byte[] body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private MoovAppIpnForwarder forwarder() {
        return new MoovAppIpnForwarder("http://127.0.0.1:" + server.getAddress().getPort() + "/api/public/payments/vnpay/ipn", 2000);
    }

    @Test
    void onlyThirtyTwoLowercaseHexReferencesBelongToMoovApp() {
        MoovAppIpnForwarder f = forwarder();
        assertThat(f.handles(MOOV_APP_REF)).isTrue();
        assertThat(f.handles("SUB0000600f8fad5b")).isFalse();
        assertThat(f.handles("TWL000060a1b2c3d4")).isFalse();
        assertThat(f.handles(MOOV_APP_REF.toUpperCase())).isFalse();
        assertThat(f.handles(null)).isFalse();
    }

    @Test
    void anEmptyUrlTurnsForwardingOff() {
        assertThat(new MoovAppIpnForwarder("", 1000).handles(MOOV_APP_REF)).isFalse();
    }

    @Test
    void plainHttpToAnotherHostIsRefused() {
        assertThatThrownBy(() -> new MoovAppIpnForwarder("http://app.moovpark.com/api/public/payments/vnpay/ipn", 1000))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theSignedQueryIsForwardedUnchangedAndMoovAppsCodeIsRelayed() {
        String query = "vnp_Amount=21900000&vnp_OrderInfo=Nap+Kim+cuong%20300&vnp_TxnRef=" + MOOV_APP_REF + "&vnp_SecureHash=ab12";

        Map<String, String> result = forwarder().forward(query);

        assertThat(receivedQuery.get()).isEqualTo(query);
        assertThat(result).containsEntry("RspCode", "00").containsEntry("Message", "Confirm Success");
    }

    @Test
    void moovAppAnsweringWithItsOwnCodeIsRelayedAsIs() {
        reply = "{\"RspCode\":\"97\",\"Message\":\"Invalid signature\"}";

        assertThat(forwarder().forward("vnp_TxnRef=" + MOOV_APP_REF)).containsEntry("RspCode", "97");
    }

    @Test
    void aMoovAppErrorAnswers99SoVnpayRetries() {
        status = 500;
        reply = "oops";

        assertThat(forwarder().forward("vnp_TxnRef=" + MOOV_APP_REF)).isEqualTo(MoovAppIpnForwarder.FORWARD_FAILED);
    }

    @Test
    void moovAppDownAnswers99() {
        MoovAppIpnForwarder f = forwarder();
        server.stop(0);

        assertThat(f.forward("vnp_TxnRef=" + MOOV_APP_REF)).containsEntry("RspCode", "99");
    }
}
