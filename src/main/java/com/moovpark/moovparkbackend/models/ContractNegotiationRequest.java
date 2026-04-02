package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * ContractNegotiationRequest — Yêu cầu đàm phán hợp đồng từ nhà đầu tư.
 */
@Entity
@Table(name = "contract_negotiation_requests")
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ContractNegotiationRequest extends BaseEntity {

    @Column(name = "investment_id", nullable = false)
    private int investmentId;

    @Column(nullable = false)
    private String category;    // pricing, territory, duration, support, other

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String details;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String justification;

    private String priority;    // low, medium, high

    @Builder.Default
    private String status = "pending";  // pending, under_review, approved, rejected

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "reviewed_by_user_id")
    private Integer reviewedByUserId;

    @Column(name = "admin_response", columnDefinition = "TEXT")
    private String adminResponse;

    @Column(name = "admin_notes", columnDefinition = "TEXT")
    private String adminNotes;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    @Column(name = "contract_revised")
    @Builder.Default
    private boolean contractRevised = false;

    @Column(name = "contract_revised_at")
    private LocalDateTime contractRevisedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investment_id", insertable = false, updatable = false)
    private Investment investment;
}
