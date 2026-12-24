package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Một khoản phải trả cho Master: 20% royalty của một kỳ, hoặc 50% phí cấp phép của một điểm. */
@Entity
@Table(name = "master_earnings")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class MasterEarning {
    public static final String ROYALTY = "ROYALTY";
    public static final String LICENSE_FEE = "LICENSE_FEE";
    public static final String PENDING = "PENDING";
    public static final String PAID = "PAID";

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "master_id", nullable = false)
    private Long masterId;
    @Column(name = "location_id", nullable = false)
    private Long locationId;
    @Column(nullable = false, length = 16)
    private String type;
    @Column(name = "royalty_period_id")
    private Long royaltyPeriodId;
    @Column(length = 7)
    private String period;
    @Column(name = "base_amount", nullable = false)
    private Long baseAmount;
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percent;
    @Column(nullable = false)
    private Long amount;
    @Column(nullable = false, length = 10)
    private String currency;
    @Column(nullable = false, length = 16)
    @Builder.Default
    private String status = PENDING;
    @Column(name = "paid_on")
    private LocalDate paidOn;
    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
