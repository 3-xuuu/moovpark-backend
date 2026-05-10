package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Log audit trail mỗi khi nhà đầu tư hoặc admin thực hiện hành động trong quy trình đầu tư. */
@Entity
@Table(name = "investment_stage_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestmentStageLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "investment_journey_id", nullable = false)
    private Integer investmentJourneyId;

    private int stage; // 1–5

    // NDA_ACCEPTED | ADMIN_APPROVED | SYSTEM_AUTO
    @Column(nullable = false)
    private String action;

    // Investor | Admin | System
    @Column(name = "performed_by", nullable = false)
    private String performedBy;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investment_journey_id", insertable = false, updatable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private InvestmentJourney investmentJourney;
}
