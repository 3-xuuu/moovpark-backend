package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * QR trả điểm (V24, docs/WALLET_POINTS_PLAN.md §4.2): sống 90 giây, dùng một lần, mang trần điểm khách
 * chọn. Chỉ lưu SHA-256 của token — đọc được DB cũng không dựng lại được QR còn sống.
 */
@Entity
@Table(name = "point_pay_tokens")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointPayToken extends BaseEntity {

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "max_points", nullable = false)
    private int maxPoints;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;
}
