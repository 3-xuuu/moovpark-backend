package com.moovpark.moovparkbackend.integration.domain;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.Map;

/**
 * EdgeConfigClient — ghi map {@code custom-domain → slug} vao Vercel Edge Config.
 *
 * <p><b>WHY Edge Config (khong query BE tu middleware):</b> proxy.ts chay o Edge
 * runtime tren MOI request. Neu moi request goi BE de resolve host→slug = them
 * 1 RTT xuyen vung (~100ms) vao critical path cua moi visitor. Edge Config la
 * KV store doc ~0ms ngay tai edge → middleware tra cuu tuc thi, BE chi ghi khi
 * trang thai domain doi (hiem). Day la pattern multi-tenant domain chuan cua Vercel.</p>
 *
 * <p>Key Edge Config phai DNS-safe; Vercel chi cho [A-Za-z0-9_-]. Domain chua dau
 * cham → ta encode '.' thanh '__' lam key. Middleware decode nguoc khi tra cuu.</p>
 *
 * API: PATCH /v1/edge-config/{edgeConfigId}/items  body {"items":[{operation,key,value}]}
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EdgeConfigClient {

    private static final String API_BASE = "https://api.vercel.com";

    private final RestTemplate restTemplate;

    @Value("${app.vercel.api-token:}")
    private String apiToken;

    @Value("${app.vercel.edge-config-id:}")
    private String edgeConfigId;

    @Value("${app.vercel.team-id:}")
    private String teamId;

    public boolean isConfigured() {
        return !apiToken.isBlank() && !edgeConfigId.isBlank();
    }

    /**
     * Encode domain thanh key Edge Config hop le. '.' → '__'.
     * Phai KHOP voi ham decode trong proxy.ts.
     */
    public static String toKey(String domain) {
        return "domain__" + domain.replace(".", "__");
    }

    /** Upsert map domain→slug. Goi khi domain chuyen sang ACTIVE. */
    public void putDomainSlug(String domain, String slug) {
        patchItem("upsert", toKey(domain), slug);
    }

    /** Xoa map khi tenant huy ket noi domain. */
    public void deleteDomain(String domain) {
        patchItem("delete", toKey(domain), null);
    }

    private void patchItem(String operation, String key, String value) {
        if (!isConfigured()) {
            log.debug("Edge Config not configured — skip {} {}", operation, key);
            return;
        }
        String url = withScope(API_BASE + "/v1/edge-config/" + edgeConfigId + "/items");

        // value null cho 'delete'; 'upsert' kem value (slug).
        Map<String, Object> item = value == null
                ? Map.of("operation", operation, "key", key)
                : Map.of("operation", operation, "key", key, "value", value);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiToken);
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            restTemplate.exchange(url, HttpMethod.PATCH,
                    new HttpEntity<>(Map.of("items", List.of(item)), headers), Void.class);
            log.info("Edge Config: {} {} -> {}", operation, key, value);
        } catch (Exception ex) {
            // Khong throw: ghi Edge Config la side-effect. That bai → log + co the retry job sau.
            log.error("Edge Config {} {} failed: {}", operation, key, ex.getMessage());
        }
    }

    private String withScope(String url) {
        if (teamId.isBlank()) return url;
        return UriComponentsBuilder.fromHttpUrl(url).queryParam("teamId", teamId).toUriString();
    }
}
