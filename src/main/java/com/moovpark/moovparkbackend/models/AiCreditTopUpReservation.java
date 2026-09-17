package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_credit_topup_reservations", uniqueConstraints =
        @UniqueConstraint(name = "uk_ai_topup_reservation_ref", columnNames = "reference_key"))
@Getter @Setter @SuperBuilder @NoArgsConstructor @AllArgsConstructor
public class AiCreditTopUpReservation extends BaseEntity {
    public enum Status { ACTIVE, SETTLED, RELEASED }

    @Column(name = "reference_key", nullable = false, length = 100)
    private String referenceKey;
    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;
    @Column(name = "reserved_credits", nullable = false)
    private Integer reservedCredits;
    @Column(name = "used_credits", nullable = false)
    @Builder.Default
    private Integer usedCredits = 0;
    @Column(name = "allocations_json", nullable = false, columnDefinition = "TEXT")
    private String allocationsJson;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.ACTIVE;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}
