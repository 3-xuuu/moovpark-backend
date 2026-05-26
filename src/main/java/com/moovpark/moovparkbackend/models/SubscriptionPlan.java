package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Catalog gói dịch vụ — metadata cố định (code, displayName, minPartners).
 *
 * WHY tách riêng khỏi PlanPricing?
 * -> Gói thì ít đổi tên/cấu trúc, GIÁ thì đổi liên tục (promo, tăng giá).
 *    Tách ra giúp pricing là append-only history mà không kéo theo
 *    duplicate metadata. Xem [[subscription_plans table migration V20260519_01]].
 */
@Entity
@Table(name = "subscription_plans")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlan extends BaseEntity {

    /** Code định danh — khớp với PlanType enum cũ ("TRIAL", "PROFESSIONAL", ...) */
    @Column(name = "code", nullable = false, length = 50, unique = true)
    private String code;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    /**
     * Số PARTNER con CENTER được phép có trong base price (KHÔNG phải centerCount).
     * Đổi tên từ minCenters cũ để khớp [[project-partner-hierarchy]].
     */
    @Column(name = "min_partners", nullable = false)
    @Builder.Default
    private Integer minPartners = 1;

    /** false cho ENTERPRISE/TRIAL — không bán qua subscription page. */
    @Column(name = "is_purchasable", nullable = false)
    @Builder.Default
    private Boolean isPurchasable = true;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    /**
     * Bullet point features hien thi tren pricing card.
     *
     * WHY List<String> + @JdbcTypeCode(JSON)?
     * -> Map jsonb column qua List Java natively. Hibernate 6+ ho tro
     *    SqlTypes.JSON tu dong serialize/deserialize qua Jackson.
     *
     * WHY ArrayList default thay vi List.of()?
     * -> Setter co the .add()/.remove() → cần mutable. List.of() immutable
     *    → admin update features se throw UnsupportedOperationException.
     */
    @Column(name = "features", nullable = false, columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private List<String> features = new ArrayList<>();

    @Column(name = "features_i18n", columnDefinition = "jsonb")
    @JdbcTypeCode(SqlTypes.JSON)
    @Builder.Default
    private Map<String, List<String>> featuresI18n = new HashMap<>();
}
