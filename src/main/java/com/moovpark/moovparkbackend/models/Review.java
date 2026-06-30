package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.ReviewTargetType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Review — phu huynh danh gia (sao 1-5 + nhan xet) cho 1 target.
 *
 * <p>Polymorphic: {@code targetType} + {@code targetId} tro toi SESSION
 * (class_schedule), CLASS (classes) hoac TEACHER (teachers). Unique theo
 * (parent, student, targetType, targetId) → 1 con / 1 target = 1 review, sua
 * duoc (anh em ruot review rieng).</p>
 */
@Entity
@Table(name = "reviews", uniqueConstraints = @UniqueConstraint(
        name = "uq_review_parent_student_target",
        columnNames = {"parent_id", "student_id", "target_type", "target_id"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class Review extends BaseEntity {

    /** Root tenant (partner) — admin root xem TOAN BO review cua cay. */
    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    /**
     * Partner (zone/leaf) SO HUU target duoc danh gia (class/schedule/teacher
     * .partnerId). Cho admin ZONE chi thay review cua minh. Null cho target
     * khong resolve duoc partner → chi root thay (qua partner_id).
     */
    @Column(name = "branch_id")
    private Integer branchId;

    @Column(name = "parent_id", nullable = false)
    private Integer parentId;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 16)
    private ReviewTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Integer targetId;

    /** 1..5. Validate o service truoc khi luu. */
    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;
}
