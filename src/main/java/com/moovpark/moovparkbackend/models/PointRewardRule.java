package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PointRewardRuleType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/** Luật thưởng học tập của một cây (V30, docs/WALLET_POINTS_PLAN.md §7.13). */
@Entity
@Table(name = "point_reward_rules")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointRewardRule extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 40)
    private PointRewardRuleType ruleType;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "points", nullable = false)
    private int points;

    /** {@code null} = cả cây. */
    @Column(name = "scope_partner_id")
    private Integer scopePartnerId;

    /** Đi học đủ tháng: số buổi tối thiểu; {@code null} = mặc định 4. */
    @Column(name = "min_sessions")
    private Integer minSessions;

    /** Thưởng theo điểm chấm: ngưỡng %, 1–100 (V33). */
    @Column(name = "min_score_percent")
    private Integer minScorePercent;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;
}
