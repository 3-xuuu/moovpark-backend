package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/** Một lần thưởng học tập (V30). UNIQUE (luật, bé, kỳ) — job chạy lại không cộng trùng. */
@Entity
@Table(name = "point_reward_grants")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointRewardGrant extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    /** {@code null} khi giáo viên thưởng tay (V33) — khi đó {@link #grantedByTeacherId} khác null. */
    @Column(name = "rule_id")
    private Integer ruleId;

    @Column(name = "granted_by_teacher_id")
    private Integer grantedByTeacherId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(name = "wallet_id", nullable = false)
    private Integer walletId;

    @Column(name = "period_key", nullable = false, length = 40)
    private String periodKey;

    @Column(name = "points", nullable = false)
    private int points;

    @Column(name = "ledger_entry_id")
    private Integer ledgerEntryId;

    @Column(name = "note", length = 300)
    private String note;
}
