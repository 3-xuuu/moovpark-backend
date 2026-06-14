package com.moovpark.moovparkbackend.integration.domain;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * DnsTxtVerifier — kiem tra quyen so huu domain bang cach doc TXT record.
 *
 * <p><b>WHY DNS-over-HTTPS (Google DoH) thay vi JNDI/InitialDirContext:</b></p>
 * <ul>
 *   <li>JNDI DNS phu thuoc resolver cua may chu (EC2) → ket qua khac nhau giua
 *       cac môi truong, kho test, de dinh DNS cache cu cua OS.</li>
 *   <li>DoH (https://dns.google/resolve) tra JSON on dinh, vuot firewall outbound
 *       HTTP-only, va bypass cache local → doc duoc record vua tao gan nhu tuc thi.</li>
 *   <li>Tai dung {@link RestTemplate} bean san co — khong them dependency JNDI.</li>
 * </ul>
 *
 * <p>User dat record: {@code TXT _moovpark-verify.<domain> = <token>}. Ta query
 * dung host con do va so khop token (sau khi boc dau ngoac kep cua TXT).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DnsTxtVerifier {

    /** Prefix host con cho TXT record — phai khop voi huong dan hien o admin UI. */
    public static final String VERIFY_HOST_PREFIX = "_moovpark-verify";

    private static final String DOH_RESOLVE_URL = "https://dns.google/resolve";

    private final RestTemplate restTemplate;

    /**
     * @return true neu ton tai TXT record {@code _moovpark-verify.<domain>} chua dung token.
     *
     * WHY khong throw khi loi mang:
     *   -> Verify la thao tac user chu dong bam lai. Loi tam thoi (DoH 5xx, timeout)
     *      tra false → UI hien "chua tim thay record, thu lai" — an toan hon throw 500.
     */
    public boolean hasTxtRecord(String domain, String expectedToken) {
        if (domain == null || expectedToken == null || expectedToken.isBlank()) {
            return false;
        }

        String queryName = VERIFY_HOST_PREFIX + "." + domain;
        String url = UriComponentsBuilder.fromHttpUrl(DOH_RESOLVE_URL)
                .queryParam("name", queryName)
                .queryParam("type", "TXT")
                .toUriString();

        try {
            JsonNode body = restTemplate.getForObject(url, JsonNode.class);
            if (body == null) return false;

            JsonNode answers = body.get("Answer");
            if (answers == null || !answers.isArray()) {
                log.debug("No TXT answer for {}", queryName);
                return false;
            }

            for (JsonNode answer : answers) {
                // TXT data trong DoH boc dau ngoac kep: "\"abc123\"" → strip truoc khi so.
                String data = answer.path("data").asText("").replace("\"", "").trim();
                if (expectedToken.equals(data)) {
                    return true;
                }
            }
            return false;
        } catch (Exception ex) {
            log.warn("DoH TXT lookup failed for {}: {}", queryName, ex.getMessage());
            return false;
        }
    }
}
