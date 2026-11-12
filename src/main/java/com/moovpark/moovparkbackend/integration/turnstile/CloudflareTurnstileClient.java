package com.moovpark.moovparkbackend.integration.turnstile;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.moovpark.moovparkbackend.config.BotProtectionProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.List;

/** HTTP client for Cloudflare Turnstile Siteverify. */
@Component
public class CloudflareTurnstileClient implements TurnstileClient {

    private final RestClient client;
    private final String secretKey;

    public CloudflareTurnstileClient(BotProtectionProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(properties.connectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMs()));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.secretKey = properties.secretKey();
        this.verifyUrl = properties.verifyUrl();
    }

    private final String verifyUrl;

    @Override
    public VerificationResult verify(String token, String remoteIp) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("secret", secretKey);
        form.add("response", token);
        if (remoteIp != null && !remoteIp.isBlank()) form.add("remoteip", remoteIp);

        try {
            SiteverifyResponse response = client.post()
                    .uri(verifyUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(SiteverifyResponse.class);
            if (response == null) {
                throw new TurnstileProviderException("Turnstile returned an empty response.");
            }
            return new VerificationResult(response.success(), response.action(), response.hostname(), response.errorCodes());
        } catch (TurnstileProviderException ex) {
            throw ex;
        } catch (ResourceAccessException ex) {
            throw new TurnstileProviderException("Turnstile is unavailable.", ex);
        } catch (RestClientException ex) {
            throw new TurnstileProviderException("Turnstile returned an invalid response.", ex);
        }
    }

    private record SiteverifyResponse(
            boolean success,
            String action,
            String hostname,
            @JsonProperty("error-codes") List<String> errorCodes) {
    }
}
