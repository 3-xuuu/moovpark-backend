package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Mức phí Talent (V104_2), số Point mỗi buổi dạy (15 = 15.000đ hoặc 0,75 USD). {@link #partnerId} null = mức mặc định; có giá trị = mức riêng của
 * trung tâm gốc đó. Chỉ admin MoovPark sửa, qua {@code TalentFeeRateService}.
 */
@Entity
@Table(name = "talent_fee_rates")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class TalentFeeRate extends BaseEntity {

    @Column(name = "partner_id")
    private Integer partnerId;

    @Column(name = "fee_points", nullable = false)
    private int feePoints;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;
}
