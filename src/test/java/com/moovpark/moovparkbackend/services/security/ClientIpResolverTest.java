package com.moovpark.moovparkbackend.services.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver("10.0.0.0/8,127.0.0.1/32", "");

    @Test
    void ignoresForwardedHeaderFromUntrustedPeer() {
        var request = request("203.0.113.9", "1.2.3.4");

        assertEquals("203.0.113.9", resolver.resolve(request));
    }

    @Test
    void usesForwardedClientBehindTrustedProxy() {
        var request = request("10.0.0.5", "198.51.100.7");

        assertEquals("198.51.100.7", resolver.resolve(request));
    }

    @Test
    void spoofedLeftmostHopCannotChooseTheClientAddress() {
        // Attacker prepends 1.2.3.4; the proxy appends the real peer 198.51.100.7.
        var request = request("10.0.0.5", "1.2.3.4, 198.51.100.7");

        assertEquals("198.51.100.7", resolver.resolve(request));
    }

    @Test
    void skipsTrustedProxiesInTheChain() {
        var request = request("10.0.0.5", "198.51.100.7, 10.0.0.9");

        assertEquals("198.51.100.7", resolver.resolve(request));
    }

    @Test
    void fallsBackToPeerWithoutForwardedHeader() {
        assertEquals("10.0.0.5", resolver.resolve(request("10.0.0.5", null)));
    }

    @Test
    void configuredHeaderWinsBehindTrustedProxy() {
        var withHeader = new ClientIpResolver("10.0.0.0/8", "CF-Connecting-IP");
        var request = request("10.0.0.5", "203.0.113.1");
        request.addHeader("CF-Connecting-IP", "198.51.100.7");

        assertEquals("198.51.100.7", withHeader.resolve(request));
    }

    @Test
    void configuredHeaderIsIgnoredFromUntrustedPeer() {
        var withHeader = new ClientIpResolver("10.0.0.0/8", "CF-Connecting-IP");
        var request = request("203.0.113.9", null);
        request.addHeader("CF-Connecting-IP", "1.2.3.4");

        assertEquals("203.0.113.9", withHeader.resolve(request));
    }

    private static MockHttpServletRequest request(String peer, String forwardedFor) {
        var request = new MockHttpServletRequest();
        request.setRemoteAddr(peer);
        if (forwardedFor != null) request.addHeader("X-Forwarded-For", forwardedFor);
        return request;
    }
}
