package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

/**
 * Lớp thuộc kỳ nào (V46). Một lớp có thể thuộc nhiều kỳ (học kỳ và giữa kỳ của nó). Khung đánh giá + layout đã chốt cho
 * lớp trong kỳ được thêm vào đây ở H2.
 */
@Entity
@Table(name = "class_periods")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ClassPeriod extends BaseEntity {

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "period_id", nullable = false)
    private Integer periodId;
}
