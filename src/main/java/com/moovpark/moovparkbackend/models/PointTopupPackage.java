package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Gói nạp điểm của tổ hợp (V22). Luật 6 (docs/WALLET_POINTS_PLAN.md §3.3): giá gói = {@code
 * paidPoints × mệnh giá}, mọi ưu đãi chỉ nằm ở {@link #bonusPoints} — nhờ vậy điểm nạp luôn mang
 * đúng giá trị tiền đã thu.
 *
 * <p>WHY không lưu giá: giá luôn tính từ mệnh giá của chương trình, nên không có cách nào lưu một gói
 * sai luật, và đổi mệnh giá (khi chưa khoá) không làm gói nào lệch giá.</p>
 */
@Entity
@Table(name = "point_topup_packages")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class PointTopupPackage extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    /** Bản dịch tự động của {@link #name} — JSON {"vi":"...","en":"..."}, TranslationListener ghi (§7.16). */
    @Column(name = "name_i18n", columnDefinition = "TEXT")
    @Convert(converter = com.moovpark.moovparkbackend.utils.JsonMapConverter.class)
    private java.util.Map<String, String> nameI18n;

    @Column(name = "paid_points", nullable = false)
    private int paidPoints;

    @Column(name = "bonus_points", nullable = false)
    private int bonusPoints;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
