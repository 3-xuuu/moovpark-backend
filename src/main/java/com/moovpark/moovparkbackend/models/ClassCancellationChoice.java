package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Guardian consent and its atomic settlement; old cancellations are never backfilled as consent. */
@Entity @Table(name="class_cancellation_choices")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ClassCancellationChoice {
    /**
 * TRANSFER/REFUND/CREDIT are money choices. MAKEUP means the class cancellation
 * already granted each active student a makeup right; the guardian simply confirms it.
 */
public enum Option { TRANSFER, REFUND, CREDIT, MAKEUP }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
    @Column(name="root_tenant_id",nullable=false) private Integer rootTenantId;
    @Column(name="student_id",nullable=false) private Integer studentId;
    @Column(name="class_id",nullable=false) private Integer classId;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=8) private Option choice;
    @Column(name="destination_class_id") private Integer destinationClassId;
    @Column(name="quote_hash",nullable=false,length=64) private String quoteHash;
    @Column(nullable=false) private int sessions;
    @Column(nullable=false,precision=18,scale=2) private BigDecimal amount;
    @Column(name="currency_code",length=3) private String currencyCode;
    @Column(name="guardian_user_id",nullable=false) private Integer guardianUserId;
    @Column(name="chosen_at",nullable=false) @Builder.Default private LocalDateTime chosenAt=LocalDateTime.now();
    @Column(name="exit_id") private Integer exitId;
    @Column(name="transfer_id") private Integer transferId;
    @Column(name="resolved_at") private LocalDateTime resolvedAt;
}
