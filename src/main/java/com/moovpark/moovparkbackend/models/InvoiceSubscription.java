package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.BillingPeriod;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Hóa đơn đăng ký subscription gói dịch vụ MoovPark.
 * WHY: OrderId được đánh unique index để phục vụ idempotency check khi VNPay
 *      gọi callback nhiều lần — không để partner bị charge 2 lần.
 */
@Entity
@Table(
    name = "invoice_subscriptions",
    uniqueConstraints = @UniqueConstraint(name = "UC_InvoiceSub_OrderId", columnNames = "order_id")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "order_id", nullable = false, length = 50)
    private String orderId;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(name = "total_amount", nullable = false, precision = 18, scale = 0)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String currency = "VND";

    @Column(name = "transaction_id", length = 50)
    private String transactionId;

    @Column(name = "payment_status", nullable = false, length = 20)
    @Builder.Default
    private String paymentStatus = "PENDING"; // PENDING | PAID | FAILED

    @Column(name = "payment_date")
    private LocalDateTime paymentDate;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "billing_address", columnDefinition = "TEXT")
    private String billingAddress;

    private String country;
    private String city;

    @Column(name = "zip_code")
    private String zipCode;

    @Column(name = "full_name", length = 100)
    private String fullName;

    private String username;

    @Column(length = 200)
    private String address;

    @Column(name = "phone_number", length = 15)
    private String phoneNumber;

    @Column(name = "plan_name")
    @Builder.Default
    private String planName = "";

    /**
     * WHY lưu billingPeriod trong invoice?
     * -> Khi callback thành công, cần biết user mua MONTHLY hay YEARLY
     *    để set subscriptionExpiry đúng (+1 tháng vs +12 tháng).
     *    Không thể đoán từ totalAmount vì currency khác nhau (VND vs USD).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_period", length = 10)
    @Builder.Default
    private BillingPeriod billingPeriod = BillingPeriod.MONTHLY;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;
}
