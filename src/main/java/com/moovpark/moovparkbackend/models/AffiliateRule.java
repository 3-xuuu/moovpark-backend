package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateProductLine;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Tỷ lệ % hoa hồng theo dòng sản phẩm — APPEND-ONLY, mirror {@link PlanPricing}.
 *
 * WHY append-only (INSERT row mới thay vì UPDATE)?
 * -> Admin đổi % chỉ áp dụng giao dịch PHÁT SINH SAU, không được làm hoa hồng
 *    đã ghi/đã duyệt tự đổi số. Sửa % = tạo row mới với valid_from mới, đóng
 *    row cũ (valid_to=now). affiliate_commissions snapshot commission_percent
 *    tại lúc accrue nên lịch sử luôn bất động dù rule đổi sau đó.
 */
@Entity
@Table(name = "affiliate_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_line", nullable = false, length = 30)
    private AffiliateProductLine productLine;

    @Column(name = "commission_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionPercent;

    /**
     * Số tháng trả hoa hồng định kỳ (chỉ MOOVOS_FRANCHISE). NULL = trọn đời hợp
     * đồng. 0/NULL cho SAAS_PROFESSIONAL (luôn trả 1 lần, field không dùng).
     */
    @Column(name = "recurring_months")
    private Integer recurringMonths;

    @Column(name = "valid_from", nullable = false)
    @Builder.Default
    private LocalDateTime validFrom = LocalDateTime.now();

    @Column(name = "valid_to")
    private LocalDateTime validTo;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_by_user_id")
    private Integer createdByUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Rule còn hiệu lực tại {@code now} — mirror PromoCode.isLiveAt(). */
    public boolean isLiveAt(LocalDateTime now) {
        if (!Boolean.TRUE.equals(isActive)) return false;
        if (validFrom != null && validFrom.isAfter(now)) return false;
        if (validTo != null && !validTo.isAfter(now)) return false;
        return true;
    }
}
