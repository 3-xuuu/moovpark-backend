package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.AffiliateAttributionSource;
import com.moovpark.moovparkbackend.models.enums.AffiliateReferredType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Gắn 1 khách hàng (Partner/Investment) với 1 affiliate — VĨNH VIỄN sau khi
 * ghi (UNIQUE theo referredType+referredRefId ở DB, xem migration).
 *
 * WHY gắn vĩnh viễn, không có cửa sổ hết hạn?
 * -> Business yêu cầu "hard-code" sau đăng ký (khác với cookie 90 ngày chỉ
 *    quản khâu click→đăng ký). Trial 3 tháng khiến mọi cửa sổ ngắn đều hụt —
 *    xem quyết định trong lịch sử trao đổi. Gắn 1 lần, không hết hạn.
 */
@Entity
@Table(name = "affiliate_referrals")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AffiliateReferral {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "affiliate_id", nullable = false)
    private Long affiliateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "referred_type", nullable = false, length = 20)
    private AffiliateReferredType referredType;

    @Column(name = "referred_ref_id", nullable = false)
    private Integer referredRefId;

    /** Mã tại lúc gắn — snapshot để audit dù affiliate đổi mã sau này (hiện chưa cho đổi). */
    @Column(name = "code_snapshot", nullable = false, length = 12)
    private String codeSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private AffiliateAttributionSource source;

    /** Trang đích lúc click (home/professional/licensing/franchise). NULL nếu MANUAL/ADMIN. */
    @Column(name = "landing_page", length = 50)
    private String landingPage;

    @Column(name = "attributed_at", nullable = false)
    @Builder.Default
    private LocalDateTime attributedAt = LocalDateTime.now();

    /** userId SYSTEM_ADMIN gán tay — chỉ set khi source=ADMIN. */
    @Column(name = "admin_override_by")
    private Integer adminOverrideBy;
}
