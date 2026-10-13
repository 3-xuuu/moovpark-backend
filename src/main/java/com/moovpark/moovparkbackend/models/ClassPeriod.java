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

    /**
     * Khung đánh giá đã chốt cho lớp trong kỳ (V56): đặt lúc kỳ sang GRADING từ khung đã công bố của khoá; phiếu của lớp trong
     * kỳ tính theo đúng phiên bản này dù sau đó khung có phiên bản mới. Null = lớp chưa có khung (dùng mẫu cũ).
     */
    @Column(name = "framework_id")
    private Integer frameworkId;
}
