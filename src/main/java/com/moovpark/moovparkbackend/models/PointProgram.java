package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Chương trình điểm của một tổ hợp — đúng một dòng cho mỗi root (V22, docs/WALLET_POINTS_PLAN.md
 * §3.1).
 *
 * <p>{@link #faceValue} là giá trị tiền của 1 điểm nạp. Khoá ({@link #faceValueLockedAt}) ở lần đầu
 * cộng điểm vào một ví: từ đó đổi mệnh giá là đổi giá trị tiền khách đang giữ (luật 7). Muốn "tăng
 * giá" thì tăng giá điểm của món.</p>
 */
@Entity
@Table(name = "point_programs")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointProgram extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    /** Tắt thì không nạp, không tiêu được — tổ hợp cấu hình xong mới bật. */
    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "unit_name", nullable = false, length = 40)
    private String unitName;

    /** Bản dịch tự động của {@link #unitName} — JSON {"vi":"...","en":"..."}, TranslationListener ghi (§7.16). */
    @Column(name = "unit_name_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> unitNameI18n;

    @Column(name = "face_value", nullable = false, precision = 18, scale = 2)
    private BigDecimal faceValue;

    /** Theo nước của tổ hợp lúc tạo chương trình; khoá cùng mệnh giá. */
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "bonus_expiry_days", nullable = false)
    private int bonusExpiryDays;

    /** Trần điểm NẠP mỗi ví (Q13); {@code null} = không giới hạn. */
    @Column(name = "max_balance_points")
    private Integer maxBalancePoints;

    /**
     * Trần điểm của QR không cần PIN (V24, §4.2). QR mang trần cao hơn thì khách nhập PIN trong app trước.
     * {@code null} = không bao giờ hỏi PIN.
     */
    @Column(name = "no_pin_limit_points")
    private Integer noPinLimitPoints;

    /** W5b (V28): kênh nạp qua cổng thanh toán trên app. */
    @Builder.Default
    @Column(name = "topup_gateway_enabled", nullable = false)
    private boolean topupGatewayEnabled = true;

    /** W5b: kênh chuyển khoản + ảnh (chỉ phụ huynh). */
    @Builder.Default
    @Column(name = "topup_transfer_enabled", nullable = false)
    private boolean topupTransferEnabled = true;

    /** W5b: nạp tại quầy. */
    @Builder.Default
    @Column(name = "topup_counter_enabled", nullable = false)
    private boolean topupCounterEnabled = true;

    /** W6 (V30): ngân sách điểm thưởng học tập mỗi tháng của cả cây; {@code null} = không giới hạn. */
    @Column(name = "reward_monthly_budget_points")
    private Integer rewardMonthlyBudgetPoints;

    /** W6 (V30): trần điểm thưởng học tập mỗi bé mỗi tháng; {@code null} = không giới hạn. */
    @Column(name = "reward_student_monthly_cap")
    private Integer rewardStudentMonthlyCap;

    /** W6 (V33): hạn mức điểm mỗi giáo viên được thưởng tay mỗi tháng; {@code null} = tắt thưởng tay. */
    @Column(name = "teacher_reward_monthly_points")
    private Integer teacherRewardMonthlyPoints;

    /** W6 (V33): tối đa điểm mỗi lần giáo viên thưởng; {@code null} = không giới hạn riêng. */
    @Column(name = "teacher_reward_max_points")
    private Integer teacherRewardMaxPoints;

    /** §7.17 (V41): điểm phúc lợi mỗi giáo viên nhận đầu mỗi tháng (điểm thưởng); {@code null} = tắt. */
    @Column(name = "staff_allowance_points")
    private Integer staffAllowancePoints;

    /** VAT included in paid top-up price. Null means tax is not configured. */
    @Column(name = "topup_vat_rate", precision = 5, scale = 2)
    private BigDecimal topupVatRate;

    @Column(name = "face_value_locked_at")
    private LocalDateTime faceValueLockedAt;

    @Transient
    public boolean isFaceValueLocked() {
        return faceValueLockedAt != null;
    }
}
