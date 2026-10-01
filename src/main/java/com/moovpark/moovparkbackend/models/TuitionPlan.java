package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.TuitionChargeType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * TuitionPlan — bảng giá học phí của 1 partner. Xem migration
 * V20260905_08 + docs/TUITION_PLAN.md §3.1/§3.2 cho lý do tách khỏi
 * {@code CenterKeyConfig} (giá MoovPass Entry/Day/Session — catalog toàn nền
 * tảng do SYSTEM_ADMIN cấu hình) và khỏi 1 cột trên {@code classes} (giá cần
 * audit trail độc lập với vòng đời lớp).
 *
 * <p>Versioning "close old + create new" mirror {@code CenterKeyConfig}:
 * active = {@code effectiveTo IS NULL}. Sửa giá = đóng version cũ, tạo dòng
 * mới — {@code TuitionChargeServiceImpl} (Pha 2) snapshot mọi thứ vào
 * {@code TuitionCharge} lúc phát sinh, nên version cũ không bị đổi ý nghĩa
 * dưới chân charge đã tạo.</p>
 */
@Entity
@Table(name = "tuition_plans")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TuitionPlan extends BaseEntity {

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(nullable = false, length = 255)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "charge_type", nullable = false, length = 20)
    private TuitionChargeType chargeType;

    /** Số buổi cho charge_type=PER_SESSION. Null → lấy {@code ClassEntity.numberOfSessions}. */
    private Integer sessions;

    /** Giá trọn gói — có nghĩa khi charge_type=ONE_TIME. */
    @Column(precision = 18, scale = 2)
    private BigDecimal price;

    /** Giá/buổi — có nghĩa khi charge_type=PER_SESSION. */
    @Column(name = "price_per_session", precision = 18, scale = 2)
    private BigDecimal pricePerSession;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    /** Hạn đóng = ngày phát sinh charge + due_days. Null → không áp hạn. */
    @Column(name = "due_days")
    private Integer dueDays;

    @Column(name = "effective_from", nullable = false)
    private LocalDateTime effectiveFrom;

    @Column(name = "effective_to")
    private LocalDateTime effectiveTo;

    @Column(name = "created_by")
    private Integer createdBy;

    /**
     * Hiện trên website công khai của trung tâm (mục "Học phí", V17). Mặc định false. Sửa giá tạo
     * version mới thì service chép cờ sang; bật/tắt cờ sửa tại chỗ.
     */
    @Column(name = "is_public", nullable = false)
    @Builder.Default
    private boolean showOnWebsite = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partner_id", insertable = false, updatable = false)
    private Partner partner;

    @Transient
    public boolean isActive() {
        return effectiveTo == null;
    }

    /**
     * Số tiền gốc plan này áp cho 1 lớp cụ thể — TRƯỚC khi tính
     * {@code price_override} của {@code ClassTuitionPlan} (override thắng ở
     * tầng gọi, method này chỉ biết plan + số buổi thật của lớp).
     *
     * @param classSessions {@code ClassEntity.numberOfSessions} — dùng khi
     *                       {@link #sessions} null (PER_SESSION không tự set
     *                       số buổi riêng, ăn theo lớp).
     */
    @Transient
    public BigDecimal resolveAmount(Integer classSessions) {
        if (chargeType == TuitionChargeType.ONE_TIME) {
            return price;
        }
        int effectiveSessions = sessions != null ? sessions : (classSessions != null ? classSessions : 0);
        return pricePerSession != null
                ? pricePerSession.multiply(BigDecimal.valueOf(effectiveSessions))
                : null;
    }
}
