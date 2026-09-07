package com.moovpark.moovparkbackend.services.payment;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.http.MediaType.APPLICATION_JSON;

class UsdVndMarketRateProviderTest {

    private static final String URL = "https://openexchangerates.test/latest.json";
    private static final BigDecimal FALLBACK = new BigDecimal("26000");
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-09-07T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void fetchesMarketRateAndCachesIt() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(once(), requestTo(URL + "?symbols=VND&prettyprint=0"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Token test-app-id"))
                .andRespond(withSuccess(
                        "{\"timestamp\":1788782400,\"base\":\"USD\",\"rates\":{\"VND\":26321.4}}",
                        APPLICATION_JSON));

        UsdVndMarketRateProvider provider = provider(http, true, "test-app-id", BigDecimal.ZERO);

        assertEquals(new BigDecimal("26321"), provider.currentRate());
        assertEquals(new BigDecimal("26321"), provider.currentRate());
        server.verify();
    }

    @Test
    void appliesConfiguredMarkup() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(once(), requestTo(URL + "?symbols=VND&prettyprint=0"))
                .andRespond(withSuccess(
                        "{\"timestamp\":1788782400,\"base\":\"USD\",\"rates\":{\"VND\":26000}}",
                        APPLICATION_JSON));

        UsdVndMarketRateProvider provider = provider(http, true, "test-app-id", new BigDecimal("1"));

        assertEquals(new BigDecimal("26260"), provider.currentRate());
        server.verify();
    }

    @Test
    void usesFallbackWithoutApiKey() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        UsdVndMarketRateProvider provider = provider(http, true, "", BigDecimal.ZERO);

        assertEquals(FALLBACK, provider.currentRate());
        server.verify();
    }

    @Test
    void rejectsOutOfRangeVendorResponseAndUsesFallback() {
        RestTemplate http = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
        server.expect(once(), requestTo(URL + "?symbols=VND&prettyprint=0"))
                .andRespond(withSuccess(
                        "{\"timestamp\":1788782400,\"base\":\"USD\",\"rates\":{\"VND\":26}}",
                        APPLICATION_JSON));
        UsdVndMarketRateProvider provider = provider(http, true, "test-app-id", BigDecimal.ZERO);

        assertEquals(FALLBACK, provider.currentRate());
        server.verify();
    }

    private UsdVndMarketRateProvider provider(RestTemplate http, boolean enabled,
                                               String appId, BigDecimal markup) {
        return new UsdVndMarketRateProvider(http, CLOCK, enabled, URL, appId, FALLBACK,
                Duration.ofHours(1), new BigDecimal("15000"), new BigDecimal("40000"), markup);
    }
}
