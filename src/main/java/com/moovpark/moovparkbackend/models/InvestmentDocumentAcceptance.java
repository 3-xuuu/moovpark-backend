package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Lịch sử nhà đầu tư đọc/chấp nhận tài liệu pháp lý (NDA, Terms, Franchise Contract). */
@Entity
@Table(name = "investment_document_acceptances")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestmentDocumentAcceptance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "investment_id", nullable = false)
    private Integer investmentId;

    // NDA | TERMS | FRANCHISE_CONTRACT
    @Column(name = "document_code", nullable = false)
    private String documentCode;

    @Column(name = "is_viewed")
    @Builder.Default
    private boolean isViewed = false;

    @Column(name = "is_accepted")
    @Builder.Default
    private boolean isAccepted = false;

    @Column(name = "viewed_at")
    private LocalDateTime viewedAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

    /** Ảnh chữ ký investor (data URL PNG từ canvas) — chỉ set khi documentCode=CONTRACT. */
    @Column(name = "signature_image", columnDefinition = "TEXT")
    private String signatureImage;

    // --- Relationships ---

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "investment_id", insertable = false, updatable = false)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Investment investment;
}
