package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.CrmBillingCycle;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Một dòng của báo giá: gói, chu kỳ, số lượng và ĐƠN GIÁ ĐÃ CHỐT tại lúc tạo.
 *
 * <p>Sales không gửi đơn giá lên API. Đơn giá lấy từ {@code plan_pricing} đang hiệu lực rồi lưu cứng ở đây, nên sửa giá
 * gói về sau không đụng báo giá cũ. {@code planCode}/{@code planName} cũng là bản sao để gói đổi tên hoặc ngừng bán
 * vẫn in lại được báo giá cũ.</p>
 */
@Entity
@Table(name = "crm_quote_lines")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrmQuoteLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quote_id", nullable = false)
    private Integer quoteId;

    @Column(name = "plan_id", nullable = false)
    private Integer planId;

    @Column(name = "plan_code", nullable = false, length = 50)
    private String planCode;

    @Column(name = "plan_name", nullable = false, length = 100)
    private String planName;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_cycle", nullable = false, length = 8)
    private CrmBillingCycle billingCycle;

    @Column(nullable = false)
    @Builder.Default
    private Integer quantity = 1;

    @Column(name = "unit_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "line_total", nullable = false, precision = 18, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
