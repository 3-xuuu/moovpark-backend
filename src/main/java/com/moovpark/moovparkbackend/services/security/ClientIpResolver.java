package com.moovpark.moovparkbackend.services.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Resolves the real client IP for rate limiting and bot verification.
 *
 * <p>Forwarding headers are client-controlled. They are honoured ONLY when the direct peer is a trusted
 * reverse proxy, and then the chain is read from the right: the first address that is not itself a
 * trusted proxy is the client. Taking the first {@code X-Forwarded-For} hop (the old behaviour) lets any
 * caller pick a fresh "IP" per request and walk around every per-IP limit.</p>
 *
 * <p>Deployment note: if a CDN (for example Cloudflare) sits in front of the reverse proxy, either add its
 * published ranges to {@code app.network.trusted-proxies} or set {@code app.network.client-ip-header}
 * (for example {@code CF-Connecting-IP}). Without that, every visitor resolves to the CDN edge address.</p>
 */
@Component
public class ClientIpResolver {

    private static final String DEFAULT_TRUSTED =
            "127.0.0.0/8,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16,fc00::/7";

    private final List<IpAddressMatcher> trusted;
    private final String clientIpHeader;

    public ClientIpResolver(
            @Value("${app.network.trusted-proxies:" + DEFAULT_TRUSTED + "}") String trustedProxies,
            @Value("${app.network.client-ip-header:}") String clientIpHeader) {
        this.trusted = Arrays.stream(trustedProxies.split(","))
                .map(String::trim)
                .filter(cidr -> !cidr.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();
        this.clientIpHeader = clientIpHeader == null ? "" : clientIpHeader.trim();
    }

    public String resolve(HttpServletRequest http) {
        String peer = http.getRemoteAddr();
        if (peer == null || !isTrusted(peer)) return peer;

        if (!clientIpHeader.isEmpty()) {
            String configured = http.getHeader(clientIpHeader);
            if (configured != null && !configured.isBlank()) return configured.trim();
        }

        String forwarded = http.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) return peer;
        String[] hops = forwarded.split(",");
        for (int i = hops.length - 1; i >= 0; i--) {
            String hop = hops[i].trim();
            if (!hop.isEmpty() && !isTrusted(hop)) return hop;
        }
        // Every hop is a trusted proxy: the oldest one is the closest thing to a client we have.
        return hops[0].trim();
    }

    /** Trình duyệt của khách, cắt vừa cột 255 ký tự: chuỗi dài (trình duyệt trong app) không được làm hỏng việc ký. */
    public static String userAgent(HttpServletRequest http) {
        String value = http.getHeader("User-Agent");
        return value == null || value.length() <= 255 ? value : value.substring(0, 255);
    }

    private boolean isTrusted(String address) {
        for (IpAddressMatcher matcher : trusted) {
            try {
                if (matcher.matches(address)) return true;
            } catch (IllegalArgumentException notAnIpLiteral) {
                return false;
            }
        }
        return false;
    }
}
