package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Operator-attested source allocation. Evidence records never move points or money. */
@Entity @Table(name="legacy_point_allocation_reviews")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class LegacyPointAllocationReview {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
    @Column(name="root_tenant_id",nullable=false) private Integer rootTenantId;
    @Column(name="wallet_id",nullable=false) private Integer walletId;
    @Column(name="debit_ledger_id",nullable=false) private Integer debitLedgerId;
    @Column(name="source_topup_id",nullable=false) private Integer sourceTopupId;
    @Column(nullable=false) private int points;
    @Column(name="evidence_ref",nullable=false,length=500) private String evidenceRef;
    @Column(name="review_hash",nullable=false,length=64) private String reviewHash;
    @Column(name="actor_user_id",nullable=false) private Integer actorUserId;
    @Column(name="created_at",nullable=false) @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
