package com.moovpark.moovparkbackend.models;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Append-only tuition money: positive issuance, negative charge application. */
@Entity @Table(name="tuition_credit_ledger")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class TuitionCreditEntry {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id;
    @Column(name="root_tenant_id", nullable=false) private Integer rootTenantId;
    @Column(name="student_id", nullable=false) private Integer studentId;
    @Column(name="transfer_id") private Integer transferId;
    @Column(name="applied_transfer_id") private Integer appliedTransferId;
    @Column(name="exit_id") private Integer exitId;
    @Column(name="charge_id") private Integer chargeId;
    @Column(name="topup_request_id") private Integer topupRequestId;
    @Column(name="credit_entry_id") private Integer creditEntryId;
    @Column(name="point_migration_ledger_id") private Integer pointMigrationLedgerId;
    @Column(name="source_revenue_id", nullable=false) private Integer sourceRevenueId;
    @Column(name="custodian_node_id") private Integer custodianNodeId;
    @Column(name="currency_code", nullable=false, length=3) private String currencyCode;
    @Column(name="entry_type", nullable=false, length=24) @Builder.Default private String entryType="TRANSFER_CREDIT";
    @Column(nullable=false, precision=18, scale=2) private BigDecimal amount;
    @Column(name="actor_user_id") private Integer actorUserId;
    @Column(name="created_at", nullable=false) @Builder.Default private LocalDateTime createdAt=LocalDateTime.now();
}
