package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmQuoteStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Nationalized;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Báo giá gửi khách của một deal (Phase D).
 *
 * <p>Đơn giá từng dòng nằm ở {@link CrmQuoteLine} và toàn bộ ảnh chụp giá nằm ở {@link #pricingSnapshot}. Báo giá cũ
 * KHÔNG đọc lại {@code plan_pricing}: admin đổi giá gói hôm nay không được làm đổi con số khách đã nhận. Vì vậy mọi
 * trường tiền ở đây là số đã chốt, không phải số suy ra lúc đọc.</p>
 *
 * <p>{@code quoteNo} lấy từ bảng đếm {@code crm_quote_counters} theo cặp (nước, năm), định dạng
 * {@code Q-<nước>-<năm>-<số>}. Bảng đếm thay vì sequence chung vì số phải bắt đầu lại theo từng nước/năm.</p>
 */
@Entity
@Table(name = "crm_quotes")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmQuote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "deal_id", nullable = false)
    private Integer dealId;

    /** Chỉ để đọc tên khách/account trong danh sách/detail; ghi bằng {@link #dealId}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deal_id", insertable = false, updatable = false)
    private CrmDeal deal;

    @Column(name = "quote_no", nullable = false, length = 40)
    private String quoteNo;

    @Column(name = "quote_year", nullable = false)
    private Integer quoteYear;

    @Column(nullable = false, length = 10)
    private String country;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "discount_pct", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal discountPct = BigDecimal.ZERO;

    /** Ghi chú in ở chân báo giá: điều khoản, ưu đãi kèm theo. Null = không in. */
    @Nationalized
    @Column(length = 1000)
    private String note;

    /** Tăng mỗi lần sửa nội dung; approval cũ gắn với revision đã duyệt. */
    @Column(nullable = false)
    @Builder.Default
    private Integer revision = 1;

    /** Idempotency của nút Tạo: cùng id trả lại báo giá cũ, không cấp thêm số. */
    @Column(name = "client_request_id", length = 100)
    private String clientRequestId;

    @Column(nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(nullable = false, precision = 18, scale = 2)
    @Builder.Default
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    /**
     * Ảnh chụp giá và khung chiết khấu tại lúc tạo/sửa. Dùng {@code Map} thay vì cột riêng cho từng trường của
     * {@code plan_pricing}: bảng giá có thể thêm trường, snapshot cũ vẫn đọc được.
     */
    @Column(name = "pricing_snapshot", nullable = false, columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private Map<String, Object> pricingSnapshot = new LinkedHashMap<>();

    /** Pháp nhân/khách/deal tại lúc gửi; PDF của báo giá SENT trở đi đọc bản này. */
    @Column(name = "document_snapshot", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> documentSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CrmQuoteStatus status = CrmQuoteStatus.DRAFT;

    @Column(name = "created_by")
    private Integer createdBy;

    /** Lúc bấm Gửi duyệt; mốc tính thời gian duyệt. Báo giá cũ có thể null (báo cáo fallback created_at). */
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;

    @Column(name = "expired_at")
    private LocalDateTime expiredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
