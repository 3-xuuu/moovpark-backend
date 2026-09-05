package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * ClassTuitionPlan — bảng trung gian N—N giữa Class và TuitionPlan.
 * <p>
 * WHY N—N (không phải {@code classes.tuition_plan_id} 1—N): 1 lớp thường chào
 * nhiều gói ("1 buổi/tuần" vs "2 buổi/tuần") và staff CHỌN gói lúc duyệt
 * đăng ký — bước đó chỉ có nghĩa khi 1 lớp gắn nhiều plan. Xem
 * docs/TUITION_PLAN.md §3.3.
 */
@Entity
@Table(name = "class_tuition_plans")
@IdClass(ClassTuitionPlan.ClassTuitionPlanId.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassTuitionPlan {

    @Id
    @Column(name = "class_id")
    private int classId;

    @Id
    @Column(name = "tuition_plan_id")
    private int tuitionPlanId;

    /** Lớp thắng giá của plan khi khác null (vd lớp VIP cùng gói, giá riêng). */
    @Column(name = "price_override", precision = 18, scale = 2)
    private BigDecimal priceOverride;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "class_id", insertable = false, updatable = false)
    private ClassEntity classEntity;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tuition_plan_id", insertable = false, updatable = false)
    private TuitionPlan tuitionPlan;

    @EqualsAndHashCode
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClassTuitionPlanId implements Serializable {
        private int classId;
        private int tuitionPlanId;
    }
}
