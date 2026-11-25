package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Audit log 2 chiều cho thanh toán VNPAY — phục vụ yêu cầu go-live của VNPAY:
 * lưu chiều khởi tạo + chiều IPN nhận lại (IP + data) tối thiểu 2 tháng.
 *
 * WHY append-only (chỉ INSERT)?
 * -> Đây là bằng chứng đối soát/tranh chấp. UPDATE/DELETE tùy tiện làm mất tính
 *    toàn vẹn audit. Chỉ cleanup job xóa theo tuổi (> retention) mới được DELETE.
 *
 * WHY không map quan hệ tới InvoiceSubscription?
 * -> IPN có thể tới với orderId rác (attacker probe) hoặc trước khi invoice commit.
 *    Vẫn phải log để điều tra → giữ orderId dạng String tự do, không ràng buộc FK.
 */
@Entity
@Table(name = "payment_ipn_log")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentIpnLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** INIT = chiều khởi tạo (BE→VNPAY) | IPN_IN = chiều IPN nhận lại (VNPAY→BE). */
    @Column(nullable = false, length = 16)
    private String direction;

    @Column(nullable = false, length = 32)
    @Builder.Default
    private String provider = "VNPAY";

    @Column(name = "order_id", length = 50)
    private String orderId;

    /** IP nguồn gọi IPN (đã resolve X-Forwarded-For). NULL cho bản ghi INIT. */
    @Column(name = "source_ip", length = 64)
    private String sourceIp;

    /** true = IP trong whitelist VNPAY; false = bị chặn/nghi vấn; NULL = không áp dụng. */
    @Column(name = "ip_allowed")
    private Boolean ipAllowed;

    /** INIT = payment URL; IPN_IN = raw query string vnp_*. */
    @Column(name = "raw_data", columnDefinition = "TEXT")
    private String rawData;

    /** RspCode BE trả về VNPAY (00/01/02/04/97/99). NULL cho INIT. */
    @Column(name = "response_code", length = 32)
    private String responseCode;

    @Column(name = "response_body", length = 500)
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
