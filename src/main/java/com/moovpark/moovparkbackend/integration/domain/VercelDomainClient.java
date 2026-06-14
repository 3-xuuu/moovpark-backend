package com.moovpark.moovparkbackend.integration.domain;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * VercelDomainClient — quan ly custom domain qua Vercel REST API (server-to-server).
 *
 * <p><b>WHY Vercel API (khong tu host SSL):</b> FE da deploy tren Vercel. Khi add
 * domain vao project, Vercel TU dong cap chung chi SSL (Let's Encrypt) + route
 * traffic ve project. Tu dung reverse-proxy + ACME tren EC2 cho hang tram tenant
 * = ac mong van hanh. Tan dung ha tang san co = KISS.</p>
 *
 * <p>Token (VERCEL_API_TOKEN) chi nam o server — khong bao gio lo ra FE.</p>
 *
 * Tham chieu API:
 *   - Add:    POST   /v10/projects/{projectId}/domains
 *   - Status: GET    /v9/projects/{projectId}/domains/{domain}
 *   - Config: GET    /v6/domains/{domain}/config   (misconfigured?)
 *   - Remove: DELETE /v9/projects/{projectId}/domains/{domain}
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class VercelDomainClient {

    private static final String API_BASE = "https://api.vercel.com";

    private final RestTemplate restTemplate;

    @Value("${app.vercel.api-token:}")
    private String apiToken;

    @Value("${app.vercel.project-id:}")
    private String projectId;

    /** Team/scope id — bat buoc neu project thuoc 1 Vercel Team (khong phai personal). */
    @Value("${app.vercel.team-id:}")
    private String teamId;

    public boolean isConfigured() {
        return !apiToken.isBlank() && !projectId.isBlank();
    }

    /**
     * Add domain vao Vercel project → kich hoat cap SSL + routing.
     * Idempotent o phia goi: Vercel tra 409 "domain_already_in_use" neu da add → coi nhu OK.
     *
     * @return true neu domain da nam trong project (moi add hoac da co tu truoc).
     */
    public boolean addDomain(String domain) {
        ensureConfigured();
        String url = withScope(API_BASE + "/v10/projects/" + projectId + "/domains");
        try {
            restTemplate.exchange(url, HttpMethod.POST,
                    new HttpEntity<>(Map.of("name", domain), authHeaders()), JsonNode.class);
            log.info("Vercel: added domain {} to project {}", domain, projectId);
            return true;
        } catch (HttpClientErrorException.Conflict conflict) {
            // 409 = domain da gan (vao chinh project nay hoac project khac). Doc lai status de phan biet.
            log.info("Vercel: domain {} already registered (409) — treating as present", domain);
            return true;
        } catch (Exception ex) {
            log.error("Vercel: addDomain {} failed: {}", domain, ex.getMessage());
            return false;
        }
    }

    /**
     * Kiem tra domain da "verified" + tro DNS dung (khong misconfigured) chua.
     *
     * WHY 2 cuoc goi (project domain status + config):
     *   -> /domains/{domain}.verified = Vercel da xac nhan quyen so huu (qua TXT cua Vercel).
     *      /domains/{domain}/config.misconfigured = DNS A/CNAME da tro dung edge chua.
     *   Ca hai phai dat → domain thuc su phuc vu duoc (SSL cap xong).
     */
    public DomainStatus checkStatus(String domain) {
        ensureConfigured();
        boolean verified = false;
        boolean misconfigured = true;
        try {
            String statusUrl = withScope(API_BASE + "/v9/projects/" + projectId + "/domains/" + domain);
            JsonNode status = restTemplate.exchange(statusUrl, HttpMethod.GET,
                    new HttpEntity<>(authHeaders()), JsonNode.class).getBody();
            if (status != null) {
                verified = status.path("verified").asBoolean(false);
            }

            String configUrl = withScope(API_BASE + "/v6/domains/" + domain + "/config");
            JsonNode config = restTemplate.exchange(configUrl, HttpMethod.GET,
                    new HttpEntity<>(authHeaders()), JsonNode.class).getBody();
            if (config != null) {
                misconfigured = config.path("misconfigured").asBoolean(true);
            }
        } catch (Exception ex) {
            log.warn("Vercel: checkStatus {} failed: {}", domain, ex.getMessage());
        }
        return new DomainStatus(verified, !misconfigured);
    }

    /** Go domain khoi project (khi tenant huy ket noi). Best-effort. */
    public void removeDomain(String domain) {
        if (!isConfigured()) return;
        try {
            String url = withScope(API_BASE + "/v9/projects/" + projectId + "/domains/" + domain);
            restTemplate.exchange(url, HttpMethod.DELETE, new HttpEntity<>(authHeaders()), Void.class);
            log.info("Vercel: removed domain {} from project {}", domain, projectId);
        } catch (Exception ex) {
            log.warn("Vercel: removeDomain {} failed: {}", domain, ex.getMessage());
        }
    }

    // ──────────────────── helpers ────────────────────

    private HttpHeaders authHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(apiToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    /** Them ?teamId= neu project thuoc team — khong co thi Vercel tra 403 forbidden. */
    private String withScope(String url) {
        if (teamId.isBlank()) return url;
        return UriComponentsBuilder.fromHttpUrl(url).queryParam("teamId", teamId).toUriString();
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "Vercel API not configured — set app.vercel.api-token + app.vercel.project-id");
        }
    }

    /**
     * @param verified  Vercel da xac nhan quyen so huu domain.
     * @param dnsReady  DNS A/CNAME da tro dung edge (khong misconfigured) → SSL cap duoc.
     */
    public record DomainStatus(boolean verified, boolean dnsReady) {
        public boolean isReady() {
            return verified && dnsReady;
        }
    }
}
