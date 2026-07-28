package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * % phí nền tảng MoovPark thu của Complex/Center Hyper License — APPEND-ONLY,
 * mirror {@link com.moovpark.moovparkbackend.models.AffiliateRule}.
 *
 * WHY partnerId nullable làm 2 tầng (default + override)?
 * -> Đa số partner dùng mức mặc định 5%. Một vài đối tác đàm phán riêng
 *    (partner_id cụ thể) cần ghi đè mà không phá vỡ mặc định cho phần còn lại.
 *    Resolve ưu tiên: rule riêng partner còn hiệu lực → rule mặc định (partner_id
 *    NULL) còn hiệu lực → hằng số fallback 5% nếu DB trống hoàn toàn.
 */
@Entity
@Table(name = "platform_fee_rules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformFeeRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** NULL = quy tắc mặc định toàn hệ thống. */
    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "fee_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal feePercent;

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

    public boolean isLiveAt(LocalDateTime now) {
        if (!Boolean.TRUE.equals(isActive)) return false;
        if (validFrom != null && validFrom.isAfter(now)) return false;
        if (validTo != null && !validTo.isAfter(now)) return false;
        return true;
    }
}
