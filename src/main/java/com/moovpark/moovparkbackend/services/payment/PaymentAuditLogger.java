package com.moovpark.moovparkbackend.services.payment;

import com.moovpark.moovparkbackend.models.PaymentIpnLog;
import com.moovpark.moovparkbackend.repositories.PaymentIpnLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * PaymentAuditLogger — ghi log 2 chiều cho yêu cầu go-live VNPAY.
 *
 * WHY tách service riêng thay vì log thẳng trong controller/gateway?
 * -> Cross-cutting concern (audit). Tách ra để controller/gateway không phình
 *    logic phụ, và để tái dùng cho provider khác (Stripe) sau này.
 *
 * WHY mọi method dùng REQUIRES_NEW + try-catch nuốt lỗi?
 * -> (1) REQUIRES_NEW: log phải PERSIST kể cả khi transaction business rollback
 *        (vd applyPaidInvoice fail) — nếu không sẽ mất đúng bằng chứng cần điều tra.
 *    (2) try-catch: audit log hỏng (vd DB đầy) TUYỆT ĐỐI không được làm vỡ luồng
 *        thanh toán của user. Log lỗi ra console rồi đi tiếp.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentAuditLogger {

    private final PaymentIpnLogRepository repository;

    private static final int RAW_DATA_MAX = 8000; // chặn payload dị thường phình DB

    /**
     * Log chiều khởi tạo (BE → VNPAY): lưu lại payment URL đã sinh.
     *
     * @param sourceIp IP của user bấm thanh toán (không phải IP VNPAY)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logInit(String provider, String orderId, String sourceIp, String paymentUrl) {
        try {
            repository.save(PaymentIpnLog.builder()
                    .direction("INIT")
                    .provider(clip(provider, 32))
                    .orderId(orderId)
                    .sourceIp(sourceIp)
                    .rawData(truncate(paymentUrl))
                    .build());
        } catch (Exception ex) {
            log.error("Failed to persist INIT audit log: orderId={}", orderId, ex);
        }
    }

    /**
     * Log chiều IPN nhận lại (VNPAY → BE): IP nguồn + toàn bộ params + RspCode trả về.
     *
     * @param ipAllowed kết quả check whitelist (để truy vết IP lạ gọi vào)
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logIpnInbound(String provider, String orderId, String sourceIp,
                              boolean ipAllowed, Map<String, String> params,
                              String responseCode, String responseBody) {
        try {
            repository.save(PaymentIpnLog.builder()
                    .direction("IPN_IN")
                    .provider(clip(provider, 32))
                    .orderId(orderId)
                    .sourceIp(sourceIp)
                    .ipAllowed(ipAllowed)
                    .rawData(truncate(flatten(params)))
                    .responseCode(clip(responseCode, RESPONSE_CODE_MAX))
                    .responseBody(truncate500(responseBody))
                    .build());
        } catch (Exception ex) {
            log.error("Failed to persist IPN_IN audit log: orderId={}", orderId, ex);
        }
    }

    /** Serialize params thành query-string-like để lưu nguyên trạng. */
    private String flatten(Map<String, String> params) {
        if (params == null || params.isEmpty()) return "";
        return params.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
    }

    /** Giới hạn cột payment_ipn_log.response_code (varchar(32)) — tránh commit lỗi làm webhook trả 500. */
    static final int RESPONSE_CODE_MAX = 32;

    static String clip(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }

    private String truncate(String s) {
        if (s == null) return null;
        return s.length() > RAW_DATA_MAX ? s.substring(0, RAW_DATA_MAX) : s;
    }

    private String truncate500(String s) {
        if (s == null) return null;
        return s.length() > 500 ? s.substring(0, 500) : s;
    }
}
