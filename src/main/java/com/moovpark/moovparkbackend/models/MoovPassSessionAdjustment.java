package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Lịch sử nạp buổi MIỄN PHÍ vào MoovPass Session Pass — ROLE-AUDIT P0-10 (Đợt D,
 * 22/09/2026). Xem migration V2. Chỉ ghi nhánh miễn phí (amount=0/null); top-up có
 * thu tiền đã có {@code Invoice} + revenue ledger riêng.
 */
@Entity
@Table(name = "moov_pass_session_adjustments")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class MoovPassSessionAdjustment extends BaseEntity {

    @Column(name = "moov_pass_key_id", nullable = false)
    private Integer moovPassKeyId;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "additional_sessions", nullable = false)
    private Integer additionalSessions;

    @Column(name = "reason", length = 500, nullable = false)
    private String reason;

    @Column(name = "granted_by_user_id", nullable = false)
    private Integer grantedByUserId;
}
