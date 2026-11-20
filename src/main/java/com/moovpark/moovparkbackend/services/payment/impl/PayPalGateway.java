package com.moovpark.moovparkbackend.services.payment.impl;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moovpark.moovparkbackend.exceptions.BusinessException;
import com.moovpark.moovparkbackend.services.payment.PaymentGateway;
import com.moovpark.moovparkbackend.services.payment.PaymentProvider;
import com.moovpark.moovparkbackend.services.payment.TransactionQueryable;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitRequest;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentInitResult;
import com.moovpark.moovparkbackend.services.payment.dto.PaymentVerification;
import com.moovpark.moovparkbackend.utils.CurrencyResolver;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * PayPalGateway — Orders API v2 (intent CAPTURE), dùng cho subscription của partner
 * QUỐC TẾ. Thu thẳng bằng USD, KHÔNG quy đổi sang VND như khi còn đi VNPAY.
 *
 * <h3>Luồng 1 đơn</h3>
 * <ol>
 *   <li>{@link #createCheckout}: tạo PayPal order, trả link "approve" cho FE redirect.
 *       custom_id = orderId nội bộ để mọi callback/webhook tra ngược được.</li>
 *   <li>Khách đăng nhập PayPal (hoặc trả bằng thẻ) và bấm đồng ý. PayPal redirect về
 *       return_url kèm {@code token=<paypalOrderId>}.</li>
 *   <li>FE gọi {@code /api/payments/callback/paypal}, hoặc webhook
 *       CHECKOUT.ORDER.APPROVED tới trước — cả hai đều vào {@link #verifyCallback}, nơi
 *       gateway CAPTURE order (lúc này tiền mới thật sự bị trừ).</li>
 * </ol>
 *
 * <h3>WHY capture nằm trong verifyCallback?</h3>
 * Với PayPal, "khách đã đồng ý" (APPROVED) CHƯA phải "đã có tiền". Merchant phải tự
 * gọi capture. Đặt capture ở đây thì FE callback, webhook và job đối soát đều đi chung
 * một đường — khách đóng trình duyệt ngay sau khi approve thì webhook hoặc job vẫn
 * capture được, không bỏ rơi đơn đã đồng ý trả.
 *
 * <h3>WHY không sợ capture 2 lần khi FE callback và webhook tới cùng lúc?</h3>
 * Header {@code PayPal-Request-Id} cố định theo PayPal order id → PayPal coi lần gọi
 * thứ hai là retry và trả lại đúng kết quả lần đầu. Nếu vẫn lọt ORDER_ALREADY_CAPTURED
 * thì đọc lại order và đi tiếp như thường.
 *
 * <h3>WHY không dùng SDK PayPal?</h3>
 * Chỉ cần 4 endpoint (token, create, get, capture) + verify webhook. Gọi REST trực tiếp
 * đỡ kéo thêm dependency lớn mà vẫn đọc được toàn bộ luồng ngay trong file này.
 */
@Component
@Slf4j
public class PayPalGateway implements PaymentGateway, TransactionQueryable {

    public static final String KEY_TOKEN = "token";

    private static final String SANDBOX_BASE_URL = "https://api-m.sandbox.paypal.com";
    private static final String LIVE_BASE_URL = "https://api-m.paypal.com";

    /**
     * Currency PayPal thu trực tiếp cho subscription. Gói quốc tế hiện chỉ niêm yết USD
     * (xem CurrencyResolver.resolveSubscriptionCurrency); EUR/SGD giữ sẵn cho hoá đơn cũ.
     */
    private static final Set<String> SUPPORTED_CURRENCIES = Set.of("USD", "EUR", "SGD");

    /** Giới hạn của PayPal cho purchase_units[].description / custom_id / invoice_id. */
    private static final int MAX_DESCRIPTION = 127;

    /**
     * PayPal order id chỉ gồm chữ + số (vd "5O190127TN364715T"). Token đến từ URL công
     * khai, nên chặn mọi ký tự khác TRƯỚC khi ghép vào đường dẫn API — tránh token kiểu
     * "../../v1/..." biến lệnh GET order thành lệnh gọi endpoint khác bằng token của ta.
     */
    private static final Pattern ORDER_ID_PATTERN = Pattern.compile("[A-Za-z0-9-]{1,64}");

    /** Cred bị PayPal từ chối → ngừng nhận checkout MỚI trong khoảng này, rồi thử lại. */
    private static final Duration CREDENTIAL_REJECT_BACKOFF = Duration.ofMinutes(10);

    private final boolean enabled;
    private final String clientId;
    private final String clientSecret;
    private final String webhookId;
    private final String returnUrl;
    private final String cancelUrl;
    private final String baseUrl;
    private final ObjectMapper objectMapper;
    private final RestClient http;

    private volatile String accessToken;
    private volatile Instant accessTokenExpiresAt = Instant.EPOCH;
    private volatile Instant credentialsRejectedUntil = Instant.EPOCH;

    /**
     * WHY @Autowired tường minh? Class có 2 constructor (cái dưới nhận sẵn RestClient.Builder
     * cho test). Spring chỉ tự chọn khi có đúng 1 constructor — xem UsdVndMarketRateProvider.
     */
    @Autowired
    public PayPalGateway(
            @Value("${app.paypal.enabled:true}") boolean enabled,
            @Value("${app.paypal.mode:sandbox}") String mode,
            @Value("${app.paypal.client-id:}") String clientId,
            @Value("${app.paypal.client-secret:}") String clientSecret,
            @Value("${app.paypal.webhook-id:}") String webhookId,
            @Value("${app.paypal.return-url:}") String returnUrl,
            @Value("${app.paypal.cancel-url:}") String cancelUrl,
            ObjectMapper objectMapper) {
        this(enabled, mode, clientId, clientSecret, webhookId, returnUrl, cancelUrl, objectMapper,
                RestClient.builder().requestFactory(defaultRequestFactory()));
    }

    PayPalGateway(boolean enabled, String mode, String clientId, String clientSecret, String webhookId,
                  String returnUrl, String cancelUrl, ObjectMapper objectMapper, RestClient.Builder httpBuilder) {
        this.enabled = enabled;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.webhookId = webhookId;
        this.returnUrl = returnUrl;
        this.cancelUrl = cancelUrl;
        // WHY suy base URL từ mode thay vì cho set URL tự do? Sandbox và live dùng
        // credential khác nhau; cấu hình lệch (key live + URL sandbox) chỉ báo 401 khó
        // hiểu. Một biến mode duy nhất thì không thể lệch.
        this.baseUrl = "live".equalsIgnoreCase(mode) ? LIVE_BASE_URL : SANDBOX_BASE_URL;
        this.objectMapper = objectMapper;
        this.http = httpBuilder.baseUrl(baseUrl).build();

        if (!isConfigured()) {
            log.warn("PayPal gateway disabled or missing credentials — international checkout falls back to VNPAY");
        } else if ("live".equalsIgnoreCase(mode)) {
            log.info("PayPal gateway ready: mode=live");
        } else {
            // Sandbox trên production = khách trả bằng tài khoản PayPal giả mà gói vẫn
            // được nâng thật. Log ERROR để không thể lướt qua trong log khởi động.
            log.error("PayPal gateway running in SANDBOX mode — payments are NOT real money. "
                    + "Set APP_PAYPAL_MODE=live (with live credentials) on production.");
        }
    }

    @Override
    public PaymentProvider provider() {
        return PaymentProvider.PAYPAL;
    }

    @Override
    public boolean acceptsCurrency(String currency) {
        return currency != null && SUPPORTED_CURRENCIES.contains(currency.toUpperCase());
    }

    /**
     * Dùng để quyết định có ĐỊNH TUYẾN checkout mới sang PayPal không.
     *
     * <p>Ngoài đủ cấu hình còn phải chưa bị PayPal từ chối cred gần đây: cred sai/hết hạn
     * thì khách quốc tế rơi về VNPAY (quy đổi VND) thay vì bấm thanh toán rồi ăn lỗi.</p>
     */
    @Override
    public boolean isAvailable() {
        return isConfigured() && !Instant.now().isBefore(credentialsRejectedUntil);
    }

    /**
     * Đủ cấu hình để GỌI API. Callback/webhook/đối soát của đơn PayPal đã tạo chỉ cần
     * điều kiện này — không được chặn chúng chỉ vì cred vừa lỗi tạm thời.
     */
    private boolean isConfigured() {
        return enabled && notBlank(clientId) && notBlank(clientSecret)
                && notBlank(returnUrl) && notBlank(cancelUrl);
    }

    /**
     * Kiểm cred định kỳ (lấy token, dùng cache nếu còn hạn) để {@link #isAvailable()} biết
     * sớm cred sai ngay sau khi khởi động, trước khi có khách nào bấm thanh toán.
     */
    @Scheduled(initialDelayString = "${app.paypal.probe-initial-delay-ms:15000}",
            fixedDelayString = "${app.paypal.probe-interval-ms:600000}")
    public void probeCredentials() {
        if (!isConfigured()) return;
        try {
            accessToken();
        } catch (Exception ex) {
            log.warn("PayPal credential probe failed: {}", ex.getMessage());
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // CREATE CHECKOUT
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    public PaymentInitResult createCheckout(PaymentInitRequest req) {
        ensureConfigured();
        if (req.amount() <= 0) {
            throw new BusinessException("Amount must be > 0");
        }
        if (!acceptsCurrency(req.currency())) {
            throw new BusinessException("PayPal does not support currency: " + req.currency());
        }
        String currency = req.currency().toUpperCase();

        Map<String, Object> amount = Map.of(
                "currency_code", currency,
                "value", toPayPalValue(req.amount(), currency));

        Map<String, Object> purchaseUnit = new LinkedHashMap<>();
        purchaseUnit.put("reference_id", req.orderId());
        purchaseUnit.put("custom_id", req.orderId());
        // invoice_id hiện trên biên lai PayPal của khách + chặn trùng phía PayPal.
        purchaseUnit.put("invoice_id", req.orderId());
        purchaseUnit.put("description", truncate(
                notBlank(req.description()) ? req.description() : "MoovPark order " + req.orderId(),
                MAX_DESCRIPTION));
        purchaseUnit.put("amount", amount);

        Map<String, Object> experience = new LinkedHashMap<>();
        experience.put("brand_name", "MoovPark");
        experience.put("shipping_preference", "NO_SHIPPING");
        experience.put("user_action", "PAY_NOW");
        // URL quay về riêng của site khác MoovOS (Talent Lite) ưu tiên hơn URL cấu hình.
        experience.put("return_url", withProviderTag(notBlank(req.returnUrl()) ? req.returnUrl() : returnUrl));
        experience.put("cancel_url", withProviderTag(notBlank(req.cancelUrl()) ? req.cancelUrl() : cancelUrl));

        Map<String, Object> body = Map.of(
                "intent", "CAPTURE",
                "purchase_units", java.util.List.of(purchaseUnit),
                "payment_source", Map.of("paypal", Map.of("experience_context", experience)));

        try {
            JsonNode order = http.post()
                    .uri("/v2/checkout/orders")
                    .headers(h -> authHeaders(h, "create-" + req.orderId()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);

            String paypalOrderId = order == null ? null : order.path("id").asText(null);
            String approveUrl = findLink(order, "payer-action");
            if (approveUrl == null) approveUrl = findLink(order, "approve");
            if (paypalOrderId == null || approveUrl == null) {
                throw new BusinessException("PayPal did not return an approval link");
            }

            log.info("PayPal checkout: orderId={}, paypalOrderId={}, amount={} {}",
                    req.orderId(), paypalOrderId, req.amount(), currency);
            return PaymentInitResult.of(PaymentProvider.PAYPAL, approveUrl, paypalOrderId);
        } catch (RestClientResponseException ex) {
            onApiError(ex);
            log.error("PayPal checkout creation failed: orderId={}, status={}, body={}",
                    req.orderId(), ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new BusinessException("Could not create the PayPal checkout. Please try again.");
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("PayPal checkout creation failed: orderId={}", req.orderId(), ex);
            throw new BusinessException("Could not create the PayPal checkout. Please try again.");
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // VERIFY CALLBACK (FE return + webhook)
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * @param rawParams {@code token} = PayPal order id (PayPal tự gắn vào return_url;
     *                  webhook controller cũng đưa order id vào cùng key này).
     */
    @Override
    public PaymentVerification verifyCallback(Map<String, String> rawParams) {
        String paypalOrderId = rawParams == null ? null : rawParams.get(KEY_TOKEN);
        if (paypalOrderId == null || paypalOrderId.isBlank()) {
            return PaymentVerification.invalid("Missing PayPal order token");
        }
        if (!ORDER_ID_PATTERN.matcher(paypalOrderId).matches()) {
            return PaymentVerification.invalid("Malformed PayPal order token");
        }
        // Không throw (khác createCheckout): callback/webhook phải nhận kết quả INVALID
        // = giữ nguyên invoice, giống VNPAY/Stripe.
        if (!isConfigured()) {
            return PaymentVerification.invalid("PayPal is not configured");
        }
        return settle(paypalOrderId);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // QUERY TRANSACTION — job đối soát khi FE callback + webhook đều miss
    // ──────────────────────────────────────────────────────────────────────────
    @Override
    public PaymentVerification queryTransaction(String orderId, LocalDateTime originalTxnDate, String clientIp,
                                                  String providerOrderRef) {
        if (providerOrderRef == null || providerOrderRef.isBlank()
                || !ORDER_ID_PATTERN.matcher(providerOrderRef).matches()) {
            return PaymentVerification.invalid("Reconcile PayPal: missing PayPal order id for orderId=" + orderId);
        }
        if (!isConfigured()) {
            return PaymentVerification.invalid("PayPal is not configured");
        }
        return settle(providerOrderRef);
    }

    /**
     * Đọc order, capture nếu khách đã approve, rồi map kết quả.
     *
     * <p>Mọi lỗi mạng/API trả INVALID = giữ nguyên invoice PENDING, để lần callback,
     * webhook hoặc đối soát sau xử lý — cùng nguyên tắc với Stripe/VNPAY.</p>
     */
    private PaymentVerification settle(String paypalOrderId) {
        try {
            JsonNode order = getOrder(paypalOrderId);
            if ("APPROVED".equals(order.path("status").asText())) {
                order = capture(paypalOrderId);
            }
            return resolveOutcome(order);
        } catch (RestClientResponseException ex) {
            onApiError(ex);
            log.error("PayPal settle failed: paypalOrderId={}, status={}, body={}",
                    paypalOrderId, ex.getStatusCode(), ex.getResponseBodyAsString());
            return PaymentVerification.invalid("PayPal API error: " + ex.getStatusCode().value());
        } catch (Exception ex) {
            log.error("PayPal settle failed: paypalOrderId={}", paypalOrderId, ex);
            return PaymentVerification.invalid("PayPal API error: " + ex.getMessage());
        }
    }

    /**
     * Map order PayPal → PaymentVerification. Package-private để test dựng JSON trực tiếp.
     *
     * <p><b>WHY CREATED/APPROVED/PAYER_ACTION_REQUIRED trả INVALID chứ không FAILED?</b>
     * Khách có thể còn đang ở trang PayPal hoặc quay lại link cũ trả tiếp. FAILED là
     * trạng thái cuối; khoá FAILED rồi khách trả thật thì tiền đã trừ mà gói không lên
     * (đúng bug từng gặp với Stripe — xem StripeGateway.resolveOutcome).</p>
     */
    PaymentVerification resolveOutcome(JsonNode order) {
        JsonNode unit = order.path("purchase_units").path(0);
        String orderId = unit.path("custom_id").asText(null);
        if (orderId == null) orderId = unit.path("reference_id").asText(null);
        if (orderId == null) {
            return PaymentVerification.invalid("No orderId (custom_id) in PayPal order " + order.path("id").asText());
        }

        String status = order.path("status").asText();
        switch (status) {
            case "COMPLETED" -> {
                JsonNode capture = unit.path("payments").path("captures").path(0);
                String captureStatus = capture.path("status").asText();
                if ("COMPLETED".equals(captureStatus)) {
                    String currency = capture.path("amount").path("currency_code").asText();
                    // verifyAmount chỉ so con số → tiền tệ phải khớp đúng tiền tệ của order
                    // ta đã tạo, nếu không 9900 JPY cũng "bằng" $99.00.
                    String orderCurrency = unit.path("amount").path("currency_code").asText(currency);
                    if (!acceptsCurrency(currency) || !currency.equalsIgnoreCase(orderCurrency)) {
                        return PaymentVerification.invalid("PayPal capture currency mismatch: orderId=" + orderId
                                + ", capture=" + currency + ", order=" + orderCurrency);
                    }
                    long paid = toMinor(capture.path("amount").path("value").asText("0"), currency);
                    return PaymentVerification.success(orderId, capture.path("id").asText(null), paid, status);
                }
                if ("DECLINED".equals(captureStatus) || "FAILED".equals(captureStatus)) {
                    return PaymentVerification.failed(orderId, captureStatus, "PayPal capture " + captureStatus);
                }
                // PENDING (eCheck, review rủi ro...) → đợi webhook PAYMENT.CAPTURE.COMPLETED.
                return PaymentVerification.invalid("PayPal capture not completed: orderId=" + orderId
                        + ", captureStatus=" + captureStatus + ", reason="
                        + capture.path("status_details").path("reason").asText(""));
            }
            case "VOIDED" -> {
                return PaymentVerification.failed(orderId, status, "PayPal order voided");
            }
            default -> {
                return PaymentVerification.unresolved(orderId, status,
                        "PayPal order not completed: orderId=" + orderId + ", status=" + status);
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // REFUND / REVERSAL
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * Trạng thái THẬT của 1 capture, đọc thẳng từ PayPal.
     *
     * @param orderId       orderId nội bộ (custom_id, fallback invoice_id)
     * @param captureStatus COMPLETED | PARTIALLY_REFUNDED | REFUNDED | REVERSED | ...
     */
    public record CaptureInfo(String orderId, String captureId, String captureStatus) {
        /** Tiền đã quay về khách TOÀN BỘ (hoàn tay hoặc chargeback thua). */
        public boolean fullyRefunded() {
            return "REFUNDED".equals(captureStatus) || "REVERSED".equals(captureStatus);
        }
    }

    /**
     * WHY không tin luôn payload webhook hoàn tiền? Payload đã qua chữ ký, nhưng event có
     * thể tới lệch thứ tự (PARTIALLY_REFUNDED tới sau REFUNDED) — đọc trạng thái hiện tại
     * từ PayPal mới biết hoàn toàn bộ hay một phần.
     *
     * @return empty khi captureId sai định dạng, chưa cấu hình, hoặc PayPal lỗi
     */
    public Optional<CaptureInfo> inspectCapture(String captureId) {
        if (captureId == null || !ORDER_ID_PATTERN.matcher(captureId).matches() || !isConfigured()) {
            return Optional.empty();
        }
        try {
            JsonNode capture = http.get()
                    .uri("/v2/payments/captures/{id}", captureId)
                    .headers(h -> authHeaders(h, null))
                    .retrieve()
                    .body(JsonNode.class);
            if (capture == null) return Optional.empty();
            String orderId = capture.path("custom_id").asText(null);
            if (orderId == null) orderId = capture.path("invoice_id").asText(null);
            if (orderId == null) return Optional.empty();
            return Optional.of(new CaptureInfo(orderId, captureId, capture.path("status").asText()));
        } catch (RestClientResponseException ex) {
            onApiError(ex);
            log.error("PayPal capture lookup failed: captureId={}, status={}", captureId, ex.getStatusCode());
            return Optional.empty();
        } catch (Exception ex) {
            log.error("PayPal capture lookup failed: captureId={}", captureId, ex);
            return Optional.empty();
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // WEBHOOK SIGNATURE
    // ──────────────────────────────────────────────────────────────────────────
    /**
     * Xác thực webhook bằng API verify-webhook-signature của PayPal.
     *
     * <p><b>WHY nhúng rawBody nguyên văn thay vì parse rồi serialize lại?</b> PayPal
     * kiểm chữ ký trên đúng nội dung event đã gửi. Parse → serialize có thể đổi cách
     * viết số/escape và làm verify thất bại dù event hợp lệ — cùng lý do Stripe webhook
     * phải giữ body thô (xem StripeWebhookPayload).</p>
     *
     * @param headers header của request webhook (tên không phân biệt hoa thường)
     */
    public boolean verifyWebhookSignature(HttpHeaders headers, String rawBody) {
        if (!isConfigured() || !notBlank(webhookId) || rawBody == null || rawBody.isBlank()) {
            log.warn("PayPal webhook rejected: gateway not configured or webhook-id missing");
            return false;
        }
        try {
            // rawBody được nhúng NGUYÊN VĂN vào request gửi PayPal. Bắt buộc nó đúng MỘT
            // object JSON, không có gì theo sau — nếu không, kẻ gửi có thể nối thêm
            // ',"webhook_id":"<của họ>"' để PayPal kiểm chữ ký theo webhook của người khác.
            JsonNode parsed = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(rawBody);
            if (parsed == null || !parsed.isObject()) {
                log.warn("PayPal webhook rejected: body is not a single JSON object");
                return false;
            }
            String payload = "{"
                    + "\"auth_algo\":" + jsonString(headers.getFirst("PAYPAL-AUTH-ALGO")) + ","
                    + "\"cert_url\":" + jsonString(headers.getFirst("PAYPAL-CERT-URL")) + ","
                    + "\"transmission_id\":" + jsonString(headers.getFirst("PAYPAL-TRANSMISSION-ID")) + ","
                    + "\"transmission_sig\":" + jsonString(headers.getFirst("PAYPAL-TRANSMISSION-SIG")) + ","
                    + "\"transmission_time\":" + jsonString(headers.getFirst("PAYPAL-TRANSMISSION-TIME")) + ","
                    + "\"webhook_id\":" + jsonString(webhookId) + ","
                    + "\"webhook_event\":" + rawBody
                    + "}";
            JsonNode result = http.post()
                    .uri("/v1/notifications/verify-webhook-signature")
                    .headers(h -> authHeaders(h, null))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(JsonNode.class);
            return result != null && "SUCCESS".equals(result.path("verification_status").asText());
        } catch (Exception ex) {
            log.error("PayPal webhook signature verification failed", ex);
            return false;
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────────────────
    private JsonNode getOrder(String paypalOrderId) {
        JsonNode order = http.get()
                .uri("/v2/checkout/orders/{id}", paypalOrderId)
                .headers(h -> authHeaders(h, null))
                .retrieve()
                .body(JsonNode.class);
        if (order == null) throw new IllegalStateException("Empty PayPal order response");
        return order;
    }

    private JsonNode capture(String paypalOrderId) {
        try {
            JsonNode order = http.post()
                    .uri("/v2/checkout/orders/{id}/capture", paypalOrderId)
                    .headers(h -> {
                        authHeaders(h, "capture-" + paypalOrderId);
                        h.set("Prefer", "return=representation");
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{}")
                    .retrieve()
                    .body(JsonNode.class);
            if (order == null) throw new IllegalStateException("Empty PayPal capture response");
            return order;
        } catch (RestClientResponseException ex) {
            String body = ex.getResponseBodyAsString();
            if (isUnprocessable(ex.getStatusCode()) && body.contains("ORDER_ALREADY_CAPTURED")) {
                // Lần gọi song song khác đã capture xong — đọc lại kết quả đó.
                return getOrder(paypalOrderId);
            }
            throw ex;
        }
    }

    /**
     * 401 giữa chừng = access token bị thu hồi sớm (vd đổi secret). Bỏ token cache để lần
     * gọi sau xin token mới, thay vì dùng token chết tới khi hết hạn (~9h).
     */
    private void onApiError(RestClientResponseException ex) {
        if (ex.getStatusCode().value() == 401) {
            accessToken = null;
            accessTokenExpiresAt = Instant.EPOCH;
        }
    }

    private static boolean isUnprocessable(HttpStatusCode status) {
        return status != null && status.value() == 422;
    }

    /**
     * @param requestId PayPal-Request-Id cho thao tác cần idempotent (create/capture);
     *                  null cho GET/verify.
     */
    private void authHeaders(HttpHeaders h, String requestId) {
        h.setBearerAuth(accessToken());
        h.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        if (requestId != null) h.set("PayPal-Request-Id", requestId);
    }

    /** OAuth client-credentials, cache tới ~1 phút trước khi hết hạn (token sống ~9h). */
    private String accessToken() {
        Instant now = Instant.now();
        String token = accessToken;
        if (token != null && now.isBefore(accessTokenExpiresAt)) return token;
        synchronized (this) {
            if (accessToken != null && Instant.now().isBefore(accessTokenExpiresAt)) return accessToken;
            String basic = Base64.getEncoder().encodeToString(
                    (clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
            JsonNode res;
            try {
                res = http.post()
                        .uri("/v1/oauth2/token")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body("grant_type=client_credentials")
                        .retrieve()
                        .body(JsonNode.class);
            } catch (RestClientResponseException ex) {
                if (ex.getStatusCode().value() == 401) {
                    credentialsRejectedUntil = Instant.now().plus(CREDENTIAL_REJECT_BACKOFF);
                    log.error("PayPal rejected client credentials (mode/base URL {}) — routing international "
                            + "checkout to VNPAY for {} min", baseUrl, CREDENTIAL_REJECT_BACKOFF.toMinutes());
                }
                throw ex;
            }
            String fresh = res == null ? null : res.path("access_token").asText(null);
            if (fresh == null) throw new IllegalStateException("PayPal returned no access_token");
            long expiresIn = res.path("expires_in").asLong(3_600);
            accessToken = fresh;
            accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(60, expiresIn - 60));
            credentialsRejectedUntil = Instant.EPOCH;
            return fresh;
        }
    }

    private static SimpleClientHttpRequestFactory defaultRequestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(20_000);
        return factory;
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new BusinessException("PayPal is not configured. Please contact an admin.");
        }
    }

    /**
     * Gắn {@code provider=paypal} vào return/cancel URL — FE nhận biết đây là lượt quay
     * về từ PayPal (tham số {@code token} của PayPal quá chung chung để tự đoán).
     */
    private static String withProviderTag(String url) {
        if (url.contains("provider=paypal")) return url;
        return url + (url.contains("?") ? "&" : "?") + "provider=paypal";
    }

    /** 9900 (USD cents) → "99.00"; currency 0 chữ số thập phân → "9900". */
    static String toPayPalValue(long amountMinor, String currency) {
        int factor = CurrencyResolver.minorUnitsPerMajor(currency);
        int scale = factor == 1 ? 0 : (int) Math.round(Math.log10(factor));
        return BigDecimal.valueOf(amountMinor).movePointLeft(scale).setScale(scale, RoundingMode.UNNECESSARY)
                .toPlainString();
    }

    /** "99.00" → 9900. Cùng đơn vị với invoice.totalAmount để verifyAmount so được. */
    static long toMinor(String value, String currency) {
        int factor = CurrencyResolver.minorUnitsPerMajor(currency);
        return new BigDecimal(value).multiply(BigDecimal.valueOf(factor))
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    private static String findLink(JsonNode order, String rel) {
        if (order == null) return null;
        for (JsonNode link : order.path("links")) {
            if (rel.equals(link.path("rel").asText())) return link.path("href").asText(null);
        }
        return null;
    }

    private String jsonString(String value) throws Exception {
        return objectMapper.writeValueAsString(value == null ? "" : value);
    }

    private static String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
