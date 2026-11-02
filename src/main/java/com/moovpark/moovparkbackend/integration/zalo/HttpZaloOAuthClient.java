package com.moovpark.moovparkbackend.integration.zalo;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.Instant;

/**
 * Làm mới token OA qua OAuth của Zalo.
 *
 * <p>CHƯA kiểm với Zalo thật: địa chỉ, tên tham số ({@code app_id}, {@code grant_type=refresh_token}, header {@code secret_key})
 * và dạng phản hồi ({@code access_token}, {@code refresh_token}, {@code expires_in} là chuỗi giây) lấy từ mã nguồn cộng đồng.
 * Mọi giá trị đều cấu hình được ({@code app.crm.zalo.*}) để chỉnh khi đối chiếu tài liệu chính thức.</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.crm.zalo.provider", havingValue = "zalo")
public class HttpZaloOAuthClient implements ZaloOAuthClient {

    private final RestClient client;
    private final String appId;
    private final String appSecret;
    private final long refreshValidDays;

    public HttpZaloOAuthClient(@Value("${app.crm.zalo.oauth-url:https://oauth.zaloapp.com/v4/oa/access_token}") String oauthUrl,
                               @Value("${app.crm.zalo.app-id:}") String appId,
                               @Value("${app.crm.zalo.app-secret:}") String appSecret,
                               @Value("${app.crm.zalo.refresh-valid-days:90}") long refreshValidDays,
                               @Value("${app.crm.zalo.connect-timeout-ms:5000}") long connectTimeoutMs,
                               @Value("${app.crm.zalo.read-timeout-ms:20000}") long readTimeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().baseUrl(oauthUrl).requestFactory(factory).build();
        this.appId = appId;
        this.appSecret = appSecret;
        this.refreshValidDays = refreshValidDays;
    }

    @Override
    public Tokens refresh(String refreshToken) {
        if (appId.isBlank() || appSecret.isBlank()) {
            throw new ZaloGatewayException("Thiếu app.crm.zalo.app-id hoặc app-secret", false);
        }
        var form = new LinkedMultiValueMap<String, String>();
        form.add("app_id", appId);
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        try {
            JsonNode body = client.post().header("secret_key", appSecret)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JsonNode.class);
            String access = body == null ? null : body.path("access_token").asText(null);
            String refresh = body == null ? null : body.path("refresh_token").asText(null);
            if (access == null || access.isBlank() || refresh == null || refresh.isBlank()) {
                // Zalo trả lỗi trong body (HTTP 200) khi refresh token sai: thử lại vô ích.
                throw new ZaloGatewayException("Zalo từ chối làm mới token", false);
            }
            long expiresIn = Long.parseLong(body.path("expires_in").asText("3600"));
            Instant now = Instant.now();
            return new Tokens(access, refresh, now.plusSeconds(expiresIn), now.plus(Duration.ofDays(refreshValidDays)));
        } catch (RestClientResponseException ex) {
            boolean retryable = ex.getStatusCode().value() == 429 || ex.getStatusCode().is5xxServerError();
            throw new ZaloGatewayException("Zalo OAuth HTTP " + ex.getStatusCode().value(), retryable, ex);
        } catch (ResourceAccessException ex) {
            throw new ZaloGatewayException("Không kết nối được Zalo OAuth", true, ex);
        } catch (RestClientException | NumberFormatException ex) {
            throw new ZaloGatewayException("Không đọc được phản hồi của Zalo OAuth", false, ex);
        }
    }
}
