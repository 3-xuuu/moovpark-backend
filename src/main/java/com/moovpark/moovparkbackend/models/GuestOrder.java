package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.GuestOrderStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Nationalized;

import java.math.BigDecimal;

/**
 * GuestOrder — Đơn đặt vé của khách vãng lai (không cần account).
 *
 * WHY bảng riêng thay vì mở rộng RegistrationRequest?
 * → RegistrationRequest gắn chặt Student + Class (foreign key not null).
 *   Guest order không có studentId/classId, cần guestName/guestEmail/guestPhone.
 *   Trộn vào 1 bảng → nullable FK everywhere → vi phạm data integrity.
 *
 * WHY lưu orderCode?
 * → Cho khách ghi vào nội dung chuyển khoản (MOOV-XXXXX) để Admin đối soát nhanh.
 *   Unique + human-readable, không dùng UUID vì khách phải gõ tay.
 */
@Entity
@Table(name = "guest_orders")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class GuestOrder extends BaseEntity {

    /**
     * Mã đơn hàng — unique, human-readable, dùng làm nội dung chuyển khoản.
     * Format: MOOV-{partnerId}-{timestamp5digit}
     */
    @Column(name = "order_code", nullable = false, unique = true, length = 50)
    private String orderCode;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    // ──── Guest info (no account needed) ────

    @Nationalized
    @Column(name = "guest_name", nullable = false)
    private String guestName;

    @Column(name = "guest_phone", nullable = false, length = 50)
    private String guestPhone;

    @Column(name = "guest_email", length = 100)
    private String guestEmail;

    // ──── Order details ────

    /**
     * passType: 1=Entry, 2=Day, 3=Session — khớp với CenterKeyConfig.passType
     */
    @Column(name = "pass_type", nullable = false)
    private int passType;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", precision = 18, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "total_amount", precision = 18, scale = 2, nullable = false)
    private BigDecimal totalAmount;

    /**
     * WHY default SGD (không phải VND)?
     *   → Đồng bộ với CurrencyResolver.fromCountry(null) fallback.
     *     Thực tế field này luôn được set explicitly trong createOrder()
     *     từ config.getCurrencyCode() — default chỉ là safety net.
     */
    @Column(name = "currency_code", length = 3, nullable = false)
    @Builder.Default
    private String currencyCode = "SGD";

    /**
     * Ngày khách dự định đến trung tâm — dùng vé.
     * <p>WHY nullable=true: dữ liệu cũ trước khi thêm field này sẽ null. Migration
     * tự động (ddl-auto=update) không thể default cho rows hiện có, nên không thể NOT NULL.
     * Validation @NotNull đã chặn ở DTO layer cho đơn mới.</p>
     */
    @Column(name = "visit_date")
    private java.time.LocalDate visitDate;

    // ──── Bank info snapshot (freeze tại thời điểm đặt) ────

    @Column(name = "bank_name", length = 100)
    private String bankName;

    @Column(name = "bank_account_number", length = 50)
    private String bankAccountNumber;

    @Column(name = "account_holder", length = 100)
    private String accountHolder;

    @Column(name = "bank_qr_url")
    private String bankQrUrl;

    // ──── Status & notes ────

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private GuestOrderStatus status = GuestOrderStatus.PENDING;

    @Nationalized
    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String note;

    /**
     * Source: ghi nhận khách đến từ đâu (landing page, ticket page, etc.)
     */
    @Column(length = 100)
    private String source;

    // ──── Relationships ────

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    // ──── Domain Behavior ────

    @Transient
    public String getPassTypeName() {
        return switch (passType) {
            case 1 -> "Entry Pass";
            case 2 -> "Day Pass";
            case 3 -> "Session Pass";
            default -> "Unknown";
        };
    }

    public void markPaid() {
        if (this.status != GuestOrderStatus.PENDING) {
            throw new IllegalStateException("Cannot mark as paid: current status is " + this.status);
        }
        this.status = GuestOrderStatus.PAID;
    }

    public void confirm() {
        if (this.status != GuestOrderStatus.PAID) {
            throw new IllegalStateException("Cannot confirm: current status is " + this.status);
        }
        this.status = GuestOrderStatus.CONFIRMED;
    }

    public void cancel() {
        if (this.status == GuestOrderStatus.CONFIRMED) {
            throw new IllegalStateException("Cannot cancel a confirmed order.");
        }
        this.status = GuestOrderStatus.CANCELLED;
    }
}
