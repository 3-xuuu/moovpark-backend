package com.moovpark.moovparkbackend.integration.linkedin;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Gọi endpoint lấy lead LinkedIn theo URL mẫu cấu hình.
 *
 * <p>LinkedIn đổi host/phiên bản API theo chương trình duyệt; vì vậy URL không hard-code. Mẫu mặc định là REST leadForms;
 * nếu tài khoản được cấp endpoint khác thì đổi `APP_CRM_LINKEDIN_LEAD_URL`. Các trường lead được service đọc linh hoạt
 * (root/response/answers), nên payload thật chỉ cần chứa email và các trường tên/SĐT/trung tâm.</p>
 */
@Slf4j
@Component
public class HttpLinkedInGateway implements LinkedInGateway {

    private final RestClient client;
    private final String token;
    private final String leadUrlTemplate;
    private final String apiVersion;

    public HttpLinkedInGateway(@Value("${app.crm.linkedin.access-token:}") String token,
                               @Value("${app.crm.linkedin.lead-url-template:}") String leadUrlTemplate,
                               @Value("${app.crm.linkedin.api-version:202601}") String apiVersion,
                               @Value("${app.crm.linkedin.connect-timeout-ms:5000}") long connectTimeoutMs,
                               @Value("${app.crm.linkedin.read-timeout-ms:20000}") long readTimeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.token = token == null ? "" : token.trim();
        this.leadUrlTemplate = leadUrlTemplate == null ? "" : leadUrlTemplate.trim();
        this.apiVersion = apiVersion;
    }

    public boolean configured() {
        return !token.isBlank() && !leadUrlTemplate.isBlank();
    }

    @Override
    public JsonNode fetchLead(String leadId, String formId) {
        if (!configured()) {
            throw new LinkedInGatewayException("Chưa cấu hình LinkedIn access token hoặc URL lấy lead", false);
        }
        String url = leadUrlTemplate
                .replace("{leadId}", UriUtils.encodePathSegment(leadId, StandardCharsets.UTF_8))
                .replace("{formId}", UriUtils.encodePathSegment(formId == null ? "" : formId, StandardCharsets.UTF_8));
        try {
            return client.get().uri(url)
                    .header("Authorization", "Bearer " + token)
                    .header("LinkedIn-Version", apiVersion)
                    .header("X-Restli-Protocol-Version", "2.0.0")
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() == 429 || ex.getStatusCode().is5xxServerError();
            log.warn("[CRM-LINKEDIN] lấy lead lỗi HTTP {}", ex.getStatusCode().value());
            throw new LinkedInGatewayException("LinkedIn trả HTTP " + ex.getStatusCode().value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            throw new LinkedInGatewayException("Không kết nối được LinkedIn", true, ex);
        } catch (RestClientException ex) {
            throw new LinkedInGatewayException("Không đọc được phản hồi LinkedIn", true, ex);
        }
    }
}
