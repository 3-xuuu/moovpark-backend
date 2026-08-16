package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TuitionPaymentProvider;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Cấu hình vendor thu học phí PER-TENANT — 1 center tự kết nối tài khoản
 * PayOS/SePay/Casso riêng để nhận học phí trực tiếp vào STK của MÌNH.
 * KHÁC HẲN InvoiceSubscription/PaymentGatewayResolver (VNPAY/Stripe) — đó là
 * merchant của MoovPark cho subscription, không liên quan tới bảng này.
 *
 * WHY credentialsEnc là JSON mã hoá nguyên khối?
 * -> Xem migration V20260816_02. Mã hoá bằng TokenCipher (AES-GCM, cùng
 *    pattern với Meta Page token) — KHÔNG BAO GIỜ trả plaintext ra ngoài
 *    entity này, kể cả cho response API (chỉ trả cờ "đã cấu hình").
 */
@Entity
@Table(name = "partner_payment_providers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartnerPaymentProvider {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "partner_id", nullable = false, unique = true)
    private Integer partnerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TuitionPaymentProvider provider;

    /** Định danh merchant (PayOS x-client-id) — plaintext, KHÔNG nhạy cảm như api-key/checksum-key. */
    @Column(name = "client_id", length = 255)
    private String clientId;

    /** JSON credential nhạy cảm đã mã hoá (TokenCipher) — shape khác nhau theo provider. */
    @Column(name = "credentials_enc", nullable = false, columnDefinition = "TEXT")
    private String credentialsEnc;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
