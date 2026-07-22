package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Thu tiền đầu tư — TÁCH khỏi subscription_invoices (hoá đơn gói phần mềm tenant ĐÃ
 * vận hành, khác nghiệp vụ hoàn toàn với tiền đầu tư/CAPEX). Xem
 * PORTAL_SALES_TERRITORY_PLAN.md mục C4.
 */
@Entity
@Table(name = "investment_payments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestmentPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    @Column(nullable = false, length = 32)
    private String kind; // DEPOSIT | LICENSE_FEE | SETUP_FEE | OTHER

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "recorded_by", nullable = false)
    private Long recordedBy;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
