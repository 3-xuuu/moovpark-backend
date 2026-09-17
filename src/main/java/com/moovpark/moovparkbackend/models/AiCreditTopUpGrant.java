package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/** Immutable purchase grant; remaining credits are consumed FIFO by expiry. */
@Entity
@Table(name = "ai_credit_topup_grants", uniqueConstraints =
        @UniqueConstraint(name = "uk_ai_credit_topup_invoice", columnNames = "invoice_id"))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AiCreditTopUpGrant extends BaseEntity {
    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "invoice_id", nullable = false)
    private Integer invoiceId;

    @Column(name = "pack_code", nullable = false, length = 30)
    private String packCode;

    @Column(name = "granted_credits", nullable = false)
    private Integer grantedCredits;

    @Column(name = "remaining_credits", nullable = false)
    private Integer remainingCredits;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
