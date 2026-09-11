package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.PayrollItemType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Phụ cấp / khấu trừ cố định gắn vào một hợp đồng lương — xem
 * V20260911_07__payroll_recurring_allowances.sql. Bất biến sau khi tạo: đổi mức
 * là ký hợp đồng mới (cùng quy tắc với lương cứng).
 */
@Entity
@Table(name = "compensation_allowances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompensationAllowance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "compensation_id", nullable = false)
    private Integer compensationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private PayrollItemType itemType;

    @Column(nullable = false, length = 200)
    private String label;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
