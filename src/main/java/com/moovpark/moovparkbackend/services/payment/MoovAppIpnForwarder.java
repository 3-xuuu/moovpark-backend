package com.moovpark.moovparkbackend.services.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Chuyển IPN VNPAY của đơn moov-app sang moov-app.
 *
 * <p>WHY cần? -> moovpark (MOS, Talent) và moov-app dùng CHUNG một terminal VNPAY live, mà VNPAY chỉ gọi IPN về MỘT địa chỉ cho mỗi
 * terminal: địa chỉ đó là {@code /api/payments/ipn/vnpay} của backend này. Không chuyển thì moov-app chỉ biết đơn đã trả khi job đối soát
 * (querydr) của nó hỏi lại, chậm 5 đến 15 phút.</p>
 *
 * <p>WHY nhận diện bằng {@code vnp_TxnRef} 32 ký tự hex? -> moov-app đặt TxnRef = id đơn (UUID bỏ gạch, chữ thường). Đơn của backend này luôn
 * có tiền tố chữ hoa ({@code SUB}, {@code TOP}, {@code TWL}...) nên hai tập không giao nhau.</p>
 *
 * <p>WHY chuyển NGUYÊN query string? -> moov-app tự kiểm lại chữ ký HMAC-SHA512 (cùng HashSecret của terminal) và danh sách IP của nó, nên
 * đường này không tạo được IPN giả; giữ nguyên chuỗi để không làm lệch giá trị đã ký. Trả đúng {@code RspCode} moov-app trả cho VNPAY: VNPAY
 * dựa vào mã đó để quyết định gọi lại. moov-app không trả lời được thì trả {@code 99} để VNPAY gọi lại sau.</p>
 *
 * <p>URL trống ({@code app.vnpay.moov-app-ipn-url}) = tắt: mọi IPN xử lý như trước.</p>
 */
@Slf4j
@Component
public class MoovAppIpnForwarder {

    private static final Pattern MOOV_APP_REF = Pattern.compile("^[0-9a-f]{32}$");
    static final Map<String, String> FORWARD_FAILED = Map.of("RspCode", "99", "Message", "moov-app unavailable");

    private final String forwardUrl;
    private final RestClient client;

    public MoovAppIpnForwarder(@Value("${app.vnpay.moov-app-ipn-url:}") String forwardUrl,
                               @Value("${app.vnpay.moov-app-ipn-timeout-ms:8000}") long timeoutMs) {
        this.forwardUrl = forwardUrl == null ? "" : forwardUrl.strip();
        // WHY chặn http ngoài loopback? -> query string mang dữ liệu thanh toán đã ký; chỉ cho https (prod) hoặc máy local (test).
        if (!this.forwardUrl.isEmpty() && !this.forwardUrl.startsWith("https://") && !this.forwardUrl.startsWith("http://127.0.0.1")
                && !this.forwardUrl.startsWith("http://localhost")) {
            throw new IllegalStateException("app.vnpay.moov-app-ipn-url phải là https");
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    /** IPN này là của moov-app (và việc chuyển đang bật). */
    public boolean handles(String txnRef) {
        return !forwardUrl.isEmpty() && txnRef != null && MOOV_APP_REF.matcher(txnRef).matches();
    }

    /** Gọi IPN của moov-app với nguyên query string VNPAY gửi; trả {@code {RspCode, Message}} của moov-app, lỗi thì {@code 99}. */
    public Map<String, String> forward(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return FORWARD_FAILED;
        }
        try {
            Map<?, ?> body = client.get().uri(URI.create(forwardUrl + "?" + rawQuery)).retrieve().body(Map.class);
            Object code = body == null ? null : body.get("RspCode");
            if (code instanceof String rsp && !rsp.isBlank()) {
                Object message = body.get("Message");
                return Map.of("RspCode", rsp, "Message", message == null ? "" : message.toString());
            }
            log.warn("[VNPAY-MOOVAPP] moov-app trả IPN không có RspCode");
        } catch (RuntimeException ex) {
            // Chỉ ghi loại lỗi: query string có dữ liệu thanh toán.
            log.warn("[VNPAY-MOOVAPP] chuyển IPN sang moov-app lỗi: {}", ex.getClass().getSimpleName());
        }
        return FORWARD_FAILED;
    }
}
