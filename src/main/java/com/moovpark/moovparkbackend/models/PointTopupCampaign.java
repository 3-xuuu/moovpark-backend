package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Chiến dịch thưởng khi nạp (V33, docs/WALLET_POINTS_PLAN.md §7.14): "nạp tuần này tặng thêm 20%", "nạp lần đầu tặng
 * 50 điểm". Luôn có hạn (khuyến mại phải có thời gian — NĐ 81/2018). Thưởng thêm theo % điểm nạp HOẶC số cố định.
 */
@Entity
@Table(name = "point_topup_campaigns")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointTopupCampaign extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    /** Bản dịch tự động của {@link #name} — JSON {"vi":"...","en":"..."}, TranslationListener ghi (§7.16). */
    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> nameI18n;

    /** % điểm nạp của gói, cộng thêm thành điểm thưởng (làm tròn xuống). */
    @Column(name = "bonus_percent")
    private Integer bonusPercent;

    /** Số điểm thưởng cố định mỗi lần nạp. */
    @Column(name = "bonus_points")
    private Integer bonusPoints;

    @Column(name = "first_topup_only", nullable = false)
    private boolean firstTopupOnly;

    /** Giờ máy chủ (như mọi cột thời gian khác); FE gửi / nhận theo giờ tổ hợp và đổi qua lại. */
    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "updated_by_user_id")
    private Integer updatedByUserId;

    /** Điểm thưởng thêm cho một gói có {@code paidPoints} điểm nạp. */
    public int extraFor(int paidPoints) {
        if (bonusPoints != null) return bonusPoints;
        return bonusPercent == null ? 0 : paidPoints * bonusPercent / 100;
    }
}
