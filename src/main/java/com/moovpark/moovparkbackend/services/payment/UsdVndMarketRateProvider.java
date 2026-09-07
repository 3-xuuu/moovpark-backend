package com.moovpark.moovparkbackend.services.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestOperations;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Supplies the USD/VND rate used to settle international subscriptions through VNPAY.
 * The provider caches successful market quotes and always has a configured fallback, so
 * an FX vendor outage cannot make checkout unavailable.
 */
@Component
@Slf4j
public class UsdVndMarketRateProvider {

    private static final String TARGET_CURRENCY = "VND";
    private static final Duration FAILURE_RETRY_DELAY = Duration.ofMinutes(5);

    private final RestOperations http;
    private final Clock clock;
    private final boolean enabled;
    private final String apiUrl;
    private final String appId;
    private final BigDecimal fallbackRate;
    private final Duration cacheTtl;
    private final BigDecimal minValidRate;
    private final BigDecimal maxValidRate;
    private final BigDecimal markupPercent;

    private volatile RateSnapshot lastGood;
    private volatile Instant retryAfter = Instant.EPOCH;

    /**
     * WHY cần @Autowired tường minh dù đây là constructor public duy nhất?
     * -> Class có HAI constructor (cái dưới là bản nhận sẵn dependency, dùng cho test).
     *    Spring chỉ tự chọn khi class có ĐÚNG MỘT constructor; có từ hai trở lên mà
     *    không cái nào đánh dấu thì nó quay về tìm constructor rỗng và chết ngay lúc
     *    khởi động với "No default constructor found" — app không boot được, không
     *    phải lỗi runtime lẻ tẻ.
     */
    @Autowired
    public UsdVndMarketRateProvider(
            @Value("${app.pricing.market-rate.enabled:true}") boolean enabled,
            @Value("${app.pricing.market-rate.api-url:https://openexchangerates.org/api/latest.json}") String apiUrl,
            @Value("${app.pricing.market-rate.app-id:}") String appId,
            @Value("${app.pricing.usd-to-vnd-rate:26000}") BigDecimal fallbackRate,
            @Value("${app.pricing.market-rate.cache-seconds:3600}") long cacheSeconds,
            @Value("${app.pricing.market-rate.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${app.pricing.market-rate.read-timeout-ms:3000}") int readTimeoutMs,
            @Value("${app.pricing.market-rate.min-valid-rate:15000}") BigDecimal minValidRate,
            @Value("${app.pricing.market-rate.max-valid-rate:40000}") BigDecimal maxValidRate,
            @Value("${app.pricing.market-rate.markup-percent:0}") BigDecimal markupPercent) {
        this(createHttpClient(connectTimeoutMs, readTimeoutMs), Clock.systemUTC(), enabled,
                apiUrl, appId, fallbackRate, Duration.ofSeconds(cacheSeconds), minValidRate,
                maxValidRate, markupPercent);
    }

    UsdVndMarketRateProvider(RestOperations http, Clock clock, boolean enabled,
                             String apiUrl, String appId, BigDecimal fallbackRate,
                             Duration cacheTtl, BigDecimal minValidRate,
                             BigDecimal maxValidRate, BigDecimal markupPercent) {
        this.http = http;
        this.clock = clock;
        this.enabled = enabled;
        this.apiUrl = apiUrl;
        this.appId = appId;
        this.fallbackRate = requirePositive(fallbackRate, "fallback USD/VND rate");
        this.cacheTtl = cacheTtl.isNegative() || cacheTtl.isZero() ? Duration.ofHours(1) : cacheTtl;
        this.minValidRate = minValidRate;
        this.maxValidRate = maxValidRate;
        this.markupPercent = markupPercent == null ? BigDecimal.ZERO : markupPercent;
    }

    /** Returns the cached market rate, refreshing it when expired. */
    public BigDecimal currentRate() {
        if (!enabled || appId == null || appId.isBlank()) {
            return fallbackRate;
        }

        Instant now = clock.instant();
        RateSnapshot snapshot = lastGood;
        if (snapshot != null && now.isBefore(snapshot.fetchedAt().plus(cacheTtl))) {
            return snapshot.rate();
        }
        if (now.isBefore(retryAfter)) {
            return snapshot != null ? snapshot.rate() : fallbackRate;
        }

        synchronized (this) {
            now = clock.instant();
            snapshot = lastGood;
            if (snapshot != null && now.isBefore(snapshot.fetchedAt().plus(cacheTtl))) {
                return snapshot.rate();
            }
            if (now.isBefore(retryAfter)) {
                return snapshot != null ? snapshot.rate() : fallbackRate;
            }
            return refresh(now, snapshot);
        }
    }

    /** Warms and refreshes the cache even when no checkout is happening. */
    @Scheduled(
            fixedDelayString = "${app.pricing.market-rate.refresh-interval-ms:3600000}",
            initialDelayString = "${app.pricing.market-rate.initial-delay-ms:5000}")
    public void scheduledRefresh() {
        currentRate();
    }

    private BigDecimal refresh(Instant now, RateSnapshot previous) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set(HttpHeaders.AUTHORIZATION, "Token " + appId);
            HttpEntity<Void> request = new HttpEntity<>(headers);
            String url = apiUrl + (apiUrl.contains("?") ? "&" : "?") + "symbols=VND&prettyprint=0";
            ResponseEntity<LatestRatesResponse> response = http.exchange(
                    url, HttpMethod.GET, request, LatestRatesResponse.class);

            LatestRatesResponse body = response.getBody();
            BigDecimal marketRate = body == null || body.rates() == null
                    ? null : body.rates().get(TARGET_CURRENCY);
            validateMarketRate(marketRate);

            BigDecimal appliedRate = marketRate
                    .multiply(BigDecimal.ONE.add(markupPercent.movePointLeft(2)))
                    .setScale(0, RoundingMode.HALF_UP);
            lastGood = new RateSnapshot(appliedRate, now);
            retryAfter = now.plus(cacheTtl);
            log.info("Updated USD/VND settlement rate: market={}, markup={}%, applied={}",
                    marketRate, markupPercent, appliedRate);
            return appliedRate;
        } catch (Exception ex) {
            retryAfter = now.plus(FAILURE_RETRY_DELAY);
            BigDecimal safeRate = previous != null ? previous.rate() : fallbackRate;
            log.warn("Cannot refresh USD/VND market rate; using {} until retry: {}",
                    safeRate, ex.getMessage());
            return safeRate;
        }
    }

    private void validateMarketRate(BigDecimal rate) {
        if (rate == null || rate.compareTo(minValidRate) < 0 || rate.compareTo(maxValidRate) > 0) {
            throw new IllegalStateException("Invalid USD/VND market rate: " + rate);
        }
    }

    private static BigDecimal requirePositive(BigDecimal value, String name) {
        if (value == null || value.signum() <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }

    private static RestTemplate createHttpClient(int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return new RestTemplate(factory);
    }

    record LatestRatesResponse(long timestamp, String base, Map<String, BigDecimal> rates) {}

    private record RateSnapshot(BigDecimal rate, Instant fetchedAt) {}
}
