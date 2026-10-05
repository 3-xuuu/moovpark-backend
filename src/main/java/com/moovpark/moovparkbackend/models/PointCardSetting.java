package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Phụ huynh cho thẻ MoovPass của con trừ điểm ở quầy (V29, docs/WALLET_POINTS_PLAN.md §7.12, Q10).
 *
 * <p>QR thẻ là QR tĩnh: ai chụp được là quét được. Vì vậy mặc định tắt, có hạn mức điểm mỗi ngày, và mỗi lần trừ
 * phụ huynh nhận push như khi trả bằng QR động.</p>
 */
@Entity
@Table(name = "point_card_settings")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointCardSetting extends BaseEntity {

    @Column(name = "moov_pass_key_id", nullable = false)
    private Integer moovPassKeyId;

    /** Ví của phụ huynh chủ thẻ trong cây của thẻ — chốt lúc bật. */
    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "daily_limit_points", nullable = false)
    private int dailyLimitPoints;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;
}
