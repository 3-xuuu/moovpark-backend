package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Immutable settlement of remaining session value when changing classes (A5-04). */
@Entity
@Table(name = "enrollment_transfers")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class EnrollmentTransfer {
    @Column(name="cancellation_choice_id") private Integer cancellationChoiceId;
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Integer id;
    @Column(name="root_tenant_id", nullable=false) private Integer rootTenantId;
    @Column(name="student_id", nullable=false) private Integer studentId;
    @Column(name="from_class_id", nullable=false) private Integer fromClassId;
    @Column(name="to_class_id", nullable=false) private Integer toClassId;
    @Column(name="tuition_plan_id") private Integer tuitionPlanId;
    @Column(name="quote_hash", nullable=false, length=64) private String quoteHash;
    @Column(name="currency_code", length=3) private String currencyCode;
    @Column(name="sessions", nullable=false) private int sessions;
    @Column(name="paid_sessions", nullable=false) private int paidSessions;
    @Column(name="source_value", nullable=false, precision=18, scale=2) private BigDecimal sourceValue;
    @Column(name="target_unit_price", nullable=false, precision=24, scale=8) private BigDecimal targetUnitPrice;
    @Column(name="catalog_value", nullable=false, precision=18, scale=2) private BigDecimal catalogValue;
    @Column(name="destination_value", nullable=false, precision=18, scale=2) private BigDecimal destinationValue;
    @Column(name="difference", nullable=false, precision=18, scale=2) private BigDecimal difference;
    @Column(name="invoice_id") private Integer invoiceId;
    @Column(name="actor_user_id") private Integer actorUserId;
    @Column(length=500) private String reason;
    @Column(name="capacity_override_reason",length=500) private String capacityOverrideReason;
    @Column(name="created_at", nullable=false) @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
