package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One append-only conversion of evidenced remaining paid points; later returns use a new receipt. */
@Entity @Table(name="legacy_tuition_credit_conversions")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class LegacyTuitionCreditConversion {
    @Id @Column(name="point_ledger_id") private Integer pointLedgerId;
    @Column(name="topup_id",nullable=false) private Integer topupId;
    @Column(name="exit_id",nullable=false) private Integer exitId;
    @Column(name="revenue_ledger_id",nullable=false) private Integer revenueLedgerId;
    @Column(name="credit_entry_id",nullable=false) private Integer creditEntryId;
    @Column(nullable=false) private int points;
    @Column(nullable=false,precision=18,scale=2) private BigDecimal amount;
    @Column(name="currency_code",nullable=false,length=3) private String currencyCode;
    @Column(name="quote_hash",nullable=false,length=64) private String quoteHash;
    @Column(name="actor_user_id",nullable=false) private Integer actorUserId;
    @Column(name="created_at",nullable=false) @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
