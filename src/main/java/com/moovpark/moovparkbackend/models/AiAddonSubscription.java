package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Ghi đè hạn mức credit Moov AI cho MỘT root tenant — add-on khách mua, hoặc hạn
 * mức thoả thuận trong hợp đồng (SCALE-UP / COMPLEX cấp phát).
 *
 * WHY khoá theo {@code rootPartnerId} chứ KHÔNG theo subscription?
 * -> COMPLEX được CẤP PHÁT chứ không mua gói, nên không hề có row subscription nào.
 *    Móc entitlement vào subscription thì mọi COMPLEX có 0 credit — tức Moov AI
 *    chết với đúng nhóm khách đang dùng nó nhiều nhất hôm nay. Root là đơn vị duy
 *    nhất tồn tại cho cả hai loại tenant, và cũng là đơn vị ai-service đã gom
 *    usage/quota theo (chats.root_id, usage_daily PK).
 *
 * WHY CỘNG THÊM vào {@code plan_limits.ai_monthly_credits} thay vì thay thế?
 * -> Khách mua add-on vẫn giữ phần gồm sẵn trong gói (AI_ADDON_PRICING_PLAN §4.2:
 *    "Professional + AI Growth = 1.000 + 5.000"). Thay thế sẽ khiến khách mua bậc
 *    rẻ nhất bị TỤT hạn mức so với lúc chưa mua gì.
 *
 * KHÔNG phải sổ tiêu credit. Bảng này chỉ nói ĐƯỢC CẤP bao nhiêu; đã tiêu bao nhiêu
 * nằm ở {@code ai_credit_events} trong DB của ai-service (xem migration
 * V20260916_01 phần "PHÂN CÔNG DỮ LIỆU").
 */
@Entity
@Table(name = "ai_addon_subscriptions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAddonSubscription {

    /** Khách tự mua qua checkout, hay sales set tay theo hợp đồng. */
    public enum Source { ADDON_TIER, CONTRACT }

    public enum Status { ACTIVE, CANCELLED, EXPIRED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Root tenant (CENTER hoặc COMPLEX). UNIQUE — mỗi root đúng 1 ví. */
    @Column(name = "root_partner_id", nullable = false, unique = true)
    private Integer rootPartnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 16)
    private Source source;

    /** AI_STARTER | AI_GROWTH | AI_SCALE. NULL khi {@code source = CONTRACT}. */
    @Column(name = "tier", length = 32)
    private String tier;

    @Column(name = "monthly_credits", nullable = false)
    private Integer monthlyCredits;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    @Builder.Default
    private Status status = Status.ACTIVE;

    /** NULL = không hết hạn (hợp đồng). Quá hạn thì ngừng cộng, KHÔNG xoá row. */
    @Column(name = "current_period_end")
    private LocalDate currentPeriodEnd;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * Còn hiệu lực tại {@code today} không.
     *
     * WHY kiểm hạn ở đây mà không lọc bằng query: hết hạn là trạng thái TÍNH THEO
     * THỜI ĐIỂM, không phải cột. Dựa vào một job nền cập nhật {@code status} thì
     * giữa hai lần job chạy sẽ có cửa sổ khách vẫn tiêu được credit đã hết hạn.
     */
    public boolean isActiveOn(LocalDate today) {
        if (status != Status.ACTIVE) return false;
        return currentPeriodEnd == null || !today.isAfter(currentPeriodEnd);
    }
}
