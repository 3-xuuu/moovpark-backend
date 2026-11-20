package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** TC-E-12: one cashier's cash drawer for tuition collections. */
@Entity
@Table(name = "cashier_shifts")
@Getter
@Setter
@NoArgsConstructor
public class CashierShift {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "partner_id", nullable = false)
    private Integer partnerId;

    @Column(name = "opened_by_user_id", nullable = false)
    private Integer openedByUserId;

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt = LocalDateTime.now();

    @Column(name = "opening_float", nullable = false, precision = 18, scale = 2)
    private BigDecimal openingFloat = BigDecimal.ZERO;

    @Column(name = "closed_by_user_id")
    private Integer closedByUserId;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "counted_cash", precision = 18, scale = 2)
    private BigDecimal countedCash;

    @Column(name = "expected_cash", precision = 18, scale = 2)
    private BigDecimal expectedCash;

    @Column(precision = 18, scale = 2)
    private BigDecimal difference;

    @Column(name = "difference_reason", columnDefinition = "TEXT")
    private String differenceReason;

    @Column(nullable = false, length = 10)
    private String status = "OPEN";

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode = "VND";
}
