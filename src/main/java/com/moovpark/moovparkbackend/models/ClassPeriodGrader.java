package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Giáo viên môn được gán chấm một môn (mục cấp 1 của khung) cho một lớp trong một kỳ (V77). Mục không gán thì do giáo viên
 * chủ nhiệm của lớp chấm.
 */
@Entity
@Table(name = "class_period_graders")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassPeriodGrader extends BaseEntity {

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "period_id", nullable = false)
    private Integer periodId;

    @Column(name = "item_code", nullable = false, length = 64)
    private String itemCode;

    @Column(name = "teacher_id", nullable = false)
    private Integer teacherId;

    @Column(name = "assigned_by_user_id")
    private Integer assignedByUserId;
}
